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
package net.kogics.kojo.lite.trace

import java.awt.geom.Point2D
import javax.swing.JComponent

import scala.collection.mutable.ArrayBuffer

import com.sun.jdi.LocalVariable
import com.sun.jdi.StackFrame
import net.kogics.kojo.core.Picture
import net.kogics.kojo.lite.Theme
import net.kogics.kojo.util.Utils

case class TraceSegment(p1: Point2D.Double, p2: Point2D.Double, isHop: Boolean)
case class TraceRun(points: Vector[Point2D.Double], isHop: Boolean)
case class TraceChevron(left: Point2D.Double, tip: Point2D.Double, right: Point2D.Double) {
  def points: Vector[Point2D.Double] = Vector(left, tip, right)
  def dartPoints: Vector[Point2D.Double] = {
    val baseX = (left.x + right.x) * 0.5
    val baseY = (left.y + right.y) * 0.5
    val notch = new Point2D.Double(
      baseX + (tip.x - baseX) * 0.25,
      baseY + (tip.y - baseY) * 0.25
    )
    Vector(left, tip, right, notch, left)
  }
}
case class TraceTurn(pos: Point2D.Double, oldTheta: Double, newTheta: Double, angleDeg: Double)
case class TraceTurnGeometry(
    oldRay: Vector[Point2D.Double],
    newRay: Vector[Point2D.Double],
    arcPoints: Vector[Point2D.Double],
    wedgePoints: Vector[Point2D.Double],
    arrow: Option[TraceChevron]
)

object TraceTurn {
  val RayLen = 36.0
  val BaseArcRadius = 22.0
  val MaxArcRadius = 30.0
  val SmallAngleThresholdDeg = 45.0
  val MinArcDeg = 5.0
  val MinArrowArcLen = 7.0
  val ArrowBackLen = 8.0
  val ArrowWingSpread = 6.0

