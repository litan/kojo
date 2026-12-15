package net.kogics.kojo.lite

import java.awt.{Font, GraphicsEnvironment, Rectangle, RenderingHints, Toolkit}
import java.awt.event.{ActionEvent, InputEvent, KeyEvent}
import java.awt.font.TextLayout
import java.awt.image.BufferedImage
import java.lang.reflect.InvocationTargetException
import javax.swing.{JEditorPane, JFrame, KeyStroke, SwingUtilities}
import javax.swing.text.View
import javax.swing.text.html.HTMLDocument
import net.kogics.kojo.lite.i18n.hi.HindiLanguageBehavior
import net.kogics.kojo.lite.i18n.{HindiInit, LanguageBehavior, LanguageEditorDataRegistry}
import net.kogics.kojo.util.Utils
import org.fife.ui.rsyntaxtextarea.{RSyntaxTextArea, RSyntaxTextAreaEditorKit, SyntaxConstants, TokenTypes}
import org.fife.ui.rtextarea.RTextArea
import org.jmock.{Expectations, Mockery}
import org.jmock.Expectations.returnValue
import org.jmock.lib.legacy.ClassImposteriser
import org.junit.runner.RunWith
import org.scalatest.{FunSuite, Matchers}
import org.scalatest.junit.JUnitRunner

@RunWith(classOf[JUnitRunner])
class HindiEditorFontTest extends FunSuite with Matchers {
  private def onEdt(body: => Unit): Unit = {
    try SwingUtilities.invokeAndWait(new Runnable {
      def run(): Unit = body
    })
    catch { case e: InvocationTargetException => throw e.getCause }
  }

  private def withEditor(language: String)(body: ScriptEditor => Unit): Unit =
    withEditor(language, LanguageBehavior.forLanguage(language))(body)

  private def withEditor(language: String, behavior: LanguageBehavior)(body: ScriptEditor => Unit): Unit = {
    val previousContext = Utils.kojoCtx
    val manager = RSyntaxTextArea.getCodeTemplateManager()
    val savedTemplates = manager.getTemplates
    val templatesEnabled = RSyntaxTextArea.getTemplatesEnabled()
    val iconGroup = RTextArea.getIconGroup()
    val context = new Mockery
    context.setImposteriser(ClassImposteriser.INSTANCE)
    val execution = context.mock(classOf[CodeExecutionSupport])
    val kojoContext = new NoOpKojoCtx {
      override def userLanguage: String = language
    }
    context.checking(new Expectations {
      allowing(execution).kojoCtx; will(returnValue(kojoContext))
      allowing(execution).imanip; will(returnValue(None))
    })
    val frame = new JFrame
    try {
      val editor = new ScriptEditor(execution, frame, behavior)
      editor.showInterpreterPane()
      frame.setContentPane(editor)
      frame.setUndecorated(true)
      frame.setFocusableWindowState(false)
      frame.setLocation(-10000, -10000)
      frame.setSize(820, 420)
      frame.setVisible(true)
      body(editor)
    }
    finally {
      frame.dispose()
      Utils.kojoCtx = previousContext
      manager.replaceTemplates(savedTemplates)
      RSyntaxTextArea.setTemplatesEnabled(templatesEnabled)
      if (iconGroup != null) RTextArea.setIconGroup(iconGroup)
    }
    context.assertIsSatisfied()
  }

