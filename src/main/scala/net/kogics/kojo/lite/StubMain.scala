/*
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

import java.io.File
import javax.swing.JOptionPane

import scala.collection.mutable.ArrayBuffer
import scala.sys.process.Process

import net.kogics.kojo.util.Utils

trait StubMain {
  import language.postfixOps
  def classpath: String
  def restartSupported: Boolean = false
  def firstInstance: Boolean
  def firstMain(args: Array[String]): Unit
  def firstMainDone(): Unit
  def nthMain(args: Array[String]): Unit
  def log(msg: String) = println(msg)
  def done(): Unit = {
    log("[INFO] Kojo Launcher Done.")
    System.exit(0)
  }

  def main(args: Array[String]): Unit = {
    val javaVersion = System.getProperty("java.version")
    println(s"Java version: $javaVersion")

    if (!Utils.isJavaAtLeast(8)) {
      JOptionPane.showMessageDialog(
        null,
        "Incompatible Java version - Kojo requires at least Java 8.\nVisit www.kogics.net/kojo-download for more information.",
        "Kojo startup error",
        JOptionPane.ERROR_MESSAGE
      )
      System.exit(1)
    }

    Utils.safeProcess {
      if (firstInstance) {
        log(s"[INFO] Running first Kojo instance with args: ${args.mkString("[", ", ", "]")}")
        firstMain(args)
        try {
          runWithRestart(args)(realMain)
        }
        finally {
          firstMainDone()
        }
      }
      else {
        log(s"[INFO] Running > first Kojo instance with args: ${args.mkString("[", ", ", "]")}")
        nthMain(args)
      }
    }
    done()
  }

  private[lite] def runWithRestart(initialArgs: Array[String])(launch: Array[String] => Int): Unit = {
    var currentArgs = initialArgs
    var exitCode = launch(currentArgs)
    while (restartSupported && exitCode == AppRestart.ExitCode) {
      log("[INFO] Restarting Kojo...")
      Utils.reloadAppProperties()
      ScalaToolchain.syncPreferences()
      currentArgs = Array.empty
      exitCode = launch(currentArgs)
    }
  }

  def realMain(kojoArgs: Array[String]): Int = {
    val javaHome = System.getProperty("java.home")
    log("[INFO] Java Home: " + javaHome)
    val javaExec = {
      if (new File(javaHome + "/bin/javaw.exe").exists) {
        log("[INFO] Using javaw")
        javaHome + "/bin/javaw"
      }
      else {
        javaHome + "/bin/java"
      }
    }
    val extraArgs = {
      if (Utils.isLinux) {
        "-Dsun.java2d.xrender=false "
      }
      else {
        ""
      }
    }
    val maxMem = {
      Utils.appProperty("memory.max") match {
        case Some(d) => d
        case None    => if (System.getProperty("sun.arch.data.model", "32") == "64") "2g" else "768m"
      }
    }
    def maybeMarlin = {
      if (System.getProperty("java.vendor", "").toLowerCase.contains("jetbrains"))
        "-Dsun.java2d.renderer=sun.java2d.marlin.MarlinRenderingEngine"
      else ""
    }

    def cmsGC =
      "-XX:+UseConcMarkSweepGC -XX:+CMSClassUnloadingEnabled"

    def reflectiveAccess = {
      "--add-opens java.desktop/javax.swing.text.html=ALL-UNNAMED " +
        "--add-opens java.desktop/sun.awt=ALL-UNNAMED " +
        "--add-opens java.desktop/sun.swing=ALL-UNNAMED " +
        "--add-opens java.desktop/sun.swing.table=ALL-UNNAMED " +
        "--add-opens java.base/java.lang=ALL-UNNAMED"
    }

    val javaVersionSpecificArgs = {
      if (Utils.isJava8) {
        s"$maybeMarlin $cmsGC".trim
      }
      else {
        s"$reflectiveAccess"
      }
    }

    val libPath = {
      val libraryPath = new StringBuilder(Utils.libDir)
      Utils.appProperty("library.path") match {
        case Some(path) => libraryPath.append(File.pathSeparator + path)
        case None       =>
      }
      val pythonVer = Utils.appProperty("python.version").getOrElse("3.8")
      Utils.appProperty("python.home") match {
        case Some(phome) =>
          libraryPath.append(
            File.pathSeparator + s"$phome/lib" +
              File.pathSeparatorChar + s"$phome/lib/python$pythonVer/site-packages/jep"
          )
        case None =>
      }
      libraryPath.toString
    }

    val extraEnv: Seq[(String, String)] = {
      if (Utils.isLinux) {
        val env = ArrayBuffer("LD_LIBRARY_PATH" -> libPath)
        Utils.appProperty("python.home") match {
          case Some(phome) => env.append("PYTHONHOME" -> phome)
          case None        =>
        }
        env.toSeq
      }
      else {
        Seq()
      }
    }

    val jvmDevOpts = Utils.appProperty("jvm.dev.opts") match {
      case Some(opts) => opts.concat(" ")
      case None =>
        var ret = ""
        if (Utils.isWin) {
          import com.formdev.flatlaf.util.UIScale
          val gc = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment.getDefaultScreenDevice.getDefaultConfiguration
          val systemScaleFactor = UIScale.getSystemScaleFactor(gc)
          if (systemScaleFactor > 1.0 && systemScaleFactor < 1.7) {
            ret = s"-Dsun.java2d.uiScale=1 -Dflatlaf.uiScale=$systemScaleFactor "
          }
        }
        ret
    }

    val cmdArgs = s"-client -Xms128m -Xmx$maxMem " +
      "-Xss1m " +
      s"$javaVersionSpecificArgs " +
      extraArgs +
      jvmDevOpts +
      s"net.kogics.kojo.lite.Main ${kojoArgs.mkString(" ")}"

    val command =
      Seq(
        javaExec,
        "-cp",
        classpath,
        s"-Djava.library.path=$libPath"
      ) ++ AppRestart.jvmArgs(restartSupported) ++ cmdArgs.split(' ')

    log(s"Java VM args: $cmdArgs")
    Process(command, None, extraEnv: _*) !
  }

  def createCp(xs: List[String]): String = {
    val ourCp = new StringBuilder
    //    Bad stuff on the classpath can clobber the launch of the Real Kojo
    //    val oldCp = System.getenv("CLASSPATH")
    //    if (oldCp != null) {
    //      ourCp.append(oldCp)
    //      ourCp.append(File.pathSeparatorChar)
    //    }

    // allow another way to customize classpath
    val kojoCp = System.getenv("KOJO_CLASSPATH")
    if (kojoCp != null) {
      // KOJO_CLASSPATH is set deliberately, so a toolchain jar in it is honored -
      // but it shadows Kojo's own Scala jars, so say so
      val (strays, _) = ScalaToolchainCheck.partitionStrays(kojoCp.split(File.pathSeparatorChar).toList)
      strays.foreach { s =>
        log(s"[WARNING] KOJO_CLASSPATH has a Scala toolchain jar that will shadow Kojo's own: $s")
      }
      ourCp.append(kojoCp)
      ourCp.append(File.pathSeparatorChar)
    }

    def addJars(dir: String): Unit = {
      // user jars are prepended, so a Scala toolchain jar among them would shadow
      // Kojo's own and break the compiler with a version mix - skip those
      val (strays, jars) = ScalaToolchainCheck.partitionStrays(Utils.filesInDir(dir, "jar"))
      strays.foreach { s =>
        log(s"[WARNING] Ignoring stray Scala toolchain jar in $dir: $s " +
          "(it would shadow Kojo's Scala toolchain; safe to delete)")
      }
      jars.foreach { x =>
        ourCp.append(dir)
        ourCp.append(File.separatorChar)
        ourCp.append(x)
        ourCp.append(File.pathSeparatorChar)
      }
    }

    // add all jars in user's kojo libk dir to classpath
    addJars(Utils.libDir)

    // add all jars in user's kojo extension dir to classpath
    val dirs = Utils.dirsInDir(Utils.extensionsDir)
    dirs.foreach(addJars)

    ourCp.append(xs.mkString(File.pathSeparator))
    ourCp.toString
  }
}
