/*
 * Copyright (C) 2026 Lalit Pant <pant.lalit@gmail.com>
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

/** Launcher/app restart contract. Keep lightweight; used by both DesktopMain and Main. */
object AppRestart {
  val ExitCode = 75
  val SupportedProp = "kojo.restart.supported"

  def jvmArgs(supported: Boolean): Seq[String] =
    if (supported) Seq(s"-D$SupportedProp=true")
    else Seq.empty

  def isSupported(subKojo: Boolean): Boolean =
    !subKojo && java.lang.Boolean.getBoolean(SupportedProp)
}
