परिभाषा triLine(n: दशमलव_संख्या, iter: पूर्णांक) {
    यदि (iter == 1) {
        आगे(n)
    }
    अन्यथा {
        triLine(n / 3, iter-1)
        बाएँ(60)
        triLine(n / 3, iter-1)
        दाएँ(120)
        triLine(n / 3, iter-1)
        बाएँ(60)
        triLine(n / 3, iter-1)
    }
}

परिभाषा kochFlake(n: पूर्णांक, iter: पूर्णांक) {
    दाएँ(30)
    दोहराओ(3) {
        triLine(n, iter)
        दाएँ(120)
    }
}

cleari()
कलम_की_मोटाई(1)
कलम_का_रंग(gray)
भरने_का_रंग(lightGray)
एनिमेशन_देरी(50)
setPosition(-150, -50)
kochFlake(300, 5)