package net.kogics.kojo.lite.i18n.hi

import java.awt.{Font, GraphicsEnvironment}
import javax.swing.UIManager
import javax.swing.text.StyleContext

import net.kogics.kojo.lite.i18n.LanguageBehavior

object HindiLanguageBehavior extends LanguageBehavior {
  // Behavior selection precedes look-and-feel setup. Read its font defaults only
  // when a UI component first needs the Hindi font.
  lazy val font: Font = {
    val stream = getClass.getResourceAsStream("/i18n/NotoSansDevanagariUI-Regular.ttf")
    val loadedFont = try Font.createFont(Font.TRUETYPE_FONT, stream)
    finally stream.close()
    GraphicsEnvironment.getLocalGraphicsEnvironment.registerFont(loadedFont)
    // Some look and feels, including Metal, only define component fonts.
    val defaultFont = Option(UIManager.getLookAndFeelDefaults.getFont("defaultFont"))
      .getOrElse(UIManager.getFont("Label.font"))
    // Swing's composite font supplies Latin fallback for mixed-language labels.
    StyleContext.getDefaultStyleContext.getFont(loadedFont.getFamily, Font.PLAIN, defaultFont.getSize + 2)
  }

  override def customUiFont: Option[Font] = Some(font)

  override def splashMessageFontSizeDelta: Int = 3

  override def editorFont(baseFont: Font, baseSize: Float): Font = {
    val mono = new Font(Font.MONOSPACED, baseFont.getStyle, 1).deriveFont(baseSize * 1.1f)
    withHindiFallback(mono)
  }

  private[lite] def withHindiFallback(mono: Font): Font = {
    // Java's Monospaced family can lack Devanagari on Windows without supplemental fonts.
    if (mono.canDisplayUpTo("हिन्दी आगे मुड़ें कूँ कृ") == -1) mono
    else font.deriveFont(mono.getStyle, mono.getSize2D)
  }

  // Lower matras in the monospace fallback extend beyond RSyntaxTextArea's metrics.
  override def editorBottomPadding: Int = 2

  // Upper matras need space above the monospace fallback's reported ascent.
  override def editorTopPadding: Int = 1
}
