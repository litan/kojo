package net.kogics.kojo
package lite.trace

import java.awt.Color
import java.awt.Font
import java.awt.Point
import java.awt.geom.Point2D
import java.io.ByteArrayOutputStream
import java.io.PrintStream

import scala.Vector

import org.jmock.Expectations
import org.jmock.Expectations.any
import org.jmock.Expectations.returnValue
import org.jmock.Mockery
import org.jmock.lib.legacy.ClassImposteriser
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.scalatest.Matchers

import net.kogics.kojo.core.SCanvas
import net.kogics.kojo.core.Turtle
import net.kogics.kojo.lite.Builtins
import net.kogics.kojo.lite.DrawingCanvasAPI
import net.kogics.kojo.lite.NoOpRunContext
import net.kogics.kojo.lite.NoOpSCanvas
import net.kogics.kojo.turtle.TurtleWorldAPI

import edu.umd.cs.piccolo.activities.PActivity

@RunWith(classOf[org.jmock.integration.junit4.JMock])
class TraceTest extends Matchers {

  val context: Mockery = new Mockery() {
    {
      setImposteriser(ClassImposteriser.INSTANCE)
    }
  }
  var nameCounter = 0
  def getMockTurtleName: String = "Turtle #" + nameCounter
  def incCounter = { nameCounter = nameCounter + 1 }
  def newMockTurtle = { context.mock(classOf[core.Turtle], getMockTurtleName).asInstanceOf[core.Turtle] }
  var mockTurtle: Turtle = _

  var startEvents: Vector[MethodEvent] = _
  var endEvents: Vector[MethodEvent] = _
  var traceListener: TraceListener = _
  var sCanvas: SCanvas = _
  var TSCanvas: DrawingCanvasAPI = _
  var Tw: TurtleWorldAPI = _
  val builtins = context.mock(classOf[Builtins]).asInstanceOf[Builtins]
  var tracer: Tracing = _

  @Before
  def initTracer: Unit = {
    incCounter
    mockTurtle = newMockTurtle
    startEvents = Vector[MethodEvent]()
    endEvents = Vector[MethodEvent]()

    traceListener = new TraceListener {
      def onStart(): Unit = {}
      def onMethodEnter(me: MethodEvent): Unit = {
        startEvents :+= me
      }
      def onMethodExit(me: MethodEvent): Unit = {
        endEvents :+= me
      }
      def onEnd(): Unit = {}
    }

    sCanvas = new NoOpSCanvas {
      override val turtle0 = mockTurtle
      override def animateActivity(a: PActivity): Unit = {
        a.getDelegate().activityFinished(a)
      }
    }
    TSCanvas = new DrawingCanvasAPI(sCanvas)
    Tw = new TurtleWorldAPI(sCanvas.turtle0)

    tracer = new Tracing(builtins, traceListener, new NoOpRunContext)
  }

