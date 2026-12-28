/*
 * Copyright (C) 2013
 *   Bjorn Regnell <bjorn.regnell@cs.lth.se>,
 *   Lalit Pant <pant.lalit@gmail.com>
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

// Hindi Turtle wrapper for Kojo

package net.kogics.kojo.lite.i18n

import net.kogics.kojo.core
import net.kogics.kojo.core.{Fast, Medium, Slow, Speed, SuperFast}
import net.kogics.kojo.doodle
import net.kogics.kojo.lite.CoreBuiltins
import net.kogics.kojo.lite.Builtins
import net.kogics.kojo.xscala.RepeatCommands

object HindiAPI {
  import net.kogics.kojo.core.Turtle
  import java.awt.Color
  var builtins: net.kogics.kojo.lite.CoreBuiltins = _ //unstable reference to module

  trait HindiTurtle {
    def englishTurtle: Turtle
    def पोंछो() = englishTurtle.clear()
    def दिखो() = englishTurtle.visible()
    def छिपो() = englishTurtle.invisible()
    def आगे(कदम: Double) = englishTurtle.forward(कदम)
    def आगे() = englishTurtle.forward(25)
    def दाएँ(कोण: Double) = englishTurtle.right(कोण)
    def दाएँ() = englishTurtle.right(90)
    def बाएँ(कोण: Double) = englishTurtle.left(कोण)
    def बाएँ() = englishTurtle.left(90)
    def छलाँग_लगाओ(x: Double, y: Double) = englishTurtle.jumpTo(x, y)
    def यहाँ_जाओ(x: Double, y: Double) = englishTurtle.moveTo(x, y)
    def कूदो(n: Double) = {
      englishTurtle.saveStyle() //to preserve pen state
      englishTurtle.hop(n) //hop change state to penDown after hop
      englishTurtle.restoreStyle()
    }
    def कूदो(): Unit = कूदो(25)
    def घर() = englishTurtle.home()
    def ओर(x: Double, y: Double) = englishTurtle.towards(x, y)
    def दिशा(कोण: Double) = englishTurtle.setHeading(कोण)
    def वर्तमान_दिशा = englishTurtle.heading
    def पूर्व() = englishTurtle.setHeading(0)
    def पश्चिम() = englishTurtle.setHeading(180)
    def उत्तर() = englishTurtle.setHeading(90)
    def दक्षिण() = englishTurtle.setHeading(-90)
    def एनिमेशन_देरी(n: Long) = englishTurtle.setAnimationDelay(n)
    def लिखो(t: Any) = englishTurtle.write(t)
    def अक्षर_का_आकार(आकार: Int) = englishTurtle.setPenFontSize(आकार)
    def चाप(त्रिज्या: Double, कोण: Double) = englishTurtle.arc(त्रिज्या, math.round(कोण).toInt)
    def वृत्त(त्रिज्या: Double) = englishTurtle.circle(त्रिज्या)
    def स्थान = englishTurtle.position
    def कलम_नीचे() = englishTurtle.penDown()
    def कलम_ऊपर() = englishTurtle.penUp()
    def कलम_नीचे_है = englishTurtle.style.down
    def कलम_का_रंग(रंग: java.awt.Color) = englishTurtle.setPenColor(रंग)
    def भरने_का_रंग(रंग: java.awt.Color) = englishTurtle.setFillColor(रंग)
    def कलम_की_मोटाई(n: Double) = englishTurtle.setPenThickness(n)
    def गति(गति: Speed) = englishTurtle.setSpeed(गति: Speed)
    def शैली_सेव_करो() = englishTurtle.saveStyle()
    def शैली_पुनः_प्रयोग_करो() = englishTurtle.restoreStyle()
    def दिशा_सेव_करो() = englishTurtle.savePosHe()
    def दिशा_पुनः_प्रयोग_करो() = englishTurtle.restorePosHe()
    def प्रकाश_चालू_करो() = englishTurtle.beamsOn()
    def प्रकाश_बंद_करो() = englishTurtle.beamsOff()
    def वेशभूषा_चुनो(फाइल_का_नाम: String) = englishTurtle.setCostume(फाइल_का_नाम)
    def वेशभूषाएँ_चुनो(फाइल_का_नाम: String*) = englishTurtle.setCostumes(फाइल_का_नाम: _*)
    def अगली_वेशभूषा() = englishTurtle.nextCostume()

    val धीमी = core.Slow
    val मध्यम = core.Medium
    val तीव्र = core.Fast
    val अति_तीव्र = core.SuperFast


    //    def saveStyle() = englishTurtle.saveStyle()
    //    def restoreStyle() = englishTurtle.restoreStyle()
    //    def savePosHe() = englishTurtle.savePosHe()
    //    def restorePosHe() = englishTurtle.restorePosHe()
    //    def beamsOn() = englishTurtle.beamsOn()
    //    def beamsOff() = englishTurtle.beamsOff()
    //    def setCostume(fileName: String) = englishTurtle.setCostume(fileName)
    //    def setCostumes(fileName: String*) = englishTurtle.setCostumes(fileName: _*)
    //    def nextCostume() = englishTurtle.nextCostume()
  }
  class कछुआ(override val englishTurtle: Turtle) extends HindiTurtle {
    def this(startX: Double, startY: Double, costumeFileName: String) = this(builtins.TSCanvas.newTurtle(startX, startY, costumeFileName))
    def this(startX: Double, startY: Double) = this(startX, startY, "/images/turtle32.png")
    def this() = this(0, 0)
  }
  class कछुआ0(t0: => Turtle) extends HindiTurtle { //by-name construction as turtle0 is volatile }
    override def englishTurtle: Turtle = t0
  }
  object कछुआ extends कछुआ0(builtins.TSCanvas.turtle0)
  def पोंछो() = builtins.TSCanvas.clear()
  def आउटपुट_पोंछो() = builtins.clearOutput()
  lazy val नीला = builtins.blue
  lazy val लाल = builtins.red
  lazy val पीला = builtins.yellow
  lazy val स्लेटी = builtins.gray
  lazy val हरा = builtins.green
  lazy val बैंगनी = builtins.purple
  lazy val गुलाबी = builtins.pink
  lazy val भूरा = builtins.brown
  lazy val काला = builtins.black
  lazy val सफ़ेद = builtins.white
  lazy val कोई_रंग_नहीं = builtins.noColor

  val रंगक = new HindiColorMaker(doodle.Color)
  implicit class HindiColorMaker(cm: doodle.Color.type) {
    def नीला = cm.blue
    def लाल = cm.red
    def पीला = cm.yellow
    def स्लेटी = cm.gray
    def हरा = cm.green
    def बैंगनी = cm.purple
    def गुलाबी = cm.pink
    def भूरा = cm.brown
    def काला = cm.black
    def सफ़ेद = cm.white
  }

  def पृष्ठभूमि(c: Color) = builtins.setBackground(c)
  def पृष्ठभूमिV(c1: Color, c2: Color) = builtins.TSCanvas.setBackgroundV(c1, c2)

  //  object KcSwe { //Key codes for Swedish keys
  //    lazy val VK_Å = 197
  //    lazy val VK_Ä = 196
  //    lazy val VK_Ö = 214
  //  }

  //loops
  def दोहराओ(n: Int)(block: => Unit): Unit = {
    RepeatCommands.repeat(n) { block }
  }

  def दोहराओ_गिनती_सहित(n: Int)(block: Int => Unit): Unit = {
    RepeatCommands.repeati(n) { i => block(i) }
  }

  def दोहराओ_जब_तक(स्थिति: => Boolean)(block: => Unit): Unit = {
    RepeatCommands.repeatWhile(स्थिति) { block }
  }

  def दोहराओ_प्रत्येक[T](क्रम: Iterable[T])(block: T => Unit): Unit = {
    RepeatCommands.repeatFor(क्रम) { block }
  }

  //simple IO
  def वाक्य_पढ़ो(संदेश: String = "") = builtins.readln(संदेश)

  def पंक्ति_छापो(data: Any) = println(data) //Transferred here from sv.tw.kojo.
  def पंक्ति_छापो() = println()

  //math functions
  def लगभग(संख्या: Number, अंक: Int = 0): Double = {
    val faktor = math.pow(10, अंक).toDouble
    math.round(संख्या.doubleValue * faktor).toLong / faktor
  }
  def यादृच्छिक(ऊपरी_सीमा: Int) = builtins.random(ऊपरी_सीमा)
  def यादृच्छिक_दशमलव_संख्या(ऊपरी_सीमा: Int) = builtins.randomDouble(ऊपरी_सीमा)

  //some type aliases in Swedish
  type पूर्णांक = Int
  type दशमलव_संख्या = Double
  type अक्षरों_की_श्रृंखला = String
}

object HindiInit {
  def preInit(): Unit = LanguageEditorDataRegistry.register(
    LanguageEditorData(hi.keywordList, hi.keywordTemplateMap, hi.codeTemplateMap)
  )

  def init(builtins: CoreBuiltins): Unit = {
    //initialize unstable value
    HindiAPI.builtins = builtins
    builtins match {
      case b: Builtins =>
        println("हिंदी कोजो में आपका स्वागत है!")
        if (b.isScratchPad) {
          println("कोजो अभ्यास पटल बंद करने पर पिछली गतिविधियाँ सेव नहीं होंगी!")
        }

        //        b.setEditorTabSize(2)

        //code completion
        b.addCodeTemplates(
          "hi",
          codeTemplates
        )
        //help texts
        b.addHelpContent(
          "hi",
          helpContent
        )

      case _ =>
    }
  }

  val codeTemplates = Map(
    "आगे" -> "आगे(${कदम})",
    "दाएँ" -> "दाएँ(${कोण})",
    "बाएँ" -> "बाएँ(${कोण})",
    "छलाँग_लगाओ" -> "छलाँग_लगाओ(${x},${y})",
    "यहाँ_जाओ" -> "यहाँ_जाओ(${x},${y})",
    "कूदो" -> "कूदो(${कदम})",
    "घर" -> "घर()",
    "ओर" -> "ओर(${x},${y})",
    "दिशा" -> "दिशा(${कोण})",
    "पूर्व" -> "पूर्व()",
    "पश्चिम" -> "पश्चिम()",
    "उत्तर" -> "उत्तर()",
    "दक्षिण" -> "दक्षिण()",
    "एनिमेशन_देरी" -> "एनिमेशन_देरी(${मिलीसेकंड})",
    "लिखो" -> "लिखो(${पाठ})",
    "अक्षर_का_आकार" -> "अक्षर_का_आकार(${आकार})",
    "चाप" -> "चाप(${त्रिज्या},${कोण})",
    "वृत्त" -> "वृत्त(${त्रिज्या})",
    "दिखो" -> "दिखो()",
    "छिपो" -> "छिपो()",
    "कलम_नीचे" -> "कलम_नीचे()",
    "कलम_ऊपर" -> "कलम_ऊपर()",
    "कलम_नीचे_है" -> "कलम_नीचे_है",
    "कलम_का_रंग" -> "कलम_का_रंग(${रंग})",
    "भरने_का_रंग" -> "भरने_का_रंग(${रंग})",
    "कलम_की_मोटाई" -> "कलम_की_मोटाई(${चौड़ाई})",
    "शैली_सेव_करो" -> "शैली_सेव_करो()",
    "शैली_पुनः_प्रयोग_करो" -> "शैली_पुनः_प्रयोग_करो()",
    "दिशा_सेव_करो" -> "दिशा_सेव_करो()",
    "दिशा_पुनः_प्रयोग_करो" -> "दिशा_पुनः_प्रयोग_करो()",
    "प्रकाश_चालू_करो" -> "प्रकाश_चालू_करो()",
    "प्रकाश_बंद_करो" -> "प्रकाश_बंद_करो()",
    "पोंछो" -> "पोंछो()",
    "आउटपुट_पोंछो" -> "आउटपुट_पोंछो()",
    "पृष्ठभूमि" -> "पृष्ठभूमि(${रंग})",
    "पृष्ठभूमिV" -> "पृष्ठभूमिV(${रंग1},${रंग2})",
    "दोहराओ" -> "दोहराओ(${गिनती}) {\n    ${cursor}\n}",
    "दोहराओ_गिनती_सहित" -> "दोहराओ_गिनती_सहित(${गिनती}) { i =>\n    ${cursor}\n}",
    "दोहराओ_जब_तक" -> "दोहराओ_जब_तक(${स्थिति}) {\n    ${cursor}\n}",
    "दोहराओ_प्रत्येक" -> "दोहराओ_प्रत्येक(${क्रम}) { ${e} =>\n    ${cursor}\n}",
    "पंक्ति_छापो" -> "पंक्ति_छापो(${पाठ})",
    "वाक्य_पढ़ो" -> "वाक्य_पढ़ो(${संदेश})",
    "लगभग" -> "लगभग(${संख्या},${अंक})",
    "यादृच्छिक" -> "यादृच्छिक(${ऊपरी_सीमा})",
    "यादृच्छिक_दशमलव_संख्या" -> "यादृच्छिक_दशमलव_संख्या(${ऊपरी_सीमा})",
    "वेशभूषा_चुनो" -> "वेशभूषा_चुनो(${फाइल_का_नाम})",
    "वेशभूषाएँ_चुनो" -> "वेशभूषाएँ_चुनो(${फाइल_का_नाम})",
    "अगली_वेशभूषा" -> "अगली_वेशभूषा()",
    "गति" -> "गति(${cursor})"
  )

  val helpContent = Map(
    "आगे" -> <div><strong>आगे</strong>(कदम) - कछुए को दिए गए कदमों की संख्या के बराबर आगे बढ़ाता है।</div>.toString,
    "बाएँ" -> <div> <strong>बाएँ</strong>() - कछुए को 90 डिग्री बाएँ घुमाता है। <br/> <strong>बाएँ</strong>(कोण) - कछुए को दिए गए कोण के अनुसार बाएँ घुमाता है। <br/> <strong>बाएँ</strong>(कोण, त्रिज्या) - दिए गए कोण के अनुसार, दी गई त्रिज्या के आधार पर बाएँ घुमाता है। <br/> </div>.toString,
    "दाएँ" -> <div> <strong>दाएँ</strong>() - कछुए को 90 डिग्री दाएँ घुमाता है। <br/> <strong>दाएँ</strong>(कोण) - कछुए को दिए गए कोण के अनुसार दाएँ घुमाता है। <br/> <strong>दाएँ</strong>(कोण, त्रिज्या) - दिए गए कोण के अनुसार, दी गई त्रिज्या के आधार पर दाएँ घुमाता है। <br/> </div>.toString,
    "छलाँग_लगाओ" -> <div> <strong>छलाँग_लगाओ</strong>(x, y) - बिना रेखा बनाए कछुए को (x, y) बिंदु पर रख देता है। कछुए की दिशा नहीं बदलती। <br/> </div>.toString,
    "यहाँ_जाओ" -> <div><strong>यहाँ_जाओ</strong>(x, y) - कछुए को (x, y) बिंदु की ओर घुमाकर वहाँ तक आगे बढ़ाता है।</div>.toString,
    "कूदो" -> <div> <strong>कूदो</strong>(कदम) - कछुए को <em>बिना रेखा बनाए</em> दिए गए कदमों के बराबर आगे बढ़ाता है, इसलिए कोई रेखा नहीं खिंचती। कूदने के बाद कलम नीचे कर दी जाती है। <br/> </div>.toString,
    "घर" -> <div><strong>घर</strong>() - कछुए को स्क्रीन के केंद्र में उसकी मूल जगह पर ले जाता है और उसका मुँह उत्तर की ओर कर देता है।</div>.toString,
    "ओर" -> <div><strong>ओर</strong>(x, y) - कछुए को बिंदु (x, y) की ओर घुमाता है।</div>.toString,
    "दिशा" -> <div><strong>दिशा</strong>(कोण) - कछुए की दिशा दिए गए कोण पर सेट करता है (0 स्क्रीन के दाईं ओर यानी <em>पूर्व</em> की ओर है, 90 ऊपर यानी <em>उत्तर</em> की ओर है)।</div>.toString,
    "वर्तमान_दिशा" -> <div><strong>वर्तमान_दिशा</strong> - कछुए की वर्तमान दिशा बताता है (0 स्क्रीन के दाईं ओर यानी <em>पूर्व</em> की ओर है, 90 ऊपर यानी <em>उत्तर</em> की ओर है)।</div>.toString,
    "पूर्व" -> <div><strong>पूर्व</strong>() - कछुए को पूर्व की ओर घुमाता है।</div>.toString,
    "पश्चिम" -> <div><strong>पश्चिम</strong>() - कछुए को पश्चिम की ओर घुमाता है।</div>.toString,
    "उत्तर" -> <div><strong>उत्तर</strong>() - कछुए को उत्तर की ओर घुमाता है।</div>.toString,
    "दक्षिण" -> <div><strong>दक्षिण</strong>() - कछुए को दक्षिण की ओर घुमाता है।</div>.toString,
    "एनिमेशन_देरी" -> <div> <strong>एनिमेशन_देरी</strong>(देरी) - कछुए की गति तय करता है। दी गई देरी वह समय (मिलीसेकंड में) है जो कछुए को सौ कदम चलने में लगता है।<br/> सामान्य देरी 1000 मिलीसेकंड (यानी 1 सेकंड) होती है।<br/> </div>.toString,
    "लिखो" -> <div><strong>लिखो</strong>(वस्तु) - कछुए से उसकी वर्तमान जगह पर दी गई वस्तु को अक्षरों की श्रृंखला के रूप में लिखवाता है।</div>.toString,
    "अक्षर_का_आकार" -> <div><strong>अक्षर_का_आकार</strong>(n) - उस कलम के अक्षरों का आकार तय करता है जिससे कछुआ लिखता है।</div>.toString,
    "चाप" -> <div> <strong>चाप</strong>(त्रिज्या, कोण) - कछुए से दी गई त्रिज्या और कोण का चाप बनवाता है।<br/> धनात्मक कोण से कछुआ बाएँ (वामावर्त) जाता है। ऋणात्मक कोण से कछुआ दाएँ (दक्षिणावर्त) जाता है।<br/> </div>.toString,
    "वृत्त" -> <div> <strong>वृत्त</strong>(त्रिज्या) - कछुए से दी गई त्रिज्या का वृत्त बनवाता है। <br/> वृत्त(50) और चाप(50, 360) एक ही काम करते हैं। <br/> </div>.toString,
    "दिखो" -> <div><strong>दिखो</strong>() - छिपो() कमांड से अदृश्य किए गए कछुए को फिर से दिखाता है।</div>.toString,
    "छिपो" -> <div><strong>छिपो</strong>() - कछुए को अदृश्य कर देता है। उसे दोबारा दिखाने के लिए दिखो() कमांड इस्तेमाल करें।</div>.toString,
    "कलम_नीचे" -> <div> <strong>कलम_नीचे</strong>() - कछुए की कलम नीचे करता है, ताकि कछुआ चलते समय रेखाएँ बनाए। <br/> कलम सामान्यतः नीचे ही रहती है। <br/> </div>.toString,
    "कलम_ऊपर" -> <div><strong>कलम_ऊपर</strong>() - कछुए की कलम ऊपर उठाता है, ताकि कछुआ चलते समय रेखाएँ न बनाए। <br/></div>.toString,
    "कलम_नीचे_है" -> <div><strong>कलम_नीचे_है</strong> - बताता है कि कछुए की कलम नीचे है या नहीं।</div>.toString,
    "कलम_का_रंग" -> <div><strong>कलम_का_रंग</strong>(रंग) - कछुआ जिस कलम से चित्र बनाता है, उसका रंग तय करता है। <br/></div>.toString,
    "भरने_का_रंग" -> <div><strong>भरने_का_रंग</strong>(रंग) - कछुए द्वारा बनाई गई आकृतियों को भरने का रंग तय करता है। <br/></div>.toString,
    "कलम_की_मोटाई" -> <div><strong>कलम_की_मोटाई</strong>(मोटाई) - कछुआ जिस कलम से चित्र बनाता है, उसकी मोटाई तय करता है। <br/></div>.toString,
    "शैली_सेव_करो" -> <div> <strong>शैली_सेव_करो</strong>() - कछुए की वर्तमान शैली सेव करता है, ताकि बाद में <tt>शैली_पुनः_प्रयोग_करो()</tt> से उसे आसानी से वापस लाया जा सके। <br/> <p> कछुए की शैली में ये शामिल हैं: <ul> <li>कलम का रंग</li> <li>कलम की मोटाई</li> <li>भरने का रंग</li> <li>कलम का फ़ॉन्ट</li> <li>कलम ऊपर/नीचे की स्थिति</li> </ul> </p> </div>.toString,
    "शैली_पुनः_प्रयोग_करो" -> <div> <strong>शैली_पुनः_प्रयोग_करो</strong>() - पहले की गई <tt>शैली_सेव_करो()</tt> के आधार पर कछुए की शैली वापस लाता है। <br/> <p> कछुए की शैली में ये शामिल हैं: <ul> <li>कलम का रंग</li> <li>कलम की मोटाई</li> <li>भरने का रंग</li> <li>कलम का फ़ॉन्ट</li> <li>कलम ऊपर/नीचे की स्थिति</li> </ul> </p> </div>.toString,
    "दिशा_सेव_करो" -> <div> <strong>दिशा_सेव_करो</strong>() - कछुए की वर्तमान जगह और दिशा सेव करता है, ताकि बाद में <tt>दिशा_पुनः_प्रयोग_करो()</tt> से उन्हें आसानी से वापस लाया जा सके। <br/> </div>.toString,
    "दिशा_पुनः_प्रयोग_करो" -> <div> <strong>दिशा_पुनः_प्रयोग_करो</strong>() - पहले की गई <tt>दिशा_सेव_करो()</tt> के आधार पर कछुए की जगह और दिशा वापस लाता है। <br/> </div>.toString,
    "प्रकाश_चालू_करो" -> <div><strong>प्रकाश_चालू_करो</strong>() - कछुए के केंद्र में आड़ी-तिरछी रेखाएँ दिखाता है, जिससे कछुए की दिशा समझने में मदद मिलती है।</div>.toString,
    "प्रकाश_बंद_करो" -> <div><strong>प्रकाश_बंद_करो</strong>() - <tt>प्रकाश_चालू_करो()</tt> से दिखाई गई रेखाओं को छिपा देता है।</div>.toString,
    "पोंछो" -> <div><strong>पोंछो</strong>() - कछुए का कैनवास साफ़ करता है और कछुए को कैनवास के केंद्र में ले आता है।</div>.toString,
    "आउटपुट_पोंछो" -> <div><strong>आउटपुट_पोंछो</strong>() - आउटपुट विंडो साफ़ करता है।</div>.toString,
    "पृष्ठभूमि" -> <div> <strong>पृष्ठभूमि</strong>(रंग) - कैनवास की पृष्ठभूमि को दिए गए रंग में बदलता है। आप पहले से तय रंग इस्तेमाल कर सकते हैं, या <tt>Color</tt>, <tt>ColorHSB</tt> और <tt>ColorG</tt> फ़ंक्शनों से अपने रंग बना सकते हैं। </div>.toString,
    "पृष्ठभूमिV" -> <div><strong>पृष्ठभूमिV</strong>(रंग1, रंग2) - कैनवास की पृष्ठभूमि को दो दिए गए रंगों से बने ऊर्ध्वाधर (ऊपर से नीचे) ग्रेडिएंट में बदलता है। </div>.toString,
    "दोहराओ" -> <div><strong>दोहराओ</strong>(n){{ }} - कोष्ठकों के अंदर के कमांड n बार दोहराता है।<br/></div>.toString,
    "दोहराओ_गिनती_सहित" -> <div><strong>दोहराओ_गिनती_सहित</strong>(n) {{i => }} - कोष्ठकों के अंदर के कमांड n बार दोहराता है। वर्तमान दोहराव की संख्या कोष्ठकों के अंदर <tt>i</tt> में मिलती है। </div>.toString,
    "दोहराओ_जब_तक" -> <div><strong>दोहराओ_जब_तक</strong>(स्थिति) {{ }} - जब तक दी गई स्थिति सही है, कोष्ठकों के अंदर के कमांड दोहराता रहता है।</div>.toString,
    "दोहराओ_प्रत्येक" -> <div><strong>दोहराओ_प्रत्येक</strong>(क्रम){{ }} - दिए गए क्रम के हर तत्व के लिए कोष्ठकों के अंदर के कमांड दोहराता है।<br/></div>.toString,
    "पंक्ति_छापो" -> <div><strong>पंक्ति_छापो</strong>(वस्तु) - दी गई वस्तु को अक्षरों की श्रृंखला के रूप में आउटपुट विंडो में दिखाता है, और अंत में नई पंक्ति जोड़ता है।</div>.toString,
    "वाक्य_पढ़ो" -> <div><strong>वाक्य_पढ़ो</strong>(संदेश) - आउटपुट विंडो में दिया गया संदेश दिखाता है और उपयोगकर्ता द्वारा लिखी गई पंक्ति पढ़ता है।</div>.toString,
    "लगभग" -> <div><strong>लगभग</strong>(संख्या, अंक) - दी गई संख्या को दशमलव के बाद बताए गए अंकों तक पूर्णांकित करता है।</div>.toString,
    "यादृच्छिक" -> <div><strong>यादृच्छिक</strong>(ऊपरी_सीमा) - 0 (शामिल) और ऊपरी सीमा (शामिल नहीं) के बीच एक यादृच्छिक पूर्णांक देता है।</div>.toString,
    "यादृच्छिक_दशमलव_संख्या" -> <div><strong>यादृच्छिक_दशमलव_संख्या</strong>(ऊपरी_सीमा) - 0 (शामिल) और ऊपरी सीमा (शामिल नहीं) के बीच एक यादृच्छिक दशमलव संख्या देता है।</div>.toString,
    "वेशभूषा_चुनो" -> <div><strong>वेशभूषा_चुनो</strong>(फाइल_का_नाम) - कछुए की वेशभूषा (यानी चित्र) को दी गई फ़ाइल के चित्र में बदलता है।</div>.toString,
    "वेशभूषाएँ_चुनो" -> <div><strong>वेशभूषाएँ_चुनो</strong>(फाइल1, फाइल2, ...) - कछुए के लिए कई वेशभूषाएँ तय करता है, और कछुए की वेशभूषा को क्रम की पहली वेशभूषा पर सेट करता है। आप <tt>अगली_वेशभूषा()</tt> बुलाकर वेशभूषाएँ बदल सकते हैं। </div>.toString,
    "अगली_वेशभूषा" -> <div><strong>अगली_वेशभूषा</strong>() - कछुए की वेशभूषा को <tt>वेशभूषाएँ_चुनो(...)</tt> में दिए गए क्रम की अगली वेशभूषा पर बदलता है।</div>.toString
  )
}