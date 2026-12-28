package net.kogics.kojo.lite.i18n

/** Hindi editor data registered by HindiInit.preInit for highlighting, completion and snippets. */
package object hi {
  // Keep in sync with the Hindi Scala and Scalariform toolchains.
  val keywordList: List[String] = List("मान", "चर", "परिभाषा", "यदि", "अन्यथा")

  val keywordTemplateMap: Map[String, String] = Map(
    "यदि" -> "यदि(${स्थिति}) {\n    ${cursor}\n}\nअन्यथा {\n    \n}",
  )

  val codeTemplateMap: Map[String, String] = Map(
    "maan" -> "मान ${cursor} = ",
    "char" -> "चर ${cursor} = ",
    "paribhasha" -> "परिभाषा ${cursor}() = {\n    \n}",
    "yadi" -> "यदि (${cursor}) {\n    \n}",
    "anyatha" -> "अन्यथा {\n    ${cursor}\n}",
    "aage" -> "आगे(${cursor})",
    "poncho" -> "पोंछो()${cursor}",
    "dayen" -> "दाएँ(${cursor})",
    "bayen" -> "बाएँ(${cursor})",
    "dohrao" -> "दोहराओ(${cursor}) {\n    \n}",
    "kudo" -> "कूदो(${cursor})",
    "kalam_niche" -> "कलम_नीचे()${cursor}",
    "kalam_upar" -> "कलम_ऊपर()${cursor}",
    "kalam_niche_hai" -> "कलम_नीचे_है${cursor}",
    "kalam_ka_rang" -> "कलम_का_रंग(${cursor})",
    "kalam_ki_motai" -> "कलम_की_मोटाई(${cursor})",
    "bharne_ka_rang" -> "भरने_का_रंग(${cursor})",
    "gati" -> "गति(${cursor})",
    "rangak" -> "रंगक.${cursor}",

    // गति और चाल
    "chhalang_lagao" -> "छलाँग_लगाओ(${cursor})",
    "yahan_jao" -> "यहाँ_जाओ(${cursor})",
    "ghar" -> "घर()${cursor}",
    "or" -> "ओर(${cursor})",
    "sthaan" -> "स्थान${cursor}",

    // दिशा
    "disha" -> "दिशा(${cursor})",
    "vartaman_disha" -> "वर्तमान_दिशा${cursor}",
    "purv" -> "पूर्व()${cursor}",
    "paschim" -> "पश्चिम()${cursor}",
    "uttar" -> "उत्तर()${cursor}",
    "dakshin" -> "दक्षिण()${cursor}",

    // एनिमेशन और लिखावट
    "animation_deri" -> "एनिमेशन_देरी(${cursor})",
    "likho" -> "लिखो(${cursor})",
    "akshar_ka_aakar" -> "अक्षर_का_आकार(${cursor})",

    // आकृतियाँ
    "chaap" -> "चाप(${cursor})",
    "vritt" -> "वृत्त(${cursor})",

    // कछुए का दिखना
    "dikho" -> "दिखो()${cursor}",
    "chhipo" -> "छिपो()${cursor}",

    // शैली, दिशा और प्रकाश
    "shaili_save_karo" -> "शैली_सेव_करो()${cursor}",
    "shaili_punah_prayog_karo" -> "शैली_पुनः_प्रयोग_करो()${cursor}",
    "disha_save_karo" -> "दिशा_सेव_करो()${cursor}",
    "disha_punah_prayog_karo" -> "दिशा_पुनः_प्रयोग_करो()${cursor}",
    "prakash_chalu_karo" -> "प्रकाश_चालू_करो()${cursor}",
    "prakash_band_karo" -> "प्रकाश_बंद_करो()${cursor}",

    // वेशभूषा
    "veshbhusha_chuno" -> "वेशभूषा_चुनो(${cursor})",
    "veshbhushayen_chuno" -> "वेशभूषाएँ_चुनो(${cursor})",
    "agli_veshbhusha" -> "अगली_वेशभूषा()${cursor}",

    // पृष्ठभूमि और आउटपुट
    "prishthbhumi" -> "पृष्ठभूमि(${cursor})",
    "prishthbhumiV" -> "पृष्ठभूमिV(${cursor})",
    "output_poncho" -> "आउटपुट_पोंछो()${cursor}",

    // दोहराव
    "dohrao_ginti_sahit" -> "दोहराओ_गिनती_सहित(${cursor}) { i =>\n    \n}",
    "dohrao_jab_tak" -> "दोहराओ_जब_तक(${cursor}) {\n    \n}",
    "dohrao_pratyek" -> "दोहराओ_प्रत्येक(${cursor}) { e =>\n    \n}",

    // इनपुट-आउटपुट और गणित
    "pankti_chhapo" -> "पंक्ति_छापो(${cursor})",
    "vakya_padho" -> "वाक्य_पढ़ो(${cursor})",
    "lagbhag" -> "लगभग(${cursor})",
    "yadrichhik" -> "यादृच्छिक(${cursor})",
    "yadrichhik_dashmlav_sankhya" -> "यादृच्छिक_दशमलव_संख्या(${cursor})",

    // रंग
    "neela" -> "नीला${cursor}",
    "laal" -> "लाल${cursor}",
    "peela" -> "पीला${cursor}",
    "slaiti" -> "स्लेटी${cursor}",
    "hara" -> "हरा${cursor}",
    "baingani" -> "बैंगनी${cursor}",
    "gulabi" -> "गुलाबी${cursor}",
    "bhura" -> "भूरा${cursor}",
    "kala" -> "काला${cursor}",
    "safed" -> "सफ़ेद${cursor}",
    "koi_rang_nahi" -> "कोई_रंग_नहीं${cursor}",

    // गति के विकल्प
    "dheemi" -> "धीमी${cursor}",
    "madhyam" -> "मध्यम${cursor}",
    "teevra" -> "तीव्र${cursor}",
    "ati_teevra" -> "अति_तीव्र${cursor}",

    // डेटा प्रकार
    "purnank" -> "पूर्णांक${cursor}",
    "dashmlav_sankhya" -> "दशमलव_संख्या${cursor}",
    "akshar_shrinkhla" -> "अक्षरों_की_श्रृंखला${cursor}"
  )
}