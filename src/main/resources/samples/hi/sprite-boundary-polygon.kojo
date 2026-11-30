cleari()
clearOutput()

मान sprite = Picture.image(Costume.womanWaving)
// अपनी image के लिए इसे इस तरह बदलें:
// val assetsDir = "/your/asset/folder"
// val sprite = Picture.image(s"$assetsDir/your-sprite.png")

draw(sprite)

// छापने के लिए double या float array
मान doubleArray = true

println("ऊपर दिए कोड को बदलकर अपनी sprite image लोड करें, जैसा स्क्रिप्ट की शुरुआत में बताया गया है।\n")
println("फिर sprite image के चारों ओर क्लिक करके उसकी बहुभुज सीमा बनाएँ (ऐसा करते समय ज़रूरत हो तो zoom भी कर सकते हैं)।\n")
println("सीमा पूरी करने के लिए एक ही बिंदु पर दो बार (धीरे-धीरे) क्लिक करें।\n")
println("आख़िरी बिंदु (जिस पर आपने दो बार क्लिक किया) पहले बिंदु से जुड़ जाता है, और सीमा बन जाती है।\n")

चर points = ArrayBuffer.empty[Point]
चर pointsPic: Picture = Picture.rectangle(0, 0)
pointsPic.draw()

परिभाषा updateBoundary() {
    मान pt = points.head
    मान pointsPic2 = picStack(
        Picture.circle(5)
            .withPenColor(blue).withFillColor(blue).withPosition(pt.x, pt.y),
        Picture.fromVertexShape { s =>
            s.beginShape()
            points.foreach { pt =>
                s.vertex(pt.x, pt.y)
            }
            s.endShape()
        }.withPenColor(blue).withPenThickness(5)
    )
    pointsPic2.draw()
    pointsPic.erase()
    pointsPic = pointsPic2
    pointsPic.tnode.repaint()
}

onMouseClick { (x, y) =>
    points.append(Point(x, y))
    updateBoundary()

    मान len = points.length
    यदि (points(len - 2) == points(len - 1)) {
        points.remove(len - 1)
        points.append(points.head)
        मान pts = points
            .flatMap(pt => Array(pt.x, pt.y))
            .map(n => यदि (doubleArray) f"${n}%.1f" अन्यथा f"${n}%.1ff")
        println("सीमा का Array:\n")
        println(pts.mkString("Array(", ", ", ")"))
        println("\nऊपर का array अपने कोड में ज़रूरत के अनुसार कॉपी करें।")
        updateBoundary()
        points = ArrayBuffer.empty[Point]
    }
}

activateCanvas()
