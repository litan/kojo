// उदाहरण: http://lalitpant.blogspot.in/2012/05/recursive-drawing-with-kojo.html
// यह उदाहरण Kojo Pictures पर आधारित है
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

परिभाषा drawing(n: Int): Picture = {
    यदि (n == 1)
        stem
    अन्यथा
        GPics(stem,
              trans(0, size-5) * brit(0.05) -> GPics(
                rot(25) * scale(0.72) -> drawing(n-1),
                rot(-50) * scale(0.55) -> drawing(n-1)
            )
        )
}

मान pic = trans(0, -100) -> drawing(10)
draw(pic)
