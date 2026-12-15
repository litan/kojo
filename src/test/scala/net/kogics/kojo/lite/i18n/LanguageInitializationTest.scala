package net.kogics.kojo.lite.i18n

import java.io.{File, InputStream}
import java.net.URLClassLoader
import java.util.Locale
import java.util.prefs.{AbstractPreferences, Preferences}
import javax.swing.{JMenu, SwingUtilities, UIManager}
import javax.swing.plaf.FontUIResource
import scala.language.existentials

import net.kogics.kojo.lite.ToolchainTestSupport.withProperty
import org.junit.runner.RunWith
import org.scalatest.{FunSuite, Matchers}
import org.scalatest.junit.JUnitRunner

@RunWith(classOf[JUnitRunner])
class LanguageInitializationTest extends FunSuite with Matchers {
  private def preferences(language: String): Preferences = new AbstractPreferences(null, "") {
    private val values = collection.mutable.Map("user.language" -> language)
    def putSpi(key: String, value: String): Unit = { values(key) = value }
    def getSpi(key: String): String = values.getOrElse(key, null)
    def removeSpi(key: String): Unit = { values.remove(key); () }
    def removeNodeSpi(): Unit = ()
    def keysSpi(): Array[String] = values.keys.toArray
    def childrenNamesSpi(): Array[String] = Array.empty[String]
    def childSpi(name: String): AbstractPreferences = throw new UnsupportedOperationException
    def syncSpi(): Unit = ()
    def flushSpi(): Unit = ()
  }

  for ((code, keyword, translated) <- List(
      ("en", "dez", "Int"), ("tr", "dez", "Sayı"), ("sv", "värde", "Int"),
      ("hi", "मान", "Int"), ("xx", "dez", "Int"))) {
    test(s"$code startup registers data and fixes selection before any consumer is constructed") {
      val urls = System.getProperty("java.class.path").split(File.pathSeparator).map(p => new File(p).toURI.toURL)
      val loader = new URLClassLoader(urls, null) {
        override def getResourceAsStream(name: String): InputStream = {
          if (name == "i18n/NotoSansDevanagariUI-Regular.ttf") {
            throw new AssertionError("Startup loaded the Hindi font before look-and-feel setup")
          }
          super.getResourceAsStream(name)
        }

        override def loadClass(name: String, resolve: Boolean): Class[_] = {
          if (name.startsWith("net.kogics.kojo.lite.i18n.TurkishAPI") ||
              name.startsWith("net.kogics.kojo.lite.i18n.SwedishAPI") ||
              name.startsWith("net.kogics.kojo.lite.i18n.HindiAPI") ||
              (code != "tr" && name.startsWith("net.kogics.kojo.lite.i18n.tr.")) ||
              (code != "hi" && name.startsWith("net.kogics.kojo.lite.i18n.hi.HindiLanguageBehavior"))) {
            throw new ClassNotFoundException("Startup unexpectedly loaded " + name)
          }
          super.loadClass(name, resolve)
        }
      }
      val oldLocale = Locale.getDefault
      try withProperty("user.language", "en") { withProperty("kojo.toolchain", "tr") {
        def module(name: String): (Class[_], AnyRef) = {
          val cls = loader.loadClass(name + "$")
          (cls, cls.getField("MODULE$").get(null))
        }
        val optionClass = loader.loadClass("scala.Option")
        val (_, optionModule) = module("scala.Option")
        val appLang = optionModule.getClass.getMethod("apply", classOf[Object]).invoke(optionModule, code)
        val (initClass, init) = module("net.kogics.kojo.lite.i18n.LangInit")
        val prefs = preferences("en")
        initClass.getMethod("init", optionClass, classOf[Preferences]).invoke(init, appLang, prefs) should be(code)
        val (registryClass, registry) = module("net.kogics.kojo.lite.i18n.LanguageEditorDataRegistry")
        def isKeyword = {
          val data = registryClass.getMethod("current").invoke(registry)
          val keywordSet = data.getClass.getMethod("keywordSet").invoke(data)
          keywordSet.getClass.getMethod("contains", classOf[Object]).invoke(keywordSet, keyword)
        }
        isKeyword should be(java.lang.Boolean.valueOf(Set("tr", "hi")(code)))
        val (behaviorsClass, behaviors) = module("net.kogics.kojo.lite.i18n.LanguageBehavior")
        val behavior = behaviorsClass.getMethod("current").invoke(behaviors)
        behavior.getClass.getMethod("splashMessageFontSizeDelta").invoke(behavior) should be(
          if (code == "hi") 3 else 0)
        if (code == "hi") behavior.getClass.getName should endWith("hi.HindiLanguageBehavior$")
        if (code != "hi") {
          behavior.getClass.getMethod("customUiFont").invoke(behavior).toString should be("None")
          SwingUtilities.invokeAndWait(new Runnable {
            def run(): Unit = {
              val defaults = UIManager.getLookAndFeelDefaults
              val original = defaults.get("defaultFont")
              val font = new FontUIResource("Serif", java.awt.Font.ITALIC, 19)
              val menu = new JMenu("menu")
              menu.setFont(font)
              try {
                defaults.put("defaultFont", font)
                initClass.getMethod("lookAndFeelReady").invoke(init)
                initClass.getMethod("menuReady", classOf[JMenu]).invoke(init, menu)
                defaults.get("defaultFont") should be theSameInstanceAs font
                menu.getFont should be theSameInstanceAs font
              }
              finally {
                if (original == null) defaults.remove("defaultFont")
                else defaults.put("defaultFont", original)
              }
            }
          })
        }
        def present = behavior.getClass.getMethod("updateTypes", classOf[String]).invoke(behavior, "Int")
        present should be(translated)
        // Simulate a menu preference update and an unrelated compiler override.
        prefs.put("user.language", "de")
        System.setProperty("user.language", "de")
        System.setProperty("kojo.toolchain", "en")
        isKeyword should be(java.lang.Boolean.valueOf(Set("tr", "hi")(code)))
        present should be(translated)
        initClass.getMethod("language").invoke(init) should be(code)
      }}
      finally {
        Locale.setDefault(oldLocale)
        loader.close()
      }
    }
  }