  test("default and Turkish editor fonts and line metrics match the original initialization") {
    onEdt {
      for (language <- List("en", "hi");
          behavior <- List(LanguageBehavior.Default, LanguageBehavior.forLanguage("tr"))) {
        withEditor(language, behavior) { editor =>
          val expected = new RSyntaxTextArea(5, 80)
          expected.setSyntaxEditingStyle(editor.codePane.getSyntaxEditingStyle)
          Theme.currentTheme.loadEditorTheme.apply(expected)
          val themedFont = expected.getFont
          val baseFont = GraphicsEnvironment.getLocalGraphicsEnvironment.getAvailableFontFamilyNames
            .find(_.equalsIgnoreCase("Consolas"))
            .map(family => new Font(family, themedFont.getStyle, themedFont.getSize))
            .getOrElse(themedFont)
          expected.setFont(baseFont.deriveFont(editor.getFont.getSize2D))
          val increase = new RSyntaxTextAreaEditorKit.IncreaseFontSizeAction
          for (_ <- 1 to 2) increase.actionPerformedImpl(null, expected)
          editor.codePanes.foreach { pane =>
            pane.getFont should be(expected.getFont)
            pane.getLineHeight should be(expected.getLineHeight)
            pane.getMaxAscent should be(expected.getMaxAscent)
            for (kind <- List(TokenTypes.IDENTIFIER, TokenTypes.RESERVED_WORD,
                TokenTypes.COMMENT_EOL, TokenTypes.LITERAL_STRING_DOUBLE_QUOTE)) {
              pane.getFontForTokenType(kind) should be(expected.getFontForTokenType(kind))
            }
          }
        }
      }
    }
  }

  test("the Hindi aage snippet expands through the existing shortcut in both editor panes") {
    onEdt {
      val previousData = LanguageEditorDataRegistry.current
      try {
        HindiInit.preInit()
        withEditor("hi") { editor =>
          val proposals = collection.mutable.ArrayBuffer.empty[org.fife.ui.autocomplete.Completion]
          editor.provider.addTemplateProposals(proposals, "aag", 3)
          proposals.map(_.getInputText).toList should be(List("aage"))
          proposals.head.asInstanceOf[org.fife.ui.autocomplete.TemplateCompletion]
            .getInsertionInfo(editor.codePane, false).getTextToInsert should be("आगे()")

          val shortcut = KeyStroke.getKeyStroke(
            KeyEvent.VK_SPACE,
            Toolkit.getDefaultToolkit.getMenuShortcutKeyMask | InputEvent.SHIFT_DOWN_MASK
          )
          val before = "// before\n"
          val after = "\n// after"
          editor.codePanes.foreach { pane =>
            pane.setText(before + "aage" + after)
            pane.setCaretPosition(before.length + "aage".length)
            val action = pane.getActionMap.get(pane.getInputMap.get(shortcut))
            action should not be (null)
            action.actionPerformed(new ActionEvent(pane, ActionEvent.ACTION_PERFORMED, ""))
            pane.getText should be(before + "आगे()" + after)
            pane.getCaretPosition should be(before.length + "आगे(".length)
            pane.replaceSelection("100")
            pane.getText should be(before + "आगे(100)" + after)
          }
        }
      }
      finally LanguageEditorDataRegistry.register(previousData)
    }
  }

  test("an injected behavior controls fonts and padding independently of the context language") {
    onEdt {
      val selected = LanguageBehavior.current
      val requestedSizes = collection.mutable.ListBuffer.empty[Float]
      val customFont = new Font(Font.SERIF, Font.ITALIC, 20).deriveFont(20.5f)
      val behavior = new LanguageBehavior {
        override def editorFont(baseFont: Font, baseSize: Float): Font = {
          requestedSizes += baseSize
          customFont
        }
        override def editorBottomPadding: Int = 3
        override def editorTopPadding: Int = 2
      }
      withEditor("hi", behavior) { editor =>
        requestedSizes.toList should be(List.fill(2)(editor.getFont.getSize2D))
        val expected = new RSyntaxTextArea(5, 80)
        expected.setSyntaxEditingStyle(editor.codePane.getSyntaxEditingStyle)
        Theme.currentTheme.loadEditorTheme.apply(expected)
        expected.setFont(customFont)
        val increase = new RSyntaxTextAreaEditorKit.IncreaseFontSizeAction
        for (_ <- 1 to 2) increase.actionPerformedImpl(null, expected)
        editor.codePanes.foreach { pane =>
          pane.getFont should be(expected.getFont)
          pane.getLineHeight should be(expected.getLineHeight + 5)
          pane.getMaxAscent should be(expected.getMaxAscent + 2)
        }
      }
      withEditor("en", LanguageBehavior.forLanguage("hi")) { editor =>
        editor.codePanes.foreach(checkMatras)
      }
      (LanguageBehavior.current eq selected) should be(true)
    }
  }

