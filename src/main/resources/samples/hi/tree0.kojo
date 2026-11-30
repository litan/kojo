cleari()
setSpeed(fast)
पृष्ठभूमि(white)

परिभाषा branch(n: Double) {
    आगे(n)
}

परिभाषा tree(n: Double) {
    savePosHe()
    कलम_का_रंग(cm.rgb(n.toInt, math.abs(255 - n * 3).toInt, 125))
    यदि (n <= 4) {
        कलम_की_मोटाई(0.5)
        branch(n / 2)
    }
    अन्यथा {
        कलम_की_मोटाई(n / 7)
        branch(n)
        दाएँ(25)
        tree(0.8 * n - 2)
        बाएँ(25)
        बाएँ(20)
        tree(n - 10)
    }
    restorePosHe()
}
