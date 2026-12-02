मान size = 100
परिभाषा S = Picture {
    दोहराओ (4) {
        आगे(size)
        दाएँ()
    }
}

परिभाषा stem = scale(0.13, 1) * penColor(noColor) * fillColor(black) -> S

पोंछो()
पृष्ठभूमि(Color(255, 170, 29))
छिपो()

परिभाषा चित्र(n: पूर्णांक): Picture = {
    यदि (n == 1)
        stem
    अन्यथा
        GPics(stem,
              trans(0, size-5) * brit(0.05) -> GPics(
                rot(25) * scale(0.72) -> चित्र(n-1),
                rot(-50) * scale(0.55) -> चित्र(n-1)
            )
        )
}

मान pic = trans(0, -100) -> चित्र(10)
draw(pic)