परिभाषा spiral(size: Int, angle: Int) {
    यदि (size <= 300) {
        आगे(size)
        दाएँ(angle)
        spiral(size + 2, angle)
    }
}
पोंछो()
कलम_का_रंग(darkGray)
भरने_का_रंग(green)
setBackgroundH(red, yellow)
कलम_की_मोटाई(1)
setSpeed(superFast)
spiral(0, 91)
