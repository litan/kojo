case class LSystem(axiom: अक्षरों_की_श्रृंखला, कोण: दशमलव_संख्या, len: पूर्णांक = 100, sf: दशमलव_संख्या = 0.6)(rules: PartialFunction[Char, अक्षरों_की_श्रृंखला]) {
    चर currVal = axiom
    चर currGen = 0
    परिभाषा evolve() {
        currGen += 1
        currVal = currVal.map { c =>
            यदि (rules.isDefinedAt(c)) rules(c) अन्यथा c
        }.mkString.replaceAll("""\|""" , currGen.toString)
    }

    परिभाषा draw() {
        परिभाषा isDigit(c: Char) = Character.isDigit(c)
        मान genNum = new StringBuilder
        परिभाषा maybeDrawBar() {
            यदि (genNum.size != 0) {
                मान n = genNum.toString.toInt
                genNum.clear()
                आगे(len * math.pow(sf, n))
            }
        }
        currVal.foreach { c =>
            यदि (!isDigit(c)) {
                maybeDrawBar()
            }

            c match {
                case 'F' => आगे(len)
                case 'f' => आगे(len)
                case 'G' => कलम_ऊपर(); आगे(len); कलम_नीचे()
                case '[' => स्थान_दिशा_याद_रखो()
                case ']' => स्थान_दिशा_वापस_लाओ()
                case '+' => दाएँ(कोण)
                case '-' => बाएँ(कोण)
                case n if isDigit(n) => genNum.append(n)
                case _ =>
            }
        }
        maybeDrawBar()
    }
}

मान bigh = LSystem("[G]--G", 90, 100, 0.65) {
    case 'G' => "|[+G][-G]"
}

मान bentBigh = LSystem("[G]--G", 80, 100, 0.65) {
    case 'G' => "|[+G][-G]"
}

मान bush2 = LSystem("G", 20) {
    case 'G' => "|[+G]|[-G]+G"
}

मान tree2 = LSystem("G", 8, 100, 0.35) {
    case 'G' => "|[+++++G][-------G]-|[++++G][------G]-|[+++G][-----G]-|G"
}

मान carpet = LSystem("F-F-F-F", 90, 1) {
    case 'F'=> "F[F]-F+F[--F]+F-F"
}

मान koch_wp4 = LSystem("F", 90, 10) {
    case 'F'=> "F-F+F+F-F"
}

मान sierp_wp6 = LSystem("F", 60, 2) {
    case 'F' => "f+F+f"
    case 'f' => "F-f-F"
}

मान dragon_wp7 = LSystem("FX", 90, 20) {
    case 'X' => "X+YF"
    case 'Y' => "FX-Y"
}

मान fplant_wp8 = LSystem("X", 25, 4) {
    case 'X'=> "F-[[X]+X]+F[+FX]-X"
    case 'F' => "FF"
}

मान drawing = fplant_wp8

पोंछो()
छिपो()
एनिमेशन_देरी(0)
कलम_की_मोटाई(1)
कलम_का_रंग(Color(20,20,20))
मान gens = 6
दोहराओ (gens) {
    drawing.evolve()
}
zoom(0.5, 0, 250)
पृष्ठभूमि(Color(255, 170, 29))

drawing.draw()