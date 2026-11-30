// synchronized squares का दूसरा संस्करण
// यह runInBackground की जगह turtle.act से कछुओं को एक साथ चलाता है
cleari()

// वर्ग बनाने के लिए एक नया कमांड
// t - वर्ग बनाने वाला कछुआ
// n - वर्ग का आकार
// delay - कछुए की एनिमेशन देरी; यह तालमेल का प्रभाव तय करती है
परिभाषा square(t: Turtle, n: Int, delay: Int) {
    t.setAnimationDelay(delay)
    दोहराओ(4) {
        t.forward(n)
        t.right()
    }
}
मान t1 = newTurtle(0, 0)
मान t2 = newTurtle(-200, 100)
मान t3 = newTurtle(250, 100)
मान t4 = newTurtle(250, -50)
मान t5 = newTurtle(-200, -50)

// act को दिया गया कोड अलग thread में चलता है
// इससे यह कछुआ बाकी कछुओं के साथ एक साथ चल पाता है
t1.act { self => // act के अंदर हम इस कछुए को 'self' नाम देते हैं
    square(self, 100, 100)
}

t2.act { self =>
    square(self, 50, 200)
}

t3.act { self =>
    square(self, 50, 200)
}

t4.act { self =>
    square(self, 50, 200)
}

t5.act { self =>
    square(self, 50, 200)
}
