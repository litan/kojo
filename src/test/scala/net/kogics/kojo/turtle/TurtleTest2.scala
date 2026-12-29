package net.kogics.kojo.turtle

import org.junit.runner.RunWith
import org.scalacheck.Prop.forAll
import org.scalacheck.Prop.propBoolean
import org.scalatest.FunSuite
import org.scalatest.Matchers
import org.scalatestplus.scalacheck.Checkers
import org.scalatest.junit.JUnitRunner
import net.kogics.kojo.lite.NoOpKojoCtx
import net.kogics.kojo.lite.canvas.SpriteCanvas
import net.kogics.kojo.util.Utils
import org.scalacheck.Gen
import org.scalatest.BeforeAndAfter

@RunWith(classOf[JUnitRunner])
@annotation.nowarn
class TurtleTest2 extends FunSuite with Matchers with BeforeAndAfter {
  val kojoCtx = new NoOpKojoCtx
  val spriteCanvas = new SpriteCanvas(kojoCtx)
  //  val spriteCanvas = new NoOpSCanvas
  val turtle = new Turtle(spriteCanvas, "/images/turtle32.png", 0, 0)
  def gen = Gen.choose(-1000.0, 1000.0)

  before {
    turtle.init()
    turtle.setAnimationDelay(0)
  }

  test("arc1") {
    turtle.setPosition(100, 50)
    turtle.arc2(100, 45)
    val pos = turtle.position
    pos.x shouldBe 100 * math.cos(45.toRadians) +- 0.001
    pos.y shouldBe (50 + 100 * math.sin(45.toRadians)) +- 0.001
  }

  test("arcs") {
    val prop = forAll(gen, gen, gen) { (x: Double, y: Double, a: Double) =>
      (a > 20 && a < 1000 && a != 0) ==> {
        turtle.setPosition(x, y)
        turtle.setHeading(90)
        turtle.arc2(100, a)
        val pos = turtle.position
        Utils.doublesEqual(x - (100 - 100 * math.cos(a.toDouble.toRadians)), pos.x, 0.001) &&
          Utils.doublesEqual(y + 100 * math.sin(a.toDouble.toRadians), pos.y, 0.001)
      }
    }
    Checkers.check(prop)
  }

  test("lastLine and lastHop without animation") {
    turtle.forward(50)
    val line = turtle.lastLine.get
    line._1.x shouldBe 0.0 +- 0.001
    line._1.y shouldBe 0.0 +- 0.001
    line._2.x shouldBe 0.0 +- 0.001
    line._2.y shouldBe 50.0 +- 0.001
    turtle.lastHop shouldBe None

    turtle.hop(30)
    turtle.lastLine shouldBe None
    val hop1 = turtle.lastHop.get
    hop1._1.x shouldBe 0.0 +- 0.001
    hop1._1.y shouldBe 50.0 +- 0.001
    hop1._2.x shouldBe 0.0 +- 0.001
    hop1._2.y shouldBe 80.0 +- 0.001

    turtle.penUp()
    turtle.forward(-20)
    turtle.penDown()
    turtle.lastLine shouldBe None
    val hop2 = turtle.lastHop.get
    hop2._1.x shouldBe 0.0 +- 0.001
    hop2._1.y shouldBe 80.0 +- 0.001
    hop2._2.x shouldBe 0.0 +- 0.001
    hop2._2.y shouldBe 60.0 +- 0.001

    turtle.forward(10)
    turtle.lastLine shouldBe defined
    turtle.lastHop shouldBe None
  }

  test("lastHop with animation captures full start-to-end segment") {
    turtle.setAnimationDelay(50)
    turtle.hop(50)
    turtle.lastLine shouldBe None
    val hop = turtle.lastHop.get
    hop._1.x shouldBe 0.0 +- 0.001
    hop._1.y shouldBe 0.0 +- 0.001
    hop._2.x shouldBe 0.0 +- 0.001
    hop._2.y shouldBe 50.0 +- 0.001
  }
}