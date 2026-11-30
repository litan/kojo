परिभाषा spiral(size: Int, angle: Int) {
    यदि (size <= 300) {
        आगे(size)
        दाएँ(angle)
        spiral(size + 2, angle)
    }
}
मान spiralp = penColor(black) * fillColor(cm.rgb(255, 0, 204)) -> Picture {
    spiral(0, 91)
}
पोंछो()
मान cb = canvasBounds
परिभाषा bg = trans(cb.x, cb.y) * fillColor(cm.rgb(153, 0, 255)) -> Picture.rectangle(cb.width, cb.height)
मान pic = picStack(
    weave(30, 5, 30, 5) -> bg,
    noise(80, 1) -> spiralp
)
draw(pic)