  private def incompleteHindiFont(family: String, style: Int, size2D: Float): Font =
    new Font(family, style, math.round(size2D)) {
      override def getSize2D: Float = size2D
      override def canDisplayUpTo(text: String): Int = text.indexOf('ि')
    }

  private def hindiFallbackBehavior: LanguageBehavior = new LanguageBehavior {
    override def splashMessageFontSizeDelta: Int = HindiLanguageBehavior.splashMessageFontSizeDelta
    override def fontWithFallback(font: Font): Font =
      HindiLanguageBehavior.fontWithFallback(incompleteHindiFont(font.getFamily, font.getStyle, font.getSize2D))
    override def editorFont(baseFont: Font, baseSize: Float): Font =
      HindiLanguageBehavior.fontWithFallback(incompleteHindiFont(Font.MONOSPACED, baseFont.getStyle, baseSize * 1.1f))
    override def editorTopPadding: Int = HindiLanguageBehavior.editorTopPadding
    override def editorBottomPadding: Int = HindiLanguageBehavior.editorBottomPadding
  }

  test("Hindi keeps a supported font and uses bundled Noto for incomplete Devanagari coverage") {
    onEdt {
      val supported = new Font(Font.MONOSPACED, Font.PLAIN, 16) {
        override def canDisplayUpTo(text: String): Int = -1
      }
      HindiLanguageBehavior.fontWithFallback(supported) should be theSameInstanceAs supported

      val incomplete = incompleteHindiFont(Font.MONOSPACED, Font.BOLD | Font.ITALIC, 15.4f)
      val fallback = HindiLanguageBehavior.fontWithFallback(incomplete)
      fallback.getFamily should be("Noto Sans Devanagari UI")
      fallback.getStyle should be(incomplete.getStyle)
      fallback.getSize2D should be(incomplete.getSize2D)
      fallback.canDisplayUpTo("val नाम = \"हिन्दी\"") should be(-1)

      withEditor("hi", hindiFallbackBehavior) { editor =>
        editor.codePanes.foreach { pane =>
          pane.getFont.getFamily should be("Noto Sans Devanagari UI")
          checkMatras(pane)
        }
        for (_ <- 1 to 4) {
          editor.increaseFontSizeAction.actionPerformed(null)
          editor.codePanes.foreach(checkMatras)
        }
        for (_ <- 1 to 4) {
          editor.decreaseFontSizeAction.actionPerformed(null)
          editor.codePanes.foreach(checkMatras)
        }
      }
    }
  }

