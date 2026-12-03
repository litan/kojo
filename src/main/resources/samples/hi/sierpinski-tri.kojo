cleari()
मान offWhite = cm.hex(0xF2F5F1)
पृष्ठभूमि(offWhite)
गति(अति_तीव्र)
दाएँ(30)
कलम_का_रंग(cm.darkBlue.fadeOut(0.4))
भरने_का_रंग(cm.darkSeaGreen)

मान size = 400

परिभाषा त्रिकोण(n: दशमलव_संख्या) {
    दोहराओ(3) {
        आगे(n)
        दाएँ(120)
    }
}

परिभाषा sier(n: दशमलव_संख्या) {
    savePosHe()
    यदि (n < 10) {
        त्रिकोण(n)
    }
    अन्यथा {
        कलम_की_मोटाई(25 * n / size)
        त्रिकोण(n)
        sier(n / 2)
        कूदो(n / 2)
        sier(n / 2)
        बाएँ(60)
        कूदो(-n / 2)
        दाएँ(60)
        sier(n / 2)
    }
    restorePosHe()
}

setPosition(-200, -150)
sier(size)