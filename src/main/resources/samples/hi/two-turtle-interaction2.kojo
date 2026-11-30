// यह Interacting Turtles sample का दूसरा संस्करण है
// यह act की जगह turtle.react से कछुओं को एक साथ चलाता है
cleari()

मान t1 = newTurtle(-500, 0)
t1.setPenColor(Color(0, 0, 255, 120))
t1.setPenThickness(4)

मान t2 = newTurtle(500, 0)
t2.setPenColor(Color(0, 255, 0, 120))

// react को दिया गया कोड GUI thread में चलता है
// आपका कोड लगभग 30 बार प्रति सेकंड बुलाया जाता है
// अपने कोड में ज़्यादा समय न लगाएँ, वरना GUI धीमा हो जाएगा
// सबसे बुरी स्थिति में GUI अटक सकता है (तब Kojo को दोबारा चालू करना पड़ेगा)
t1.react { self =>
  self.towards(mousePosition)
  self.forward(2)
}

t2.react { self =>
  self.towards(t1)
  self.forward(1)
}