  test("output pane, error pane, status bar, and splash screen fall back to bundled Noto when logical fonts lack Devanagari") {
    onEdt {
      val behavior = hindiFallbackBehavior
      val splashFont = SplashScreen.messageFont(behavior)
      splashFont.getFamily should be("Noto Sans Devanagari UI")
      splashFont.getStyle should be(Font.BOLD | Font.ITALIC)
      splashFont.getSize should be(14 + HindiLanguageBehavior.splashMessageFontSizeDelta)
      splashFont.canDisplayUpTo("लोड हो रहा है") should be(-1)

      val statusBar = new StatusBar(behavior)
      statusBar.statusText.getFont.getFamily should be("Noto Sans Devanagari UI")
      statusBar.statusText.getFont.getSize should be(11)
      statusBar.statusText.getFont.canDisplayUpTo("माउस की स्थिति: (1.0, 2.0)") should be(-1)

      val context = new Mockery
      context.setImposteriser(ClassImposteriser.INSTANCE)
      val execution = context.mock(classOf[CodeExecutionSupport])
      val kojoContext = context.mock(classOf[net.kogics.kojo.core.KojoCtx])
      context.checking(new Expectations {
        allowing(execution).kojoCtx; will(returnValue(kojoContext))
        allowing(kojoContext).baseFontSize; will(returnValue(14))
        allowing(kojoContext).screenDpiFontDelta; will(returnValue(0))
        allowing(kojoContext).fullScreenOutputAction(); will(returnValue(null))
      })
      val outputPane = new OutputPane(execution, behavior)
      outputPane.outputWindow.getFont.getFamily should be("Noto Sans Devanagari UI")
      outputPane.outputWindow.getFont.getSize should be(14)
      outputPane.outputWindow.getFont.canDisplayUpTo("val नाम = \"हिन्दी\"") should be(-1)
      outputPane.increaseOutputFontSize()
      outputPane.outputWindow.getFont.getFamily should be("Noto Sans Devanagari UI")
      outputPane.outputWindow.getFont.getSize should be(15)

      def htmlViewFonts(pane: JEditorPane): List[(String, Font)] = {
        val doc = pane.getDocument.asInstanceOf[HTMLDocument]
        val sheet = doc.getStyleSheet
        def walk(v: View): List[(String, Font)] =
          if (v.getViewCount == 0 && v.getElement != null) {
            val text = doc.getText(v.getStartOffset, v.getEndOffset - v.getStartOffset).trim
            if (text.nonEmpty) List(text -> sheet.getFont(v.getAttributes)) else Nil
          }
          else (0 until v.getViewCount).toList.flatMap(i => walk(v.getView(i)))
        walk(pane.getUI.getRootView(pane))
      }

      val errorMessage = "त्रुटि: मान क = 1"
      outputPane.appendError(errorMessage)
      val rendered = htmlViewFonts(outputPane.errorWindow)
      val headingText = Utils.loadString("S_OutputScriptProblem").trim
      val headingEntry = rendered.find(_._1 == headingText).getOrElse(fail(s"Heading not found in $rendered"))
      headingEntry._2.getFamily should be("Noto Sans Devanagari UI")
      headingEntry._2.canDisplayUpTo(headingText) should be(-1)
      val errorEntry = rendered.find(_._1 == errorMessage).getOrElse(fail(s"Error text not found in $rendered"))
      errorEntry._2.getFamily should be("Noto Sans Devanagari UI")
      errorEntry._2.canDisplayUpTo(errorMessage) should be(-1)

      val storyTeller = new net.kogics.kojo.story.StoryTeller(new NoOpKojoCtx, behavior)
      storyTeller.ep.getFont.getFamily should be("Noto Sans Devanagari UI")
      storyTeller.ep.setText("<body><div>परिचय</div><pre><code><a href='http://runhandler/t/0'>पोंछो()</a></code></pre></body>")
      val storyRendered = htmlViewFonts(storyTeller.ep)
      for (sample <- List("परिचय", "पोंछो()")) {
        val entry = storyRendered.find(_._1 == sample).getOrElse(fail(s"$sample not found in $storyRendered"))
        entry._2.getFamily should be("Noto Sans Devanagari UI")
        entry._2.canDisplayUpTo(sample) should be(-1)
      }
      context.assertIsSatisfied()
    }
  }

