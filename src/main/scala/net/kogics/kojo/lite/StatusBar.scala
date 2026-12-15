package net.kogics.kojo.lite

import java.awt.BorderLayout
import java.awt.Color
import java.awt.Font
import javax.swing.BorderFactory
import javax.swing.JLabel
import javax.swing.JPanel

import net.kogics.kojo.lite.i18n.LanguageBehavior

class StatusBar(languageBehavior: LanguageBehavior = LanguageBehavior.current) extends JPanel {
  setLayout(new BorderLayout())
  val statusText = new JLabel
  statusText.setFont(languageBehavior.fontWithFallback(new Font(Font.SANS_SERIF, Font.PLAIN, 11)))
  statusText.setBorder(BorderFactory.createLineBorder(Color.lightGray))
  add(statusText, BorderLayout.CENTER)

  val lineCol = new JLabel
  lineCol.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12))
  lineCol.setBorder(BorderFactory.createLineBorder(Color.lightGray))
  add(lineCol, BorderLayout.EAST)

  def showText(text: String): Unit = {
    statusText.setText(text)
  }

  def showCaretPos(line: Int, col: Int): Unit = {
    lineCol.setText(s"${" " * 12}$line | $col${" " * 12}")
  }
}