  @Test
  def movTest1: Unit = {
    //Rich Turtle Command functions
    val code = """clear()
turn(10)
forward(100)
right(40)
back(100)
left(40)
back()
left()
right()      
"""
    context.checking(new Expectations {
      oneOf(mockTurtle).turn(10.0)
      oneOf(mockTurtle).forward(100.0)
      oneOf(mockTurtle).turn(-40.0)
      oneOf(mockTurtle).forward(-100.0)
      oneOf(mockTurtle).turn(40.0)
      oneOf(mockTurtle).forward(-25.0)
      oneOf(mockTurtle).turn(90.0)
      oneOf(mockTurtle).turn(-90.0)

      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(300))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    startEvents.size should be(9)
    endEvents.size should be(0)

    context.assertIsSatisfied()
  }

  @Test
  def areaTest: Unit = {
    //Rich Turtle Command functions
    val code = """clear()
forward()
right()
forward()
right()
forward()
right()
forward()
right()
area
"""
    context.checking(new Expectations {
      oneOf(mockTurtle).forward(25.0)
      oneOf(mockTurtle).turn(-90.0)
      oneOf(mockTurtle).forward(25.0)
      oneOf(mockTurtle).turn(-90.0)
      oneOf(mockTurtle).forward(25.0)
      oneOf(mockTurtle).turn(-90.0)
      oneOf(mockTurtle).forward(25.0)
      oneOf(mockTurtle).turn(-90.0)

      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(300))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    startEvents.size should be(10)
    endEvents.size should be(1)

    endEvents(0).pret.toDouble should be(625.0 +- 0.01)
  }

  @Test
  def movTest2: Unit = {
    //TurtleMover movement functions
    val code = """clear()
forward()
towards(new Point(10,10))
setPosition(0, 20)
setPosition(new Point(30, 20))
changePosition(10, 10)
hop()
hop(10)
jumpTo(new Point(0, 0))
moveTo(40, 0)
position
moveTo(new Point(40, 10))
towards(10,10)
heading
direction
setHeading(270)
jumpTo(0, 30)
home()
perimeter
"""

    val pos = new Point(40, 0)
    pos.setLocation(40.00, 0.00)

    context.checking(new Expectations {
      oneOf(mockTurtle).forward(25.0)
      oneOf(mockTurtle).towards(10.0, 10.0)
      oneOf(mockTurtle).jumpTo(0.0, 20.0)
      oneOf(mockTurtle).jumpTo(30.0, 20.0)
      oneOf(mockTurtle).changePosition(10.0, 10.0)

      //hop()
      oneOf(mockTurtle).penUp()
      oneOf(mockTurtle).forward(25.0)
      oneOf(mockTurtle).penDown()

      //hop(10)
      oneOf(mockTurtle).penUp()
      oneOf(mockTurtle).forward(10.0)
      oneOf(mockTurtle).penDown()

      oneOf(mockTurtle).jumpTo(0.0, 0.0)

      //moveTo(40, 0)
      oneOf(mockTurtle).towards(40.0, 0.0)
      oneOf(mockTurtle).forward(40.0)

      //moveTo(new Point(40, 10))
      oneOf(mockTurtle).towards(40.0, 10.0)
      oneOf(mockTurtle).forward(10.0)

      oneOf(mockTurtle).towards(10.0, 10.0)

      //setHeading
      oneOf(mockTurtle).turn(90.0)

      oneOf(mockTurtle).jumpTo(0.0, 30.0)

      //home
      oneOf(mockTurtle).towards(0.0, 0.0)
      oneOf(mockTurtle).forward(30.0)
      oneOf(mockTurtle).turn(-180.0)

      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      one(builtins).random(1000); will(returnValue(300))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    startEvents.size should be(19)
    endEvents.size should be(4)

    val position = endEvents(0)
    // Point.toString is localized in the traced JVM; compare the coordinates
    // independently of the digit shapes used by its display locale.
    val positionText = position.pret.map { c =>
      val digit = Character.digit(c, 10)
      if (digit < 0) c else ('0' + digit).toChar
    }
    assert(positionText === "Point(40.00 , 0.00)" || positionText === "Point(40,00 , 0,00)")

    val heading = endEvents(1)
    assert(heading.pret === "180.0")

    val direction = endEvents(2)
    assert(direction.pret === "180.0")

    val perimeter = endEvents(3)
    assert(perimeter.pret === "105.0")

    context.assertIsSatisfied()
  }

  @Test
  def styleTest1: Unit = {
    //non-movement TurtleMover functions
    val code = """clear()
setPenColor(black)
setPenColor(new Color(10,10,10))
setPenThickness(10)
setFillColor(black)
setFillColor(new Color(10,10,10))
saveStyle()
restoreStyle()
savePosHe()
restorePosHe()
setAnimationDelay(10)
beamsOn()
beamsOff()
write("Hello World")
visible()
invisible()
write(black)
setPenFontSize(12)
setPenFont(new Font("Arial", 0, 18))
style
"""
    val testFont = new Font("Arial", 0, 18)
    val (x, y, z) = (testFont.getFontName, testFont.getStyle, testFont.getSize)

    context.checking(new Expectations {
      oneOf(mockTurtle).setPenColor(Color.black)
      oneOf(mockTurtle).setPenColor(new Color(10, 10, 10))
      oneOf(mockTurtle).setPenThickness(10.0)
      oneOf(mockTurtle).setFillColor(Color.black)
      oneOf(mockTurtle).setFillColor(new Color(10, 10, 10))
      oneOf(mockTurtle).saveStyle()
      oneOf(mockTurtle).restoreStyle()
      oneOf(mockTurtle).savePosHe()
      oneOf(mockTurtle).restorePosHe()
      oneOf(mockTurtle).setAnimationDelay(10)
      oneOf(mockTurtle).beamsOn()
      oneOf(mockTurtle).beamsOff()
      oneOf(mockTurtle).write("Hello World")
      oneOf(mockTurtle).visible()
      oneOf(mockTurtle).invisible()
      oneOf(mockTurtle).write(Color.black.toString)
      allowing(mockTurtle).write(`with`(any(classOf[String])))
      oneOf(mockTurtle).setPenFontSize(12)

      oneOf(mockTurtle).setPenFont(new Font(x, y, z))

      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(300))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    startEvents.size should be(23)
    endEvents.size should be(4)

    val style = endEvents(3)
    style.pret should fullyMatch regex """Style\(java.awt.Color\[r=10,g=10,b=10\],10.0,java.awt.Color\[r=10,g=10,b=10\],java.awt.Font\[family=.*,name=Arial,style=plain,size=18\],true\)"""

    context.assertIsSatisfied()
  }

  @Test
  def costumeTest: Unit = {
    //Rich Turtle Command functions
    val code = """clear()
setCostume(Background.trainTrack)
setCostumes(Costume.bat1, Costume.bat2)
nextCostume()
scaleCostume(0.5)
"""
    context.checking(new Expectations {
      oneOf(mockTurtle).setCostume("/media/backgrounds/train-tracks3.gif")
      oneOf(mockTurtle).setCostumes(Vector("/media/costumes/bat1-a.png", "/media/costumes/bat1-b.png"))
      oneOf(mockTurtle).nextCostume()
      oneOf(mockTurtle).scaleCostume(0.5)
      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(300))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    startEvents.size should be(11)
    endEvents.size should be(6)

    context.assertIsSatisfied()
  }

  @Test
  def hopTraceTest: Unit = {
    val code = """clear()
def stepAndHop() {
  forward(50)
  hop(30)
  penUp()
  forward(-30)
  penDown()
  forward(50)
}
stepAndHop()
"""
    val p0 = new Point2D.Double(0, 0)
    val p1 = new Point2D.Double(0, 50)
    val p2 = new Point2D.Double(0, 80)
    val p3 = new Point2D.Double(0, 50)
    val p4 = new Point2D.Double(0, 100)

    val seq = context.sequence("moves")

    context.checking(new Expectations {
      oneOf(mockTurtle).forward(50.0); inSequence(seq)
      oneOf(mockTurtle).lastLine; inSequence(seq); will(returnValue(Some((p0, p1))))

      // hop(30)
      oneOf(mockTurtle).penUp(); inSequence(seq)
      oneOf(mockTurtle).forward(30.0); inSequence(seq)
      oneOf(mockTurtle).lastLine; inSequence(seq); will(returnValue(None))
      oneOf(mockTurtle).lastHop; inSequence(seq); will(returnValue(Some((p1, p2))))
      oneOf(mockTurtle).penDown(); inSequence(seq)

      // penUp(); forward(-30); penDown()
      oneOf(mockTurtle).penUp(); inSequence(seq)
      oneOf(mockTurtle).forward(-30.0); inSequence(seq)
      oneOf(mockTurtle).lastLine; inSequence(seq); will(returnValue(None))
      oneOf(mockTurtle).lastHop; inSequence(seq); will(returnValue(Some((p2, p3))))
      oneOf(mockTurtle).penDown(); inSequence(seq)

      oneOf(mockTurtle).forward(50.0); inSequence(seq)
      oneOf(mockTurtle).lastLine; inSequence(seq); will(returnValue(Some((p3, p4))))

      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(300))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)

    val fnEvt = startEvents.find(_.methodName == "stepAndHop").get
    fnEvt.subSegments should be(
      Vector(
        TraceSegment(p0, p1, isHop = false),
        TraceSegment(p1, p2, isHop = true),
        TraceSegment(p2, p3, isHop = true),
        TraceSegment(p3, p4, isHop = false)
      )
    )

    val hopEvt = startEvents.find(_.methodName == "hop").get
    hopEvt.subSegments should be(Vector(TraceSegment(p1, p2, isHop = true)))

    context.assertIsSatisfied()
  }

  @Test
  def batchSegmentsTest: Unit = {
    val p0 = new Point2D.Double(0, 0)
    val p1 = new Point2D.Double(0, 50)
    val p2 = new Point2D.Double(50, 50)
    val p3 = new Point2D.Double(50, 100)
    val p4 = new Point2D.Double(100, 100)
    val pJump = new Point2D.Double(200, 200)
    val pEnd = new Point2D.Double(200, 250)

    val segments = Vector(
      TraceSegment(p0, p1, isHop = false),
      TraceSegment(p1, p2, isHop = false),
      TraceSegment(p2, p3, isHop = true),
      TraceSegment(p3, p4, isHop = true),
      TraceSegment(pJump, pEnd, isHop = true)
    )

    TraceSegment.batch(segments) should be(
      Vector(
        TraceRun(Vector(p0, p1, p2), isHop = false),
        TraceRun(Vector(p2, p3, p4), isHop = true),
        TraceRun(Vector(pJump, pEnd), isHop = true)
      )
    )

    TraceSegment.batch(Vector.empty) should be(Vector.empty)
  }

  @Test
  def chevronsTest: Unit = {
    // Single straight forward move north: 1 chevron at 65% pointing +y
    val fwdRun = TraceRun(Vector(new Point2D.Double(0, 0), new Point2D.Double(0, 100)), isHop = false)
    val fwdChs = TraceSegment.chevrons(fwdRun)
    fwdChs.size should be(1)
    fwdChs(0).tip.x should be(0.0 +- 0.001)
    fwdChs(0).tip.y should be(65.0 +- 0.001)
    fwdChs(0).left.y should be < fwdChs(0).tip.y
    fwdChs(0).right.y should be < fwdChs(0).tip.y
    val dart = fwdChs(0).dartPoints
    dart.size should be(5)
    dart.head should be(dart.last)
    dart(3).y should be > fwdChs(0).left.y
    dart(3).y should be < fwdChs(0).tip.y

    // Reverse hop south over the same line: 1 chevron at 35% pointing -y (non-overlapping)
    val hopRun = TraceRun(Vector(new Point2D.Double(0, 100), new Point2D.Double(0, 0)), isHop = true)
    val hopChs = TraceSegment.chevrons(hopRun)
    hopChs.size should be(1)
    hopChs(0).tip.x should be(0.0 +- 0.001)
    hopChs(0).tip.y should be(35.0 +- 0.001)
    hopChs(0).left.y should be > hopChs(0).tip.y
    hopChs(0).right.y should be > hopChs(0).tip.y

    // Very short move (like dot): no chevron
    val dotRun = TraceRun(Vector(new Point2D.Double(0, 0), new Point2D.Double(0, 0.01)), isHop = false)
    TraceSegment.chevrons(dotRun) should be(Vector.empty)

    // Quarter circle arc of radius 100 (90 tiny 1-degree chords, total length ~157): 1 chevron
    val arcPts = (0 to 90).map { deg =>
      val rad = math.toRadians(deg)
      new Point2D.Double(100.0 * math.cos(rad), 100.0 * math.sin(rad))
    }.toVector
    val arcChs = TraceSegment.chevrons(TraceRun(arcPts, isHop = false))
    arcChs.size should be(1)

    // Full circle of radius 100 (360 tiny chords, total length ~628): 3 evenly spaced chevrons
    val circlePts = (0 to 360).map { deg =>
      val rad = math.toRadians(deg)
      new Point2D.Double(100.0 * math.cos(rad), 100.0 * math.sin(rad))
    }.toVector
    val circleChs = TraceSegment.chevrons(TraceRun(circlePts, isHop = false))
    circleChs.size should be(3)
  }

  @Test
  def turnGeometryTest: Unit = {
    val pos = new Point2D.Double(10, 20)

    // right(120) from East (0 rad) -> clockwise sweep of -120 deg to -2*pi/3
    val cwTurn = TraceTurn(pos, 0.0, math.toRadians(240.0), -120.0)
    val cwGeom = TraceTurn.geometry(cwTurn)
    cwGeom.oldRay.size should be(2)
    cwGeom.newRay.size should be(2)
    cwGeom.arcPoints.size should be > 20
    cwGeom.wedgePoints.head should be(pos)
    cwGeom.wedgePoints.last should be(pos)
    // First arc point after start should move clockwise (y < pos.y)
    cwGeom.arcPoints(1).y should be < pos.y
    cwGeom.arrow should be(defined)

    // left(90) from East (0 rad) -> counter-clockwise sweep of +90 deg to pi/2 at base radius
    val ccwTurn = TraceTurn(pos, 0.0, math.Pi / 2, 90.0)
    val ccwGeom = TraceTurn.geometry(ccwTurn)
    ccwGeom.arcPoints(1).y should be > pos.y
    ccwGeom.arcPoints.last.x should be(pos.x +- 0.001)
    ccwGeom.arcPoints.last.y should be(pos.y + TraceTurn.BaseArcRadius +- 0.001)
    ccwGeom.arrow should be(defined)

    // Small angle (15 deg): expands arc radius to MaxArcRadius while keeping RayLen compact
    val small15 = TraceTurn(pos, 0.0, math.toRadians(15.0), 15.0)
    val small15Geom = TraceTurn.geometry(small15)
    small15Geom.arcPoints.head.x should be(pos.x + TraceTurn.MaxArcRadius +- 0.001)
    small15Geom.oldRay(1).x should be(pos.x + TraceTurn.RayLen +- 0.001)
    small15Geom.arrow should be(defined)

    // Small angle (10 deg): arc + wedge at MaxArcRadius, omits cramped arrowhead
    val small10 = TraceTurn(pos, 0.0, math.toRadians(10.0), 10.0)
    val small10Geom = TraceTurn.geometry(small10)
    small10Geom.arcPoints should not be empty
    small10Geom.wedgePoints should not be empty
    small10Geom.arrow should be(None)

    // Tiny turn (< 5 deg, e.g. right(1)): compact rays, no arc/wedge/arrow
    val tinyTurn = TraceTurn(pos, 0.0, math.toRadians(1.0), 1.0)
    val tinyGeom = TraceTurn.geometry(tinyTurn)
    tinyGeom.oldRay(1).x should be(pos.x + TraceTurn.RayLen +- 0.001)
    tinyGeom.arcPoints should be(Vector.empty)
    tinyGeom.wedgePoints should be(Vector.empty)
    tinyGeom.arrow should be(None)

    // Normalized shortest delta across 0/360 wraparound
    TraceTurn.normalizedDeltaDeg(math.toRadians(10.0), math.toRadians(350.0)) should be(-20.0 +- 0.001)
    TraceTurn.normalizedDeltaDeg(math.toRadians(350.0), math.toRadians(10.0)) should be(20.0 +- 0.001)
  }

  @Test
  def compileErrorDoesNotStartTraceOrWriteToStderr: Unit = {
    var listenerStarts = 0
    var listenerEnds = 0
    var compileStarts = 0
    var compileErrors = 0
    var internalErrors = 0
    val errors = new StringBuilder
    var smartErrors = Vector.empty[(String, Int, Int, Int)]

    val recordingListener = new TraceListener {
      def onStart(): Unit = { listenerStarts += 1 }
      def onMethodEnter(me: MethodEvent): Unit = {}
      def onMethodExit(me: MethodEvent): Unit = {}
      def onEnd(): Unit = { listenerEnds += 1 }
    }

    val recordingRunCtx = new NoOpRunContext {
      override def onCompileStart(): Unit = { compileStarts += 1 }
      override def onCompileError(): Unit = { compileErrors += 1 }
      override def onInternalCompilerError(): Unit = { internalErrors += 1 }
      override def reportError(errMsg: String): Unit = { errors.append(errMsg) }
      override def reportSmartError(errText: String, line: Int, column: Int, offset: Int): Unit = {
        smartErrors :+= ((errText, line, column, offset))
      }
    }

    val errorTracer = new Tracing(builtins, recordingListener, recordingRunCtx)
    val code = "clear()\nnonExistentTraceOp()\n"

    val prevErr = System.err
    val errBuf = new ByteArrayOutputStream()
    System.setErr(new PrintStream(errBuf))
    try {
      errorTracer.realTrace(code)
    }
    finally {
      System.setErr(prevErr)
    }

    compileStarts should be(1)
    compileErrors should be(1)
    internalErrors should be(0)
    listenerStarts should be(0)
    listenerEnds should be(0)
    errBuf.toString should be("")

    val expectedHeader =
      "This script cannot be traced because it either has an error\n" +
        "or uses an operation that is not supported under tracing.\n\n"
    errors.toString should startWith(expectedHeader)
    errors.toString should include("not found: value nonExistentTraceOp")
    errors.toString.indexOf(expectedHeader) should be < errors.toString.indexOf("Error[2,1]:")
    smartErrors.size should be(1)
    val (errLine, lineNum, colNum, offset) = smartErrors.head
    errLine should be("nonExistentTraceOp()\n")
    lineNum should be(2)
    colNum should be(1)
    offset should be("clear()\n".length)
  }

  @Test
  def pictureCompileErrorReportsStandardMessageWithoutStartingTrace: Unit = {
    var listenerStarts = 0
    var listenerEnds = 0
    var compileErrors = 0
    val errors = new StringBuilder

    val recordingListener = new TraceListener {
      def onStart(): Unit = { listenerStarts += 1 }
      def onMethodEnter(me: MethodEvent): Unit = {}
      def onMethodExit(me: MethodEvent): Unit = {}
      def onEnd(): Unit = { listenerEnds += 1 }
    }

    val recordingRunCtx = new NoOpRunContext {
      override def onCompileError(): Unit = { compileErrors += 1 }
      override def reportError(errMsg: String): Unit = { errors.append(errMsg) }
    }

    val errorTracer = new Tracing(builtins, recordingListener, recordingRunCtx)
    errorTracer.realTrace("val p = Picture.rectangle(10, 10)\n")

    compileErrors should be(1)
    listenerStarts should be(0)
    listenerEnds should be(0)
    val expectedHeader =
      "This script cannot be traced because it either has an error\n" +
        "or uses an operation that is not supported under tracing.\n\n"
    errors.toString should startWith(expectedHeader)
    errors.toString.indexOf(expectedHeader) should be < errors.toString.indexOf("Error[1,")
  }

  @Test
  def breakpointIsNoOpDuringTraceAndPreservesNesting: Unit = {
    val code = """clear()
repeat(3) {
  forward(50)
  breakpoint("after pass")
}
"""
    context.checking(new Expectations {
      exactly(3).of(mockTurtle).forward(50.0)
      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(311))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    context.assertIsSatisfied()

    val forwards = startEvents.filter(_.methodName == "forward")
    val breakpoints = startEvents.filter(_.methodName == "breakpoint")

    forwards.size should be(3)
    breakpoints.size should be(3)
    forwards.map(_.level).distinct.size should be(1)
    breakpoints.map(_.level).distinct should be(forwards.map(_.level).distinct)
    breakpoints.foreach { bp =>
      bp.args should be(Seq("""msg = "after pass""""))
      bp.callerLineNum should be(4)
    }
  }

  @Test
  def methodEntryExceptionDoesNotCorruptTraceNesting: Unit = {
    val code = """clear()
repeat(3) {
  forward(50)
  print("boom")
}
"""
    context.checking(new Expectations {
      exactly(3).of(mockTurtle).forward(50.0)
      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(312))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
      exactly(3).of(builtins).print("boom"); will(Expectations.throwException(new RuntimeException("boom")))
    })

    tracer.realTrace(code)
    context.assertIsSatisfied()

    val forwards = startEvents.filter(_.methodName == "forward")
    forwards.size should be(3)
    forwards.map(_.level).distinct.size should be(1)
  }

  @Test
  def picStackRowColTraceCleanly: Unit = {
    val code = """val p1 = Picture { forward(20) }
val p2 = Picture { forward(30) }
val p3 = Picture { forward(40) }
val stacked = picStack(p1, p2)
val row = picRow(p1, p2)
val col = picCol(p1, p2, p3)
"""
    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(313))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    context.assertIsSatisfied()

    val gpics = tracer.pictures.values.collect { case g: net.kogics.kojo.picture.GPics => g }.toList
    val hpics = tracer.pictures.values.collect { case h: net.kogics.kojo.picture.HPics => h }.toList
    val vpics = tracer.pictures.values.collect { case v: net.kogics.kojo.picture.VPics => v }.toList
    gpics.map(_.pics.size) should be(List(2))
    hpics.map(_.pics.size) should be(List(2))
    vpics.map(_.pics.size) should be(List(3))
  }

  @Test
  def zoomOneArgAndThreeArgForwardCorrectValues: Unit = {
    var zoom1Calls = Vector.empty[Double]
    var zoom3Calls = Vector.empty[(Double, Double, Double)]
    val recordingCanvas = new NoOpSCanvas {
      override val turtle0 = mockTurtle
      override def zoom(factor: Double): Unit = { zoom1Calls :+= factor }
      override def zoom(factor: Double, cx: Double, cy: Double): Unit = { zoom3Calls :+= ((factor, cx, cy)) }
    }
    val recordingTSCanvas = new DrawingCanvasAPI(recordingCanvas)

    val code = """clear()
zoom(2.5)
zoom(1.5, 10, 20)
"""
    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(314))
      allowing(builtins).TSCanvas; will(returnValue(recordingTSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    context.assertIsSatisfied()

    zoom1Calls should be(Vector(2.5))
    zoom3Calls should be(Vector((1.5, 10.0, 20.0)))
  }

  @Test
  def nonColorPaintAndNullColorDoNotDisableTracing: Unit = {
    val code = """clear()
setFillColor(new java.awt.GradientPaint(0, 0, red, 10, 10, blue))
setPenColor(null)
setPenColor(new Color(10, 20, 30, 40))
forward(50)
"""
    context.checking(new Expectations {
      oneOf(mockTurtle).setPenColor(null)
      oneOf(mockTurtle).setPenColor(new Color(10, 20, 30, 40))
      oneOf(mockTurtle).forward(50.0)
      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(315))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    context.assertIsSatisfied()

    startEvents.map(_.methodName) should contain("forward")
  }

  @Test
  def printNonStringValuesTracesCleanly: Unit = {
    val code = """print("hi")
print(42)
print(null)
println(99)
"""
    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(316))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
      oneOf(builtins).print("hi")
      oneOf(builtins).print("42")
      oneOf(builtins).print("null")
      oneOf(builtins).print("99\n")
    })

    tracer.realTrace(code)
    context.assertIsSatisfied()
  }

  @Test
  def voidMethodWithVisibleSubcallEmitsExitEventWithoutGui: Unit = {
    val code = """def step(): Unit = {
  forward(50)
}
step()
"""
    context.checking(new Expectations {
      oneOf(mockTurtle).forward(50.0)
      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(317))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    tracer.realTrace(code)
    context.assertIsSatisfied()

    endEvents.map(_.methodName) should contain("step")
  }

  @Test
  def onEndCalledOnceAndCurrPictureResetBetweenTraces: Unit = {
    var starts = 0
    var ends = 0
    val countingListener = new TraceListener {
      def onStart(): Unit = { starts += 1 }
      def onMethodEnter(me: MethodEvent): Unit = {}
      def onMethodExit(me: MethodEvent): Unit = {}
      def onEnd(): Unit = { ends += 1 }
    }
    val localTracer = new Tracing(builtins, countingListener, new NoOpRunContext)
    localTracer.currPicture = Some(net.kogics.kojo.picture.Pic { _ => }(TSCanvas.tCanvas))

    context.checking(new Expectations {
      oneOf(mockTurtle).forward(50.0)
      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(318))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    localTracer.realTrace("clear()\nforward(50)\n")
    context.assertIsSatisfied()

    starts should be(1)
    ends should be(1)
    localTracer.currPicture should be(None)
  }

  @Test
  def unsupportedPictureWrapperDrawDoesNotCrash: Unit = {
    val headlessCanvas = new TracingBuiltins.TracingTSCanvas
    val headlessTSCanvas = new DrawingCanvasAPI(headlessCanvas)
    val headlessTw = new TurtleWorldAPI(headlessCanvas.turtle0)

    val code = """val p = net.kogics.kojo.picture.Stroke(red)(Picture { forward(20) })
p.draw()
forward(50)
"""
    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(319))
      allowing(builtins).TSCanvas; will(returnValue(headlessTSCanvas))
      allowing(builtins).Tw; will(returnValue(headlessTw))
    })

    val prevOut = System.out
    val outBuf = new ByteArrayOutputStream()
    System.setOut(new PrintStream(outBuf))
    try {
      tracer.realTrace(code)
    }
    finally {
      System.setOut(prevOut)
    }
    context.assertIsSatisfied()

    outBuf.toString should not include ("[Exception]")
    startEvents.map(_.methodName) should contain("draw")
    startEvents.map(_.methodName) should contain("forward")
  }

  @Test
  def concurrentTraceIgnoredWhileActiveAndStopNotifiesOnce: Unit = {
    val entered = new java.util.concurrent.CountDownLatch(1)
    val release = new java.util.concurrent.CountDownLatch(1)
    var compileStarts = 0
    var starts = 0
    var ends = 0
    var localTracer: Tracing = null

    val listener = new TraceListener {
      def onStart(): Unit = {
        starts += 1
        entered.countDown()
        release.await()
      }
      def onMethodEnter(me: MethodEvent): Unit = {
        if (me.methodName == "forward") {
          localTracer.stop()
        }
      }
      def onMethodExit(me: MethodEvent): Unit = {}
      def onEnd(): Unit = { ends += 1 }
    }
    val runCtx = new NoOpRunContext {
      override def onCompileStart(): Unit = { compileStarts += 1 }
    }
    localTracer = new Tracing(builtins, listener, runCtx)

    context.checking(new Expectations {
      allowing(mockTurtle).forward(10.0)
      allowing(mockTurtle).lastLine; will(returnValue(None))
      allowing(mockTurtle).lastHop; will(returnValue(None))
      allowing(mockTurtle).lastTurn; will(returnValue(None))
    })

    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(320))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
    })

    val t1 = new Thread(new Runnable {
      def run(): Unit = localTracer.realTrace("clear()\nrepeat(50) { forward(10) }\n")
    })
    t1.start()
    entered.await(30, java.util.concurrent.TimeUnit.SECONDS) should be(true)

    // Concurrent trace call while first trace is active should be ignored immediately
    localTracer.realTrace("clear()\nforward(10)\n")
    compileStarts should be(1)
    starts should be(1)

    release.countDown()
    t1.join(30000)

    t1.isAlive should be(false)
    starts should be(1)
    ends should be(1)
  }

  @Test
  def arc2AtFastSpeedPopulatesSubSegmentsSynchronously: Unit = {
    val headlessCanvas = new TracingBuiltins.TracingTSCanvas
    val headlessTSCanvas = new DrawingCanvasAPI(headlessCanvas)
    val headlessTw = new TurtleWorldAPI(headlessCanvas.turtle0)

    val code = """clear()
setSpeed(superFast)
arc2(50, 90)
"""
    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(321))
      allowing(builtins).TSCanvas; will(returnValue(headlessTSCanvas))
      allowing(builtins).Tw; will(returnValue(headlessTw))
    })

