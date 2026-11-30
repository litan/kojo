// यह sample दिखाता है कि costumes, backgrounds और sounds का उपयोग कैसे करें

// जब हम किसी कछुए को ऐसा costume देते हैं जो कछुए जैसा नहीं दिखता,
// तो उसे अनौपचारिक रूप से sprite कहते हैं

// बहुत सारे costumes, backgrounds और sounds के लिए
// नीचे दी गई media zipfile डाउनलोड (और unzip) करें:
// code.google.com/p/kojo/downloads/detail?name=scratch-media.zip
पोंछो()
पृष्ठभूमि(Color(200, 200, 200))
// अगर आप background image चाहते हैं, तो उसे मूल कछुए का costume बना दें
turtle0.setCostume(Background.trainTrack)

मान t1 = newTurtle(-50, -180, Costume.womanWaving)
t1.act { self =>
    दोहराओ_जब_तक(self.position.y < 40) {
        self.changePosition(0.6, 1)
        self.scaleCostume(0.995)
        pause(0.03)
    }
}

मान t2 = newTurtle(-250, 180)
t2.setCostumes(Costume.bat1, Costume.bat2)
t2.scaleCostume(0.5)
t2.act { self =>
    दोहराओ_जब_तक(self.position.x < 200) {
        self.changePosition(10, 0)
        self.nextCostume()
        pause(0.15)
    }
    stopAnimations() // चल रहे सभी animation या संगीत को रोकता है
}
// background संगीत को लगातार बजाएँ
playMp3Loop(Sound.medieval1)
