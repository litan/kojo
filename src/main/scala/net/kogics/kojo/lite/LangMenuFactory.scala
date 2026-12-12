/*
 * Copyright (C) 2014 Eric Zoerner <eric.zoerner@gmail.com>
 * Copyright (C) 2012 Lalit Pant <pant.lalit@gmail.com>
 *
 * The contents of this file are subject to the GNU General Public License
 * Version 3 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of
 * the License at http://www.gnu.org/copyleft/gpl.html
 *
 * Software distributed under the License is distributed on an "AS
 * IS" basis, WITHOUT WARRANTY OF ANY KIND, either express or
 * implied. See the License for the specific language governing
 * rights and limitations under the License.
 *
 */
package net.kogics.kojo.lite

import java.awt.event.ActionEvent
import java.awt.event.ActionListener
import java.awt.Component
import java.awt.Container
import javax.swing.ImageIcon
import javax.swing.JCheckBoxMenuItem
import javax.swing.JLabel
import javax.swing.JMenu
import javax.swing.JOptionPane

import net.kogics.kojo.core
import net.kogics.kojo.lite.i18n.LangInit
import net.kogics.kojo.lite.i18n.LanguageBehavior
import net.kogics.kojo.util.Utils

/** Creates the Language menu.
  *
  * @author
  *   Eric Zoerner <a href="mailto:eric.zoerner@gmail.com">eric.zoerner@gmail.com</a>
  * @author
  *   Christoph Knabe http://public.beuth-hochschule.de/~knabe/
  */
object LangMenuFactory {

  val supportedLanguages = List("en", "sv", "fr", "pl", "nl", "eo", "hi", "de", "ru", "it", "hr", "tr", "es")

  def createLangMenu()(implicit kojoCtx: core.KojoCtx): JMenu =
    createLangMenu(
      runningLanguage = () => LangInit.language,
      showDialog = (pane, title) => showLanguageChangeDialog(pane, title)
    )

  private[lite] def createLangMenu(
      runningLanguage: () => String,
      showDialog: (JOptionPane, String) => AnyRef
  )(implicit kojoCtx: core.KojoCtx): JMenu = {
    var langMenus: Seq[JCheckBoxMenuItem] = Vector()
    val langHandler = new ActionListener {
      override def actionPerformed(e: ActionEvent): Unit = {
        val item = e.getSource.asInstanceOf[JCheckBoxMenuItem]
        val lang = e.getActionCommand
        if (lang == kojoCtx.userLanguage) {
          item.setSelected(true)
          return
        }
        kojoCtx.userLanguage = lang
        langMenus.foreach { mi =>
          mi.setSelected(mi.getActionCommand == lang)
        }
        if (lang == runningLanguage()) {
          return
        }
        val title = Utils.loadString("S_LangChange")
        if (kojoCtx.restartSupported) {
          val pane = languageChangePane(
            Utils.loadString("S_LangChangedRestart").format(item.getText),
            lang,
            JOptionPane.QUESTION_MESSAGE,
            JOptionPane.YES_NO_OPTION
          )
          val choice = showDialog(pane, title)
          if (choice == Integer.valueOf(JOptionPane.YES_OPTION)) {
            kojoCtx.restartApp()
          }
        }
        else {
          val pane = languageChangePane(
            Utils.loadString("S_LangChanged").format(item.getText),
            lang
          )
          showDialog(pane, title)
        }
      }
    }

    def langMenuItem(langCode: String) = {
      val langName = langNames(langCode)
      val mitem = new JCheckBoxMenuItem(langName)
      LanguageBehavior.forLanguage(langCode).customUiFont.foreach(mitem.setFont)
      mitem.addActionListener(langHandler)
      mitem.setActionCommand(langCode)
      // mitem.setIcon(langIcon(langCode))
      if (kojoCtx.userLanguage == langCode) {
        mitem.setSelected(true)
      }
      langMenus :+= mitem
      mitem
    }

    val langMenu = new JMenu(Utils.loadString("S_Language"))
    langMenu.setMnemonic('L')
    langMenu.setIcon(
      Utils.loadIcon("/images/generic-flag.png")
      // langIcon(kojoCtx.userLanguage)
    )
    supportedLanguages.foreach { lang => langMenu.add(langMenuItem(lang)) }
    langMenu
  }

  private def showLanguageChangeDialog(pane: JOptionPane, title: String)(implicit kojoCtx: core.KojoCtx): AnyRef = {
    val dialog = pane.createDialog(kojoCtx.frame, title)
    pane.selectInitialValue()
    try dialog.setVisible(true)
    finally dialog.dispose()
    pane.getValue
  }

  private[lite] def languageChangePane(
      message: String,
      lang: String,
      messageType: Int = JOptionPane.INFORMATION_MESSAGE,
      optionType: Int = JOptionPane.DEFAULT_OPTION
  ): JOptionPane = {
    val pane = new JOptionPane(message, messageType, optionType)
    LanguageBehavior.forLanguage(lang).customUiFont.foreach { font =>
      // The current UI may use another language. Update each wrapped message label.
      def setMessageFont(component: Component): Unit = component match {
        case label: JLabel => label.setFont(font)
        case container: Container => container.getComponents.foreach(setMessageFont)
        case _ =>
      }
      setMessageFont(pane)
    }
    pane
  }

  private val langNames = Map(
    "en" -> "English",
    "sv" -> "Svenska (Swedish)",
    "fr" -> "Français (French)",
    "pl" -> "Polski (Polish)",
    "nl" -> "Nederlands (Dutch)",
    "eo" -> "Esperanto (international)",
    "it" -> "Italiano (Italian)",
    "hi" -> "हिंदी (Hindi)",
    "de" -> "Deutsch (German)",
    "ru" -> "Русский (Russian)",
    "hr" -> "Hrvatski (Croatian)",
    "tr" -> "Türkçe (Turkish)",
    "es" -> "Español (Spanish)"
  )

  /** If the language code is not in this map, then the country defaults to same code as the language. */
  private val langToCountry = Map(
    "en" -> "us",
    "hi" -> "in"
  )
}
