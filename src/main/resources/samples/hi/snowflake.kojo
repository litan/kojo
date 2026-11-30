परिभाषा triLine(n: Double, iter: Int) {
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

परिभाषा kochFlake(n: Int, iter: Int) {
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
setAnimationDelay(50)
setPosition(-150, -50)
kochFlake(300, 5)
