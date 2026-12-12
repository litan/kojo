package net.kogics.kojo.lite

import javax.swing.JOptionPane
import javax.swing.SwingUtilities

import org.junit.runner.RunWith
import org.scalatest.FunSuite
import org.scalatest.Matchers
import org.scalatest.junit.JUnitRunner

@RunWith(classOf[JUnitRunner])
class SettingsWindowRestartTest extends FunSuite with Matchers {

  test("shouldPromptRestart triggers only when a system setting changed and differs from running values") {
    // No system change (e.g. unchanged OK or export-only edit)
    SettingsWindow.shouldPromptRestart("light", "0", "light", "0", "light", "0") should be(false)
    // Changed theme or font.increase from running values
    SettingsWindow.shouldPromptRestart("light", "0", "dark", "0", "light", "0") should be(true)
    SettingsWindow.shouldPromptRestart("light", "0", "light", "2", "light", "0") should be(true)
    // Pending theme change untouched while editing export settings later -> no repeat prompt
    SettingsWindow.shouldPromptRestart("dark", "0", "dark", "0", "light", "0") should be(false)
    // Reverting pending theme change back to running value -> no prompt
    SettingsWindow.shouldPromptRestart("dark", "0", "light", "0", "light", "0") should be(false)
    // Reverting theme back to running while font.increase still differs from running -> still no prompt if font unchanged? No, theme changed and overall state differs from running
    SettingsWindow.shouldPromptRestart("dark", "2", "light", "2", "light", "0") should be(true)
  }

  test("maybePromptRestart shows Yes/No prompt and restarts when user confirms") {
    SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = {
        var restartCalls = 0
        implicit val kojoCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx {
          override def restartSupported: Boolean = true
          override def restartApp(): Unit = { restartCalls += 1 }
        }
        var shownPane: Option[JOptionPane] = None
        SettingsWindow.maybePromptRestart(
          initialTheme = "light",
          initialFontIncrease = "0",
          newTheme = "dark",
          newFontIncrease = "0",
          runningTheme = "light",
          runningFontIncrease = "0",
          showDialog = (pane, _) => {
            shownPane = Some(pane)
            Integer.valueOf(JOptionPane.YES_OPTION)
          }
        )
        shownPane.map(_.getMessageType) should be(Some(JOptionPane.QUESTION_MESSAGE))
        shownPane.map(_.getOptionType) should be(Some(JOptionPane.YES_NO_OPTION))
        restartCalls should be(1)
      }
    })
  }

  test("maybePromptRestart does not restart when user selects No or closes dialog") {
    SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = {
        for (choice <- List[AnyRef](Integer.valueOf(JOptionPane.NO_OPTION), null)) {
          var restartCalls = 0
          implicit val kojoCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx {
            override def restartSupported: Boolean = true
            override def restartApp(): Unit = { restartCalls += 1 }
          }
          SettingsWindow.maybePromptRestart(
            initialTheme = "light",
            initialFontIncrease = "0",
            newTheme = "light",
            newFontIncrease = "2",
            runningTheme = "light",
            runningFontIncrease = "0",
            showDialog = (_, _) => choice
          )
          restartCalls should be(0)
        }
      }
    })
  }

  test("maybePromptRestart shows no dialog when restartSupported is false or no restart-requiring change occurred") {
    SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = {
        var dialogCalls = 0
        var restartCalls = 0
        val unsupportedCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx {
          override def restartSupported: Boolean = false
          override def restartApp(): Unit = { restartCalls += 1 }
        }
        SettingsWindow.maybePromptRestart(
          initialTheme = "light",
          initialFontIncrease = "0",
          newTheme = "dark",
          newFontIncrease = "0",
          runningTheme = "light",
          runningFontIncrease = "0",
          showDialog = (_, _) => {
            dialogCalls += 1
            Integer.valueOf(JOptionPane.YES_OPTION)
          }
        )(unsupportedCtx)
        dialogCalls should be(0)
        restartCalls should be(0)

        val supportedCtx: net.kogics.kojo.core.KojoCtx = new NoOpKojoCtx {
          override def restartSupported: Boolean = true
          override def restartApp(): Unit = { restartCalls += 1 }
        }
        // Export-only edit (system settings unchanged)
        SettingsWindow.maybePromptRestart(
          initialTheme = "light",
          initialFontIncrease = "0",
          newTheme = "light",
          newFontIncrease = "0",
          runningTheme = "light",
          runningFontIncrease = "0",
          showDialog = (_, _) => {
            dialogCalls += 1
            Integer.valueOf(JOptionPane.YES_OPTION)
          }
        )(supportedCtx)
        dialogCalls should be(0)
        restartCalls should be(0)
      }
    })
  }
}