  def normalizedDeltaDeg(oldTheta: Double, newTheta: Double): Double = {
    val rawDeg = Utils.rad2degrees(newTheta - oldTheta)
    ((rawDeg + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
  }

  def geometry(turn: TraceTurn): TraceTurnGeometry = {
    val pos = turn.pos
    val sweepDeg = math.max(-360.0, math.min(360.0, turn.angleDeg))
    val absSweep = math.abs(sweepDeg)
    val arcRadius =
      if (absSweep < MinArcDeg || absSweep >= SmallAngleThresholdDeg) BaseArcRadius
      else math.min(MaxArcRadius, BaseArcRadius * SmallAngleThresholdDeg / absSweep)

    val oldEnd = new Point2D.Double(pos.x + RayLen * math.cos(turn.oldTheta), pos.y + RayLen * math.sin(turn.oldTheta))
    val newEnd = new Point2D.Double(pos.x + RayLen * math.cos(turn.newTheta), pos.y + RayLen * math.sin(turn.newTheta))
    val oldRay = Vector(pos, oldEnd)
    val newRay = Vector(pos, newEnd)

    if (absSweep < MinArcDeg) {
      TraceTurnGeometry(oldRay, newRay, Vector.empty, Vector.empty, None)
    }
    else {
      val sweepRad = math.toRadians(sweepDeg)
      val steps = math.max(2, (absSweep / 5.0).ceil.toInt)
      val arcPts = (0 to steps).map { i =>
        val th = turn.oldTheta + sweepRad * i / steps
        new Point2D.Double(pos.x + arcRadius * math.cos(th), pos.y + arcRadius * math.sin(th))
      }.toVector

      val wedgePts = (pos +: arcPts) :+ pos

      val arcLen = arcRadius * math.abs(sweepRad)
      val arrow =
        if (arcLen < MinArrowArcLen) None
        else {
          val backLen = math.min(ArrowBackLen, arcLen * 0.6)
          val wingSpread = backLen * (ArrowWingSpread / ArrowBackLen)
          val sign = if (sweepRad >= 0) 1.0 else -1.0
          val endTheta = turn.oldTheta + sweepRad
          val midTheta = endTheta - sign * math.min(math.abs(sweepRad) / 2.0, backLen / (2.0 * arcRadius))
          val ux = -sign * math.sin(midTheta)
          val uy = sign * math.cos(midTheta)
          val tip = arcPts.last
          val baseX = tip.x - ux * backLen
          val baseY = tip.y - uy * backLen
          Some(
            TraceChevron(
              left = new Point2D.Double(baseX - uy * wingSpread, baseY + ux * wingSpread),
              tip = tip,
              right = new Point2D.Double(baseX + uy * wingSpread, baseY - ux * wingSpread)
            )
          )
        }

      TraceTurnGeometry(oldRay, newRay, arcPts, wedgePts, arrow)
    }
  }
}

object TraceSegment {
  val MinChevronLen = 20.0
  val CurveChevronSpacing = 180.0
  val SingleCurveMaxLen = 250.0
  val ChevronFrac = 0.65

  private def samePoint(a: Point2D.Double, b: Point2D.Double): Boolean =
    Utils.doublesEqual(a.x, b.x, 0.001) && Utils.doublesEqual(a.y, b.y, 0.001)

  def batch(segments: Seq[TraceSegment]): Vector[TraceRun] = {
    val runs = Vector.newBuilder[TraceRun]
    var currPts: ArrayBuffer[Point2D.Double] = null
    var currIsHop = false

    segments.foreach { seg =>
      if (currPts != null && currIsHop == seg.isHop && samePoint(currPts.last, seg.p1)) {
        currPts += seg.p2
      }
      else {
        if (currPts != null) {
          runs += TraceRun(currPts.toVector, currIsHop)
        }
        currPts = ArrayBuffer(seg.p1, seg.p2)
        currIsHop = seg.isHop
      }
    }
    if (currPts != null) {
      runs += TraceRun(currPts.toVector, currIsHop)
    }
    runs.result()
  }

  private def makeChevron(
      tipX: Double,
      tipY: Double,
      ux: Double,
      uy: Double,
      backLen: Double,
      wingSpread: Double
  ): TraceChevron = {
    val baseX = tipX - ux * backLen
    val baseY = tipY - uy * backLen
    TraceChevron(
      left = new Point2D.Double(baseX - uy * wingSpread, baseY + ux * wingSpread),
      tip = new Point2D.Double(tipX, tipY),
      right = new Point2D.Double(baseX + uy * wingSpread, baseY - ux * wingSpread)
    )
  }

  def chevrons(run: TraceRun): Vector[TraceChevron] = {
    val pts = run.points
    if (pts.size < 2) return Vector.empty

    val (backLen, wingSpread) = if (run.isHop) (12.0, 10.0) else (13.0, 7.5)
    val result = Vector.newBuilder[TraceChevron]
    val shortRun = new ArrayBuffer[(Point2D.Double, Point2D.Double, Double)]
    var shortRunLen = 0.0

    def flushShortRun(): Unit = {
      if (shortRunLen >= MinChevronLen) {
        val targets =
          if (shortRunLen <= SingleCurveMaxLen) Seq(shortRunLen * ChevronFrac)
          else {
            val count = math.max(1, (shortRunLen / CurveChevronSpacing).round.toInt)
            val step = shortRunLen / count
            (0 until count).map(i => (i + ChevronFrac) * step)
          }

        var idx = 0
        var acc = 0.0
        targets.foreach { targetDist =>
          while (idx < shortRun.size - 1 && acc + shortRun(idx)._3 < targetDist) {
            acc += shortRun(idx)._3
            idx += 1
          }
          val (a, b, segLen) = shortRun(idx)
          if (segLen > 1e-6) {
            val frac = math.max(0.0, math.min(1.0, (targetDist - acc) / segLen))
            val tipX = a.x + (b.x - a.x) * frac
            val tipY = a.y + (b.y - a.y) * frac
            val ux = (b.x - a.x) / segLen
            val uy = (b.y - a.y) / segLen
            result += makeChevron(tipX, tipY, ux, uy, backLen, wingSpread)
          }
        }
      }
      shortRun.clear()
      shortRunLen = 0.0
    }

    var i = 0
    while (i < pts.size - 1) {
      val a = pts(i)
      val b = pts(i + 1)
      val dx = b.x - a.x
      val dy = b.y - a.y
      val len = math.hypot(dx, dy)
      if (len >= MinChevronLen) {
        flushShortRun()
        val ux = dx / len
        val uy = dy / len
        val tipX = a.x + dx * ChevronFrac
        val tipY = a.y + dy * ChevronFrac
        result += makeChevron(tipX, tipY, ux, uy, backLen, wingSpread)
      }
      else if (len > 1e-6) {
        shortRun += ((a, b, len))
        shortRunLen += len
      }
      i += 1
    }
    flushShortRun()

    result.result()
  }
}

class MethodEvent {
  @volatile var methodName: String = _
  @volatile var rawName: String = _
  @volatile var targetObject: String = _
  @volatile var targetType: String = _
  @volatile var declaringType: String = _
  @volatile var args: collection.Seq[String] = Seq.empty
  @volatile var returnVal: String = _
  @volatile var returnType: String = _
  @volatile var parent: Option[MethodEvent] = None
  @volatile var entryLineNum: Int = _
  @volatile var exitLineNum: Int = _
  @volatile var sourceName: String = _
  @volatile var callerLineNum: Int = -1
  @volatile var callerSourceName: String = _
  @volatile var srcLine: String = _
  @volatile var callerLine: String = _
  @volatile var subcalls = Vector[MethodEvent]()
  @volatile var turtlePoints: Option[(Point2D.Double, Point2D.Double)] = None
  @volatile var turtleHop: Option[(Point2D.Double, Point2D.Double)] = None
  @volatile var turtleTurn: Option[TraceTurn] = None
  @volatile var picture: Option[Picture] = None
  @volatile var visible: Boolean = false
  val uiElems = new ArrayBuffer[JComponent](2)

  def pargs = if (args.size > 0) {
    args.mkString("(", ", ", ")")
  }
  else {
    if (returnType == "void") "()" else ""
  }
  def assignArg = args(0).substring(args(0).indexOf('='), args(0).length)
  def pret = returnVal.replace("<void value>", "()")
  def psubcalls = _psubcalls(subcalls)
  def _psubcalls(scs: Seq[MethodEvent]): String = scs match {
    case Seq()           => ""
    case Seq(x, xs @ _*) => s"> ${x.methodName} ${_psubcalls(x.subcalls)} < ${_psubcalls(xs)}"
  }

  def entry(level: Int) = {
    if (rawName.endsWith("_$eq"))
      <html><div style="font-family:Monospace"><span style="color:rgb(200,0,200)">{"\u00b7 " * level} ASSIGN</span> {
        methodName
      } <span style="color:rgb(200,0,200)"> {assignArg}</span></div></html>.toString
    else
      <html><div style="font-family:Monospace"><span style={s"color:${Theme.currentTheme.tracingCallColor}"} >{
        "\u00b7 " * level
      } CALL</span> {methodName} <span style={s"color:${Theme.currentTheme.tracingCallColor}"}>{
        pargs
      }</span></div></html>.toString
  }

  def exit(level: Int) = {
    <html><div style="font-family:Monospace"><span style="color:rgb(255,120,0)">{"\u00b7 " * level} RETURN</span> {
      methodName
    } <span style="color:rgb(255,120,0)">= {pret}</span></div></html>.toString
  }

  override def toString() = {
    s"""Name: $methodName
Args: $pargs${if (returnVal != null) s"\nReturn Value: $pret" else ""}
Call Level: $level
Target Object: $targetObject
Target Type: $targetType
Source: $sourceName
Entry Line Number: $entryLineNum
Exit Line Number: $exitLineNum
Caller Source: $callerSourceName
Caller Line Number: $callerLineNum${if (srcLine != "") s"\nSource Line: $srcLine" else ""}
Caller Source Line: $callerLine
"""
  }

  def ended = returnVal != null

  def setParent(p: Option[MethodEvent]): Unit = {
    parent = p
    parent.foreach { _.addChild(this) }
  }

  private def addChild(c: MethodEvent): Unit = { subcalls = subcalls :+ c }

  lazy val level: Int = parent match {
    case None    => 0
    case Some(p) => p.level + 1
  }

  def subSegments: Vector[TraceSegment] = {
    val nodeSeq = turtlePoints match {
      case Some((p1, p2)) => Vector(TraceSegment(p1, p2, isHop = false))
      case None =>
        turtleHop match {
          case Some((p1, p2)) => Vector(TraceSegment(p1, p2, isHop = true))
          case None           => Vector.empty
        }
    }
    nodeSeq ++ subcalls.flatMap(_.subSegments)
  }

  def subTurns: Vector[TraceTurn] = {
    val nodeSeq = turtleTurn match {
      case Some(tt) => Vector(tt)
      case None     => Vector.empty
    }
    nodeSeq ++ subcalls.flatMap(_.subTurns)
  }

  def hasVisibleSubcall = {
    def visibleSubCall(sme: Seq[MethodEvent]): Boolean = sme match {
      case Seq() => false
      case x +: xs =>
        if (x.visible)
          true
        else if (visibleSubCall(x.subcalls)) true
        else visibleSubCall(xs)
    }
    visibleSubCall(subcalls)
  }
}
