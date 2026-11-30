// योगदान: Anay Kamat

cleari()

परिभाषा singleBranch = penColor(black) -> Picture.fromVertexShape { s =>
    import s._
    beginShape()
    vertex(0, 0)
    vertex(0, 100)
    endShape()
}

परिभाषा branches(penThickness: Double, step: Int): Picture =
    यदि (step == 0) {
        penWidth(penThickness) -> singleBranch
    }
    अन्यथा {
        picStack(
            penWidth(penThickness) -> singleBranch,
            trans(0, 100) * scale(0.5) -> branches(penThickness * 2, step - 1),
            trans(0, 50) * rot(30) * scale(0.5) -> branches(penThickness * 2, step - 1),
            trans(0, 50) * rot(-30) * scale(0.5) -> branches(penThickness * 2, step - 1)
        )
    }

परिभाषा lightBlue = cm.rgb(172, 212, 250)

पृष्ठभूमि(cm.linearGradient(0, -100, brown, 0, 100, lightBlue))
drawCentered(branches(1, 8))
