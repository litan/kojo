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

import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.geom.Point2D
import java.awt.Color
import java.awt.GradientPaint
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.SwingConstants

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
        clearMarkers()
        events.removeAll()
        if (eventHolder != null) {
          traceHolder.remove(eventHolder)
          eventHolder = null
        }
      }
    }
    def extendedModeChanged(dockable: CDockable, mode: ExtendedMode): Unit = {}
  })

  def reset() = Utils.runInSwingThread {
    clearMarkers()
    events.removeAll()

    if (eventHolder != null) {
      traceHolder.remove(eventHolder)
    }

    eventHolder = new JScrollPane(events)
    eventHolder.getVerticalScrollBar.setUnitIncrement(24)
    eventHolder.getHorizontalScrollBar.setUnitIncrement(24)

    traceHolder.add(eventHolder)
    kojoCtx.makeTraceWindowVisible(traceHolder)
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
