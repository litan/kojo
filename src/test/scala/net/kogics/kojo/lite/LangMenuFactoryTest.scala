package net.kogics.kojo.lite

import org.scalatest.{Matchers, FunSuite}
import org.junit.runner.RunWith
import org.scalatest.junit.JUnitRunner
import java.awt.{Component, Container}
import javax.swing.{JCheckBoxMenuItem, JLabel, JMenuItem, JOptionPane, SwingUtilities}
import net.kogics.kojo.lite.i18n.{LangInit, LanguageBehavior}

/**
 * Tests for LangMenuFactory.
 *
 * @author Eric Zoerner <a href="mailto:eric.zoerner@gmail.com">eric.zoerner@gmail.com</a>
 */
@RunWith(classOf[JUnitRunner])
class LangMenuFactoryTest extends FunSuite with Matchers {

  test("language entries use their own behavior font while the current UI is English") {
    SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = {
        implicit val kojoCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx
        kojoCtx.userLanguage should be("en")
        val defaultFont = new JCheckBoxMenuItem("English").getFont
        val menu = LangMenuFactory.createLangMenu()
        menu.getMenuComponents.foreach { component =>
          val item = component.asInstanceOf[JMenuItem]
          val expected = LanguageBehavior.forLanguage(item.getActionCommand).customUiFont.getOrElse(defaultFont)
          item.getFont should be(expected)
        }
        val hindi = menu.getMenuComponents.map(_.asInstanceOf[JMenuItem]).find(_.getActionCommand == "hi").get
        hindi.getFont should be(LangInit.fontForHindi)
      }
    })
  }

  test("only target-language message labels receive a font override in language-change dialogs") {
    def labels(component: Component): List[JLabel] = component match {
      case label: JLabel => List(label)
      case container: Container => container.getComponents.toList.flatMap(labels)
      case _ => Nil
    }
    SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = {
        val message = "हिंदी (Hindi)\nRestart Kojo to change language"
        def messageLabels(pane: JOptionPane) = labels(pane).filter(label =>
          Option(label.getText).exists(text => text.contains("हिंदी") || text.contains("Restart Kojo")))
        val original = messageLabels(new JOptionPane(message, JOptionPane.INFORMATION_MESSAGE, JOptionPane.DEFAULT_OPTION))
        original.size should be(2)
        for (code <- List("en", "tr", "xx")) {
          messageLabels(LangMenuFactory.languageChangePane(message, code)).map(_.getFont) should be(original.map(_.getFont))
        }
        val hindi = messageLabels(LangMenuFactory.languageChangePane(message, "hi"))
        hindi.size should be(2)
        hindi.foreach(_.getFont should be(LangInit.fontForHindi))
      }
    })
  }

  test("supported languages should contain known supported languages") {
    LangMenuFactory.supportedLanguages.toSet.intersect(Set("en", "sv", "fr", "pl", "eo", "tr")).size should be(6)
  }

  test("langMenu has icon for supported languages") {
    LangMenuFactory.supportedLanguages.foreach {lang =>
      implicit val kojoCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx {
        override def userLanguage: String = lang
      }
      val menu = LangMenuFactory.createLangMenu()
      val icon = menu.getIcon
      icon should not be null
    }
  }

  test("each menu item in langMenu has no icon (for now)") {
    implicit val kojoCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx
    val menu = LangMenuFactory.createLangMenu()
    menu.getMenuComponents.foreach {menu =>
      menu.asInstanceOf[JMenuItem].getIcon should be (null)
    }
  }

  test("language change prompts Yes/No and restarts when restartSupported and user selects Yes") {
    SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = {
        var lang = "en"
        var restartCalls = 0
        implicit val kojoCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx {
          override def userLanguage: String = lang
          override def userLanguage_=(l: String): Unit = { lang = l }
          override def restartSupported: Boolean = true
          override def restartApp(): Unit = { restartCalls += 1 }
        }
        var shownPane: Option[JOptionPane] = None
        val menu = LangMenuFactory.createLangMenu(
          runningLanguage = () => "en",
          showDialog = (pane, _) => {
            shownPane = Some(pane)
            Integer.valueOf(JOptionPane.YES_OPTION)
          }
        )
        val hindi = menu.getMenuComponents.map(_.asInstanceOf[JCheckBoxMenuItem]).find(_.getActionCommand == "hi").get
        hindi.doClick()

        lang should be("hi")
        hindi.isSelected should be(true)
        shownPane.map(_.getMessageType) should be(Some(JOptionPane.QUESTION_MESSAGE))
        shownPane.map(_.getOptionType) should be(Some(JOptionPane.YES_NO_OPTION))
        restartCalls should be(1)
      }
    })
  }

  test("language change keeps new language without restarting when user selects No or closes dialog") {
    SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = {
        for (dialogResult <- List[AnyRef](Integer.valueOf(JOptionPane.NO_OPTION), null)) {
          var lang = "en"
          var restartCalls = 0
          implicit val kojoCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx {
            override def userLanguage: String = lang
            override def userLanguage_=(l: String): Unit = { lang = l }
            override def restartSupported: Boolean = true
            override def restartApp(): Unit = { restartCalls += 1 }
          }
          val menu = LangMenuFactory.createLangMenu(
            runningLanguage = () => "en",
            showDialog = (_, _) => dialogResult
          )
          val turkish = menu.getMenuComponents.map(_.asInstanceOf[JCheckBoxMenuItem]).find(_.getActionCommand == "tr").get
          turkish.doClick()

          lang should be("tr")
          turkish.isSelected should be(true)
          restartCalls should be(0)
        }
      }
    })
  }

  test("language change shows info-only dialog and does not restart when restartSupported is false") {
    SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = {
        var lang = "en"
        var restartCalls = 0
        implicit val kojoCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx {
          override def userLanguage: String = lang
          override def userLanguage_=(l: String): Unit = { lang = l }
          override def restartSupported: Boolean = false
          override def restartApp(): Unit = { restartCalls += 1 }
        }
        var shownPane: Option[JOptionPane] = None
        val menu = LangMenuFactory.createLangMenu(
          runningLanguage = () => "en",
          showDialog = (pane, _) => {
            shownPane = Some(pane)
            Integer.valueOf(JOptionPane.OK_OPTION)
          }
        )
        val turkish = menu.getMenuComponents.map(_.asInstanceOf[JCheckBoxMenuItem]).find(_.getActionCommand == "tr").get
        turkish.doClick()

        lang should be("tr")
        shownPane.map(_.getMessageType) should be(Some(JOptionPane.INFORMATION_MESSAGE))
        shownPane.map(_.getOptionType) should be(Some(JOptionPane.DEFAULT_OPTION))
        restartCalls should be(0)
      }
    })
  }

  test("re-clicking current language or switching back to running language skips restart dialog") {
    SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = {
        var lang = "en"
        var dialogCalls = 0
        var restartCalls = 0
        implicit val kojoCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx {
          override def userLanguage: String = lang
          override def userLanguage_=(l: String): Unit = { lang = l }
          override def restartSupported: Boolean = true
          override def restartApp(): Unit = { restartCalls += 1 }
        }
        val menu = LangMenuFactory.createLangMenu(
          runningLanguage = () => "en",
          showDialog = (_, _) => {
            dialogCalls += 1
            Integer.valueOf(JOptionPane.NO_OPTION)
          }
        )
        val items = menu.getMenuComponents.map(_.asInstanceOf[JCheckBoxMenuItem])
        val english = items.find(_.getActionCommand == "en").get
        val hindi = items.find(_.getActionCommand == "hi").get

        // Re-clicking already selected English is a no-op and keeps checkbox selected
        english.doClick()
        english.isSelected should be(true)
        dialogCalls should be(0)

        // Switching to Hindi shows dialog once; user declines restart
        hindi.doClick()
        lang should be("hi")
        hindi.isSelected should be(true)
        english.isSelected should be(false)
        dialogCalls should be(1)

        // Switching back to the already-running English persists it with no dialog
        english.doClick()
        lang should be("en")
        english.isSelected should be(true)
        hindi.isSelected should be(false)
        dialogCalls should be(1)
        restartCalls should be(0)
      }
    })
  }
}
