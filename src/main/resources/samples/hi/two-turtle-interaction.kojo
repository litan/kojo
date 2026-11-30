cleari()
मान t1 = newTurtle(-500, 0)
मान t2 = newTurtle(500, 0)

// act को दिया गया कोड अलग thread में चलता है
// इससे यह कछुआ बाकी कछुओं के साथ एक साथ चल पाता है
t1.act { self => // act के अंदर हम इस कछुए को 'self' नाम देते हैं
    self.setPenColor(Color(0, 0, 255, 120))
    self.setPenThickness(4)
    दोहराओ_जब_तक(true) {
      self.towards(mousePosition)
      self.forward(2)
    }
}

t2.act { self =>
    self.setPenColor(Color(0, 255, 0, 120))
    दोहराओ_जब_तक(true) {
      self.towards(t1)
      self.forward(1)
    }
}