  private def checkMatras(pane: RSyntaxTextArea): Unit = {
    val image = new BufferedImage(800, 260, BufferedImage.TYPE_INT_ARGB)
    val graphics = image.createGraphics()
    try {
      graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
      for (kind <- List(TokenTypes.IDENTIFIER, TokenTypes.RESERVED_WORD,
          TokenTypes.COMMENT_EOL, TokenTypes.LITERAL_STRING_DOUBLE_QUOTE)) {
        val font = pane.getFontForTokenType(kind)
        font.getFamily should be(pane.getFont.getFamily)
        font.canDisplayUpTo("किं कीं कुं कूँ कृं हैं हूँ val") should be(-1)
        val layout = new TextLayout("किं कीं कुं कूँ कृं हैं हूँ", font, graphics.getFontRenderContext)
        val ink = layout.getPixelBounds(null, 0, 0)
        val ascent = pane.getMaxAscent
        val lineHeight = pane.getLineHeight
        assert(-ink.y <= ascent && ink.getMaxY <= lineHeight - ascent,
          s"font=$font, ink=$ink, ascent=$ascent, lineHeight=$lineHeight")
      }
    }
    finally graphics.dispose()
  }

  test("Hindi fonts give both editors room for matras before and after zooming") {
    onEdt {
      var romanSize = 0.0f
      withEditor("en") { editor => romanSize = editor.codePane.getFont.getSize2D }
      withEditor("hi") { editor =>
        editor.codePanes.foreach { pane =>
          pane.getFont.getSize2D should be > romanSize
          checkMatras(pane)
        }
        for (_ <- 1 to 4) {
          editor.increaseFontSizeAction.actionPerformed(null)
          editor.codePanes.foreach(checkMatras)
        }
        for (_ <- 1 to 4) {
          editor.decreaseFontSizeAction.actionPerformed(null)
          editor.codePanes.foreach(checkMatras)
        }
      }
    }
  }

  private def paint(pane: RSyntaxTextArea, image: BufferedImage, clip: Rectangle): Unit = {
    val graphics = image.createGraphics()
    try {
      graphics.setClip(clip)
      pane.paint(graphics)
    }
    finally graphics.dispose()
  }

  private def checkMatraRepaint(behavior: LanguageBehavior): Unit = {
    withEditor("hi", behavior) { editor =>
      for (pane <- editor.codePanes;
          style <- List(editor.SYNTAX_STYLE_SCALA2, SyntaxConstants.SYNTAX_STYLE_SCALA);
          size <- List(pane.getFont.getSize2D, 17.0f, 21.0f);
          matra <- List("िं", "ूँ", "ृ")) {
        pane.setSyntaxEditingStyle(style)
        pane.setFont(pane.getFont.deriveFont(size))
        pane.setHighlightCurrentLine(false)
        pane.setAnimateBracketMatching(false)
        pane.getCaret.setVisible(false)
        pane.setSize(720, 180)
        pane.setText("मान ऊपर = 1\nचर क = 2\nपरिभाषा नीचे() = 3\n")
        val complete = new Rectangle(0, 0, pane.getWidth, pane.getHeight)
        val partial = new BufferedImage(pane.getWidth, pane.getHeight, BufferedImage.TYPE_INT_ARGB)
        paint(pane, partial, complete)
        val line = pane.modelToView(pane.getLineStartOffset(1))
        val dirtyLine = new Rectangle(0, line.y, pane.getWidth, pane.getLineHeight)
        pane.getDocument.insertString(pane.getText.indexOf("क =") + 1, matra, null)
        paint(pane, partial, dirtyLine)
        val full = new BufferedImage(pane.getWidth, pane.getHeight, BufferedImage.TYPE_INT_ARGB)
        paint(pane, full, complete)
        val differences = (for {
          y <- 0 until pane.getHeight
          x <- 0 until pane.getWidth
          if partial.getRGB(x, y) != full.getRGB(x, y)
        } yield (x, y)).size
        withClue(s"family=${pane.getFont.getFamily}, style=$style, size=$size, matra=$matra: ") {
          differences should be(0)
        }
      }
    }
  }

  test("adding a matra repaints completely within its line in both coloring modes") {
    onEdt {
      checkMatraRepaint(LanguageBehavior.forLanguage("hi"))
      checkMatraRepaint(hindiFallbackBehavior)
    }
  }
}
