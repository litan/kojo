/*
 * Copyright (C) 2013 "Sami Jaber" <jabersami@gmail.com>
 * Copyright (C) 2013 Lalit Pant <pant.lalit@gmail.com>
 *
 * The contents of this file are subject to the GNU General Public License
 * Version 3 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of
 * the License at http://www.gnu.org/copyleft/gpl.html
 *
 * Software distributed under the License is distributed on an "AS
 * IS" basis, WITHOUT WARRANTY OF ANY KIND, either express or
 * implied. See the License for the specific language governing
 * rights and limitations under the License.
 *
 */
package net.kogics.kojo
package lite
package trace

import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.Font
import java.awt.GradientPaint
import java.awt.GridLayout
import java.awt.Insets
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.geom.Point2D
import javax.swing.BorderFactory
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JTable
import javax.swing.ScrollPaneConstants
import javax.swing.SwingConstants
import javax.swing.UIManager
import javax.swing.table.DefaultTableModel

import scala.collection.mutable.ArrayBuffer

import bibliothek.gui.dock.common.event.CDockableStateListener
import bibliothek.gui.dock.common.intern.CDockable
import bibliothek.gui.dock.common.mode.ExtendedMode
import net.kogics.kojo.core.Picture
import net.kogics.kojo.lite.topc.TraceHolder
import net.kogics.kojo.lite.ScriptEditor
import net.kogics.kojo.picture.GPics
import net.kogics.kojo.util.Utils

class TracingGUI(scriptEditor: ScriptEditor, kojoCtx: core.KojoCtx) {
  val events: JPanel = new JPanel
  events.setLayout(new BoxLayout(events, BoxLayout.Y_AXIS))
  events.setBackground(Theme.currentTheme.tracingBg)
  val traceHolder = new TraceHolder(null)
  traceHolder.setCloseable(true)
  traceHolder.setMaximizable(false)
  traceHolder.setMinimizable(false)
  traceHolder.setExternalizable(false)

  @volatile var currMarker: Option[Picture] = None
  @volatile var currPicsMarker = Vector[Picture]()
  @volatile var currUiElems = new ArrayBuffer[JComponent](0)
  val markingClr = new GradientPaint(0, 0, Color.black, 5, 5, Color.yellow, true)
  val forwardColor = new Color(255, 195, 0, 180)
  val forwardArrowFill = new Color(245, 165, 0, 235)
  val forwardArrowBorder = new Color(80, 45, 0, 220)
  val hopColor = new Color(0, 120, 255, 115)
  val hopArrowColor = new Color(0, 80, 220, 190)
  val turnOldRayColor = new Color(90, 90, 90, 175)
  val turnArcColor = new Color(235, 95, 0, 235)
  val turnWedgeColor = new Color(255, 140, 0, 50)
  var eventHolder: JScrollPane = _
  val highlightColor = Theme.currentTheme.tracingHighlightColor

  private val rootPanel = new JPanel(new BorderLayout())
  private var activeSend: Option[DebugCommand => Unit] = None
  private var debuggerShown = false

  private def makeDebugButton(label: String, tooltip: String, cmd: DebugCommand): JButton = {
    val btn = new JButton(label)
    btn.setToolTipText(tooltip)
    btn.setMargin(new Insets(2, 6, 2, 6))
    btn.setFocusable(false)
    btn.setEnabled(false)
    btn.addActionListener { _ =>
      dispatchCommand(cmd)
    }
    btn
  }

  private val stepOverBtn =
    makeDebugButton("Step Over", "Execute the current line and pause on the next line", DebugCommand.StepOver)
  private val stepIntoBtn =
    makeDebugButton("Step Into", "Step into a function or repeat block on the current line", DebugCommand.StepInto)
  private val stepOutBtn =
    makeDebugButton("Step Out", "Run until returning from the current function or block", DebugCommand.StepOut)
  private val continueBtn =
    makeDebugButton("Continue", "Resume until the next breakpoint", DebugCommand.Continue)
  private val runToEndBtn =
    makeDebugButton("Run to End", "Ignore remaining breakpoints and finish tracing", DebugCommand.RunToEnd)
  private val stopDbgBtn =
    makeDebugButton("Stop", "Stop tracing immediately", DebugCommand.Stop)
  private val debugButtons = Vector(stepOverBtn, stepIntoBtn, stepOutBtn, continueBtn, runToEndBtn, stopDbgBtn)

