परिभाषा plot(start: Double, end: Double,
         step: Double)(f: Double => Double) {
    setPosition(start, f(start))
    चर curr = start
    while (curr <= end) {
        lineTo(curr, f(curr))
        curr += step
    }
}
cleari()
setSpeed(superFast)
setBackgroundV(yellow, cm.rgb(255, 204, 0))
कलम_की_मोटाई(0.01)
भरने_का_रंग(cm.linearGradient(
    0, 0, cm.rgba(0, 0, 0, 230),
    1, 1, cm.rgb(0, 102, 255),
    true))
// tan(theta) का ग्राफ़
plot(-12, 12, 0.1) { x => math.tan(x) }
zoomXY(40, 10, 0, 0)
