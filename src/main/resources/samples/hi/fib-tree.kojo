मान size = 100
परिभाषा S = Picture {
    दोहराओ (4) {
        आगे(size)
        दाएँ()
    }
}

परिभाषा शाखा = scale(0.13, 1) * penColor(कोई_रंग_नहीं) * fillColor(काला) -> S

पोंछो()
पृष्ठभूमि(Color(255, 170, 29))
छिपो()

परिभाषा चित्र(n: पूर्णांक): Picture = {
    यदि (n == 1)
        शाखा
    अन्यथा
        GPics(शाखा,
              trans(2, size-5) * brit(0.05) -> GPics(
                rot(25) * scale(0.72) -> चित्र(n-1),
                rot(25) * trans(0, size * 0.72) * rot(-75) * scale(0.55) -> चित्र(n-1)
            )
        )
}

मान pic = trans(0, -100) -> चित्र(10)
draw(pic)