  private val statusLabel = new JLabel(" ")
  statusLabel.setFont(statusLabel.getFont.deriveFont(Font.BOLD))

  private val stackLabel = new JLabel("")
  stackLabel.setFont(stackLabel.getFont.deriveFont(math.max(10f, stackLabel.getFont.getSize2D - 1f)))

  private val varsTableModel = new DefaultTableModel(Array[AnyRef]("Variable", "Value", "Scope"), 0) {
    override def isCellEditable(row: Int, column: Int): Boolean = false
  }
  private val varsTable = new JTable(varsTableModel)
  varsTable.setFillsViewportHeight(true)
  varsTable.getTableHeader.setReorderingAllowed(false)
  varsTable.getColumnModel.getColumn(0).setPreferredWidth(90)
  varsTable.getColumnModel.getColumn(1).setPreferredWidth(120)
  varsTable.getColumnModel.getColumn(2).setPreferredWidth(52)
  varsTable.getColumnModel.getColumn(2).setMaxWidth(64)

  private val varsScrollPane = new JScrollPane(varsTable)
  varsScrollPane.getVerticalScrollBar.setUnitIncrement(16)
  varsScrollPane.setPreferredSize(new Dimension(240, 115))

  private val stackScrollPane: JScrollPane = new JScrollPane(
    stackLabel,
    ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
    ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED
  ) {
    private var lastHsbVisible = false

    override def getPreferredSize: Dimension = {
      val ins = getInsets
      val labelH = stackLabel.getPreferredSize.height
      val containerW =
        if (getWidth > 0) getWidth
        else if (getParent != null && getParent.getWidth > 0) getParent.getWidth
        else varsScrollPane.getPreferredSize.width
      val availW = containerW - ins.left - ins.right
      val hsb = getHorizontalScrollBar
      val needsHsb =
        if (hsb == null) false
        else if (availW > 0) stackLabel.getPreferredSize.width > availW
        else hsb.isVisible
      val sbH = if (needsHsb) hsb.getPreferredSize.height else 0
      new Dimension(0, labelH + sbH + ins.top + ins.bottom + 2)
    }

    override def getMinimumSize: Dimension = new Dimension(0, getPreferredSize.height)

    override def doLayout(): Unit = {
      super.doLayout()
      val hsbVisible = getHorizontalScrollBar != null && getHorizontalScrollBar.isVisible
      if (hsbVisible != lastHsbVisible) {
        lastHsbVisible = hsbVisible
        Utils.runLaterInSwingThread {
          if (getParent != null) {
            getParent.revalidate()
          }
        }
      }
    }
  }
  stackScrollPane.setBorder(BorderFactory.createEmptyBorder())
  stackScrollPane.setViewportBorder(null)
  stackScrollPane.setOpaque(false)
  stackScrollPane.getViewport.setOpaque(false)
  stackScrollPane.getHorizontalScrollBar.setUnitIncrement(16)
  stackScrollPane.setVisible(false)