    var arcSegmentsAtEnter = 0
    val arcListener = new TraceListener {
      def onStart(): Unit = {}
      def onMethodEnter(me: MethodEvent): Unit = {
        if (me.methodName == "arc2") {
          arcSegmentsAtEnter = me.subSegments.size
        }
      }
      def onMethodExit(me: MethodEvent): Unit = {}
      def onEnd(): Unit = {}
    }

    val arcTracer = new Tracing(builtins, arcListener, new NoOpRunContext)
    arcTracer.realTrace(code)
    context.assertIsSatisfied()

    arcSegmentsAtEnter should be > 0
  }

  @Test
  def targetToStringHandlesNullResultAndOverloadedUnloadedParam: Unit = {
    val code = """class UnloadedParam
class NullToString {
  def toString(p: UnloadedParam): String = "overloaded"
  override def toString: String = null
}
def makeObj() = new NullToString
val obj = makeObj()
print(obj)
"""
    context.checking(new Expectations {
      oneOf(builtins).random(1000); will(returnValue(322))
      allowing(builtins).TSCanvas; will(returnValue(TSCanvas))
      allowing(builtins).Tw; will(returnValue(Tw))
      oneOf(builtins).print("null")
    })

    val prevOut = System.out
    val outBuf = new ByteArrayOutputStream()
    System.setOut(new PrintStream(outBuf))
    try {
      tracer.realTrace(code)
    }
    finally {
      System.setOut(prevOut)
    }
    context.assertIsSatisfied()

    outBuf.toString should not include ("error in invokeMethod")
    val makeObjExit = endEvents.find(_.methodName == "makeObj")
    makeObjExit.map(_.pret) should be(Some("null"))
  }
}