  test("LangInit falls back to legacy preferences when kojo.properties has no user.language") {
    val urls = System.getProperty("java.class.path").split(File.pathSeparator).map(p => new File(p).toURI.toURL)
    val loader = new URLClassLoader(urls, null)
    val oldLocale = Locale.getDefault
    try withProperty("user.language", "en") {
      val optionClass = loader.loadClass("scala.Option")
      val none = loader.loadClass("scala.None$").getField("MODULE$").get(null)
      val initClass = loader.loadClass("net.kogics.kojo.lite.i18n.LangInit$")
      val init = initClass.getField("MODULE$").get(null)
      val prefs = preferences("hi")
      initClass.getMethod("init", optionClass, classOf[Preferences]).invoke(init, none, prefs) should be("hi")
      initClass.getMethod("language").invoke(init) should be("hi")
    }
    finally {
      Locale.setDefault(oldLocale)
      loader.close()
    }
  }

  test("Hindi fallback font before look-and-feel setup does not freeze the UI font size") {
    val urls = System.getProperty("java.class.path").split(File.pathSeparator).map(p => new File(p).toURI.toURL)
    val loader = new URLClassLoader(urls, null)
    try {
      SwingUtilities.invokeAndWait(new Runnable {
        def run(): Unit = {
          val defaults = UIManager.getLookAndFeelDefaults
          val original = defaults.get("defaultFont")
          try {
            defaults.put("defaultFont", new FontUIResource(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 10))
            val hiClass = loader.loadClass("net.kogics.kojo.lite.i18n.hi.HindiLanguageBehavior$")
            val hi = hiClass.getField("MODULE$").get(null)
            val incomplete = new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD | java.awt.Font.ITALIC, 17) {
              override def canDisplayUpTo(text: String): Int = 0
            }
            val fallback = hiClass.getMethod("fontWithFallback", classOf[java.awt.Font])
              .invoke(hi, incomplete).asInstanceOf[java.awt.Font]
            fallback.getFamily should be("Noto Sans Devanagari UI")
            fallback.getSize should be(17)
            // Simulate look-and-feel setup installing a different defaultFont size afterwards.
            defaults.put("defaultFont", new FontUIResource(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 18))
            val uiFont = hiClass.getMethod("font").invoke(hi).asInstanceOf[java.awt.Font]
            uiFont.getFamily should be("Noto Sans Devanagari UI")
            uiFont.getSize should be(20)
          }
          finally {
            if (original == null) defaults.remove("defaultFont")
            else defaults.put("defaultFont", original)
          }
        }
      })
    }
    finally loader.close()
  }
}