  private val debugPanel: JPanel = {
    val btnGrid = new JPanel(new GridLayout(2, 3, 4, 4))
    debugButtons.foreach(btnGrid.add)

    val infoPanel = new JPanel(new BorderLayout(0, 2))
    infoPanel.setBorder(BorderFactory.createEmptyBorder(4, 2, 4, 2))
    infoPanel.add(statusLabel, BorderLayout.NORTH)
    infoPanel.add(stackScrollPane, BorderLayout.SOUTH)

    val headerPanel = new JPanel(new BorderLayout())
    headerPanel.add(btnGrid, BorderLayout.NORTH)
    headerPanel.add(infoPanel, BorderLayout.SOUTH)

    val sepColor = Option(UIManager.getColor("Separator.foreground")).getOrElse(Color.GRAY)
    val panel = new JPanel(new BorderLayout())
    panel.setBorder(
      BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(0, 0, 1, 0, sepColor),
        BorderFactory.createEmptyBorder(6, 6, 6, 6)
      )
    )
    panel.add(headerPanel, BorderLayout.NORTH)
    panel.add(varsScrollPane, BorderLayout.CENTER)
    panel.setVisible(false)
    panel
  }

  rootPanel.add(debugPanel, BorderLayout.NORTH)

  private def setDebugButtonsEnabled(enabled: Boolean): Unit = {
    debugButtons.foreach(_.setEnabled(enabled))
  }

  private def dispatchCommand(cmd: DebugCommand): Unit = {
    val sendOpt = activeSend
    activeSend = None
    setDebugButtonsEnabled(false)
    statusLabel.setText("Running...")
    sendOpt.foreach(_(cmd))
  }

  private def hideDebuggerPanel(): Unit = {
    activeSend = None
    setDebugButtonsEnabled(false)
    varsTableModel.setRowCount(0)
    statusLabel.setText(" ")
    stackLabel.setText("")
    stackLabel.setToolTipText(null)
    stackScrollPane.setVisible(false)
    if (debugPanel.isVisible) {
      debugPanel.setVisible(false)
      rootPanel.revalidate()
      rootPanel.repaint()
    }
  }

  private def clearMarkers(): Unit = {
    val hadCanvasMarkers = currMarker.isDefined || currPicsMarker.nonEmpty
    currMarker.foreach { _.erase() }
    currMarker = None
    currPicsMarker.foreach { p => p.setPenColor(Color.red); p.setPenThickness(2) }
    currPicsMarker = Vector.empty
    currUiElems.foreach { _.setBackground(Theme.currentTheme.tracingBg) }
    currUiElems = new ArrayBuffer[JComponent](0)
    if (hadCanvasMarkers) {
      kojoCtx.repaintCanvas()
    }
  }

  traceHolder.addCDockableStateListener(new CDockableStateListener {
    def visibilityChanged(dockable: CDockable): Unit = {
      if (!dockable.isVisible) {
        activeSend.foreach { send =>
          activeSend = None
          send(DebugCommand.Stop)
        }
        hideDebuggerPanel()
        clearMarkers()
        events.removeAll()
        if (eventHolder != null) {
          rootPanel.remove(eventHolder)
          eventHolder = null
        }
        traceHolder.remove(rootPanel)
      }
    }
    def extendedModeChanged(dockable: CDockable, mode: ExtendedMode): Unit = {}
  })

  def reset() = Utils.runInSwingThread {
    debuggerShown = false
    hideDebuggerPanel()
    clearMarkers()
    events.removeAll()

    if (eventHolder != null) {
      rootPanel.remove(eventHolder)
    }

    eventHolder = new JScrollPane(events)
    eventHolder.getVerticalScrollBar.setUnitIncrement(24)
    eventHolder.getHorizontalScrollBar.setUnitIncrement(24)

    rootPanel.add(eventHolder, BorderLayout.CENTER)
    if (rootPanel.getParent == null) {
      traceHolder.add(rootPanel)
    }
    rootPanel.revalidate()
    rootPanel.repaint()
    traceHolder.getContentPane.revalidate()
    traceHolder.getContentPane.repaint()
    kojoCtx.makeTraceWindowVisible(traceHolder)
  }

  def onDebugPause(snapshot: DebugSnapshot, send: DebugCommand => Unit): Unit = Utils.runInSwingThread {
    debuggerShown = true
    activeSend = Some(send)

    val statusText = snapshot.message match {
      case Some(msg) if msg.nonEmpty => s"""Line ${snapshot.lineNum} - "$msg""""
      case _                         => s"Line ${snapshot.lineNum}"
    }
    statusLabel.setText(statusText)
    statusLabel.setToolTipText(statusText)

    if (snapshot.callStack.size > 1) {
      val stackText = snapshot.callStack.mkString(" | ")
      stackLabel.setText(s"Stack: $stackText")
      stackLabel.setToolTipText(stackText)
      stackScrollPane.setVisible(true)
      stackScrollPane.getHorizontalScrollBar.setValue(0)
    }
    else {
      stackLabel.setText("")
      stackLabel.setToolTipText(null)
      stackScrollPane.setVisible(false)
    }

    varsTableModel.setRowCount(0)
    snapshot.vars.foreach { v =>
      varsTableModel.addRow(Array[AnyRef](v.name, v.value, v.scope))
    }

    setDebugButtonsEnabled(true)
    if (!debugPanel.isVisible) {
      debugPanel.setVisible(true)
    }
    rootPanel.revalidate()
    rootPanel.repaint()

    if (snapshot.lineNum > 0) {
      scriptEditor.markTraceLine(snapshot.lineNum)
    }
    if (eventHolder != null) {
      Utils.runLaterInSwingThread {
        if (eventHolder != null) {
          val sb = eventHolder.getVerticalScrollBar
          sb.setValue(sb.getMaximum)
        }
      }
    }
  }

  def onDebugResume(): Unit = Utils.runInSwingThread {
    activeSend = None
    setDebugButtonsEnabled(false)
    if (debugPanel.isVisible) {
      statusLabel.setText("Running...")
    }
  }

  def onEnd(): Unit = Utils.runInSwingThread {
    val wasDebugging = debuggerShown
    debuggerShown = false
    hideDebuggerPanel()
    if (wasDebugging) {
      scriptEditor.markTraceLine(-1)
    }
  }

  def addEnterEvent(me: MethodEvent): Unit = {
    addEvent(me)
  }

  def addExitEvent(me: MethodEvent): Unit = {
    addEvent(me)
  }

  private def addEvent(me: MethodEvent): Unit = {
    def mePictures(me: MethodEvent): Vector[Picture] = me.picture match {
      case Some(p) => Vector(p)
      case None    => me.subcalls.flatMap { mePictures(_) }
    }

    val uiLevel = me.level
    val ended = me.ended
    val taText = if (ended) me.exit(uiLevel) else me.entry(uiLevel)
    val lineNum = if (ended) me.exitLineNum else me.entryLineNum

    Utils.runInSwingThread {
      val te = new JButton(taText) {
        setBackground(Theme.currentTheme.tracingBg)
        setHorizontalAlignment(SwingConstants.LEFT)
        me.uiElems += this

        addMouseListener(new MouseAdapter {
          override def mousePressed(e: MouseEvent): Unit = {
            if (ended && me.sourceName == "scripteditor" && lineNum > 0) {
              scriptEditor.markTraceLine(lineNum)
            }
            else if (me.callerSourceName == "scripteditor") {
              scriptEditor.markTraceLine(me.callerLineNum)
            }
            else {
              scriptEditor.markTraceLine(-1)
            }

            currMarker.foreach { _.erase() }
            currPicsMarker.foreach { p => p.setPenColor(Color.red); p.setPenThickness(2) }
            kojoCtx.repaintCanvas()
            currMarker = None

            currPicsMarker = mePictures(me)
            if (currPicsMarker.size > 0) {
              currPicsMarker.foreach { p => p.setPenColor(markingClr); p.setPenThickness(6) }
            }
            else {
              val subLines = me.subSegments
              if (subLines.size > 0) {
                if (subLines.size < 375) {
                  val picCol = new ArrayBuffer[Picture]
                  TraceSegment.batch(subLines).foreach { run =>
                    val chevrons = TraceSegment.chevrons(run)
                    val marker = if (run.isHop) {
                      val linePic = picture.stroke(hopColor) * picture.strokeWidth(14) -> kojoCtx.picPolyLine(run.points)
                      if (chevrons.isEmpty) {
                        linePic
                      }
                      else {
                        val arrowPics = chevrons.map { ch =>
                          picture.stroke(hopArrowColor) * picture.strokeWidth(4) -> kojoCtx.picPolyLine(ch.points)
                        }
                        GPics(linePic +: arrowPics)
                      }
                    }
                    else {
                      val ribbon =
                        picture.stroke(forwardColor) * picture.strokeWidth(12) -> kojoCtx.picPolyLine(run.points)
                      if (chevrons.isEmpty) {
                        ribbon
                      }
                      else {
                        val arrowPics = chevrons.map { ch =>
                          picture.fill(forwardArrowFill) * picture.stroke(forwardArrowBorder) * picture.strokeWidth(
                            1.5
                          ) -> kojoCtx.picPolyLine(ch.dartPoints)
                        }
                        GPics(ribbon +: arrowPics)
                      }
                    }
                    picCol += marker
                  }
                  val markerPic = GPics(picCol.toList)
                  currMarker = Some(markerPic)
                  markerPic.draw()
                }
                else {
                  var minx, miny = Double.MaxValue
                  var maxx, maxy = Double.MinValue

                  def processBounds(p: Point2D.Double): Unit = {
                    if (p.x < minx) minx = p.x
                    if (p.x > maxx) maxx = p.x

                    if (p.y < miny) miny = p.y
                    if (p.y > maxy) maxy = p.y
                  }

                  subLines.foreach { seg =>
                    processBounds(seg.p1)
                    processBounds(seg.p2)
                  }
                  val p1 = new Point2D.Double(minx, miny)
                  val p2 = new Point2D.Double(minx, maxy)
                  val p3 = new Point2D.Double(maxx, maxy)
                  val p4 = new Point2D.Double(maxx, miny)
                  val markerPic = if (subLines.forall(_.isHop)) {
                    val pic1 = picture.stroke(hopColor) -> kojoCtx.picLine(p1, p2)
                    val pic2 = picture.stroke(hopColor) -> kojoCtx.picLine(p2, p3)
                    val pic3 = picture.stroke(hopColor) -> kojoCtx.picLine(p3, p4)
                    val pic4 = picture.stroke(hopColor) -> kojoCtx.picLine(p4, p1)
                    picture.strokeWidth(7) -> GPics(pic1, pic2, pic3, pic4)
                  }
                  else {
                    val pic1 = picture.stroke(Color.black) -> kojoCtx.picLine(p1, p2)
                    val pic2 = picture.stroke(Color.yellow) -> kojoCtx.picLine(p2, p3)
                    val pic3 = picture.stroke(Color.black) -> kojoCtx.picLine(p3, p4)
                    val pic4 = picture.stroke(Color.yellow) -> kojoCtx.picLine(p4, p1)
                    picture.strokeWidth(5) -> GPics(pic1, pic2, pic3, pic4)
                  }
                  currMarker = Some(markerPic)
                  markerPic.draw()
                }
              }
              else {
                val subTurns = me.subTurns
                def turnPic(turn: TraceTurn): Picture = {
                  val geom = TraceTurn.geometry(turn)
                  val pics = new ArrayBuffer[Picture]
                  if (geom.wedgePoints.nonEmpty) {
                    pics += (picture.fill(turnWedgeColor) * picture.stroke(null) -> kojoCtx.picPolyLine(
                      geom.wedgePoints
                    ))
                  }
                  pics += (picture.stroke(turnOldRayColor) * picture.strokeWidth(4) -> kojoCtx.picPolyLine(
                    geom.oldRay
                  ))
                  pics += (picture.stroke(forwardColor) * picture.strokeWidth(10) -> kojoCtx.picPolyLine(geom.newRay))
                  pics += (picture.stroke(forwardArrowFill) * picture.strokeWidth(3.5) -> kojoCtx.picPolyLine(
                    geom.newRay
                  ))
                  if (geom.arcPoints.nonEmpty) {
                    pics += (picture.stroke(turnArcColor) * picture.strokeWidth(3.5) -> kojoCtx.picPolyLine(
                      geom.arcPoints
                    ))
                  }
                  geom.arrow.foreach { ch =>
                    pics += (picture.stroke(turnArcColor) * picture.strokeWidth(3.5) -> kojoCtx.picPolyLine(ch.points))
                  }
                  GPics(pics.toList)
                }
                if (subTurns.size > 0) {
                  val picCol = new ArrayBuffer[Picture]
                  subTurns.foreach { turn =>
                    picCol += turnPic(turn)
                  }
                  val markerPic = GPics(picCol.toList)
                  currMarker = Some(markerPic)
                  markerPic.draw()
                }
              }
            }
          }
          override def mouseReleased(e: MouseEvent): Unit = {
            currUiElems.foreach { _.setBackground(Theme.currentTheme.tracingBg) }
            me.uiElems.foreach { _.setBackground(highlightColor) }
            currUiElems = me.uiElems
          }
        })
      }

      events.add(te)
      events.add(Box.createVerticalStrut(3))
      events.revalidate()
    }
  }
}
