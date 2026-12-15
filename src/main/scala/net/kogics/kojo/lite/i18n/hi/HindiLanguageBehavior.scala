package net.kogics.kojo.lite.i18n.hi

import java.awt.{Font, GraphicsEnvironment}
import javax.swing.UIManager
import javax.swing.text.StyleContext

import net.kogics.kojo.lite.i18n.LanguageBehavior

object HindiLanguageBehavior extends LanguageBehavior {
  private val HindiSample = "हिन्दी आगे मुड़ें कूँ कृ"

  // Register the bundled font lazily so behavior selection stays cheap before UI setup.
  private lazy val baseCompositeFont: Font = {
    val stream = getClass.getResourceAsStream("/i18n/NotoSansDevanagariUI-Regular.ttf")
    val loadedFont = try Font.createFont(Font.TRUETYPE_FONT, stream)
    finally stream.close()
    GraphicsEnvironment.getLocalGraphicsEnvironment.registerFont(loadedFont)
    // Swing's composite font supplies Latin fallback for mixed-language UI and editor text.
    StyleContext.getDefaultStyleContext.getFont(loadedFont.getFamily, Font.PLAIN, 12)
  }

  // Behavior selection precedes look-and-feel setup. Read its font defaults only
  // when a UI component first needs the look-and-feel-sized Hindi UI font.
  lazy val font: Font = {
    // Some look and feels, including Metal, only define component fonts.
    val defaultFont = Option(UIManager.getLookAndFeelDefaults.getFont("defaultFont"))
      .getOrElse(UIManager.getFont("Label.font"))
    StyleContext.getDefaultStyleContext.getFont(baseCompositeFont.getFamily, Font.PLAIN, defaultFont.getSize + 2)
  }

  override def customUiFont: Option[Font] = Some(font)

  override def splashMessageFontSizeDelta: Int = 3

  override def fontWithFallback(candidate: Font): Font = {
    // Java's logical fonts can lack Devanagari on Windows without supplemental fonts.
    if (candidate.canDisplayUpTo(HindiSample) == -1) candidate
    else baseCompositeFont.deriveFont(candidate.getStyle, candidate.getSize2D)
  }

  override def editorFont(baseFont: Font, baseSize: Float): Font =
    fontWithFallback(new Font(Font.MONOSPACED, baseFont.getStyle, 1).deriveFont(baseSize * 1.1f))

  // Lower matras in the monospace fallback extend beyond RSyntaxTextArea's metrics.
  override def editorBottomPadding: Int = 2

  // Upper matras need space above the monospace fallback's reported ascent.
  override def editorTopPadding: Int = 1
}
