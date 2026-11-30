// वर्ग बनाने के लिए एक नया कमांड
// t - वर्ग बनाने वाला कछुआ
// n - वर्ग का आकार
// delay - कछुए की एनिमेशन देरी; यह तालमेल (synchronization) का प्रभाव तय करती है
// नीचे runInBackground से सभी कछुए एक साथ चलते हैं
परिभाषा square(t: Turtle, n: Int, delay: Int) = runInBackground {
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

square(t1, 100, 100)
square(t2, 50, 200)
square(t3, 50, 200)
square(t4, 50, 200)
square(t5, 50, 200)
