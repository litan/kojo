cleari()

परिभाषा एक_शाखा = penColor(black) -> Picture.fromVertexShape { s =>
    import s._
    beginShape()
    vertex(0, 0)
    vertex(0, 100)
    endShape()
}

परिभाषा शाखा (penThickness: दशमलव_संख्या, step: पूर्णांक): Picture =
    यदि (step == 0) {
        penWidth(penThickness) -> एक_शाखा
    }
    अन्यथा {
        picStack(
            penWidth(penThickness) -> एक_शाखा,
            trans(0, 100) * scale(0.5) -> शाखा(penThickness * 2, step - 1),
            trans(0, 50) * rot(30) * scale(0.5) -> शाखा(penThickness * 2, step - 1),
            trans(0, 50) * rot(-30) * scale(0.5) -> शाखा(penThickness * 2, step - 1)
        )
    }

परिभाषा lightBlue = cm.rgb(172, 212, 250)

setBackground(cm.linearGradient(0, -100, brown, 0, 100, lightBlue))
drawCentered(शाखा (1, 8))
