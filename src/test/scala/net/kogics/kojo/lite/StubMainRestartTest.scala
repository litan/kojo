package net.kogics.kojo.lite

import java.io.File
import java.nio.charset.StandardCharsets
import java.util.prefs.Preferences

import scala.io.Source

import net.kogics.kojo.util.Utils
import org.junit.runner.RunWith
import org.scalatest.FunSuite
import org.scalatest.Matchers
import org.scalatest.junit.JUnitRunner

@RunWith(classOf[JUnitRunner])
class StubMainRestartTest extends FunSuite with Matchers {
  import ToolchainTestSupport._

  test("AppRestart contract builds jvmArgs and checks support respecting subKojo") {
    AppRestart.jvmArgs(true) should be(Seq(s"-D${AppRestart.SupportedProp}=true"))
    AppRestart.jvmArgs(false) should be(Seq.empty)
    withProperty(AppRestart.SupportedProp, "true") {
      AppRestart.isSupported(subKojo = false) should be(true)
      AppRestart.isSupported(subKojo = true) should be(false)
    }
    withProperty(AppRestart.SupportedProp, null) {
      AppRestart.isSupported(subKojo = false) should be(false)
      AppRestart.isSupported(subKojo = true) should be(false)
    }
  }

  test("DesktopMain supports restart and NewKojoInstance does not") {
    DesktopMain.restartSupported should be(true)
    NewKojoInstance.restartSupported should be(false)
  }

  test("DesktopMain restarts on RestartExitCode with empty args and stops on normal exit") {
    var receivedArgs = List.empty[List[String]]
    val exitCodes = Iterator(AppRestart.ExitCode, AppRestart.ExitCode, 0)
    DesktopMain.runWithRestart(Array("http://example.com/sample.kojo")) { args =>
      receivedArgs = receivedArgs :+ args.toList
      exitCodes.next()
    }
    receivedArgs should be(List(List("http://example.com/sample.kojo"), Nil, Nil))
  }

  test("DesktopMain does not restart on non-restart exit codes") {
    var invocations = 0
    DesktopMain.runWithRestart(Array.empty) { _ =>
      invocations += 1
      1
    }
    invocations should be(1)
  }

  test("NewKojoInstance does not restart even when child exits with RestartExitCode") {
    var invocations = 0
    NewKojoInstance.runWithRestart(Array("subKojo")) { _ =>
      invocations += 1
      AppRestart.ExitCode
    }
    invocations should be(1)
  }

  test("DesktopMain recomputes classpath on each call when toolchain selection changes") {
    val version = ScalaToolchain.scalaRelease.get
    withTempDir { root =>
      val trDir = provision(ScalaToolchain.toolchainDir(root, "tr", version), version)
      val hiDir = provision(ScalaToolchain.toolchainDir(root, "hi", version), version)
      val stockCp = List("/kojo/classes", "/coursier/scala-compiler-2.13.18.jar").mkString(File.pathSeparator)
      withProperty("kojo.install.dir", root.getPath) {
        withProperty("java.class.path", stockCp) {
          var trCp = List.empty[String]
          var hiCp = List.empty[String]
          var enCp = List.empty[String]
          withProperty("kojo.toolchain", "tr") {
            trCp = DesktopMain.classpath.split(File.pathSeparatorChar).toList
          }
          withProperty("kojo.toolchain", "hi") {
            hiCp = DesktopMain.classpath.split(File.pathSeparatorChar).toList
          }
          withProperty("kojo.toolchain", "en") {
            enCp = DesktopMain.classpath.split(File.pathSeparatorChar).toList
          }
          trCp should contain(new File(trDir, "scala-compiler.jar").getPath)
          hiCp should contain(new File(hiDir, "scala-compiler.jar").getPath)
          hiCp should not contain (new File(trDir, "scala-compiler.jar").getPath)
          enCp should not contain (new File(hiDir, "scala-compiler.jar").getPath)
          enCp should contain("/coursier/scala-compiler-2.13.18.jar")
        }
      }
    }
  }

  test("ScalaToolchain picks up cross-process kojo.properties language changes across restarts") {
    withTempDir { homeDir =>
      val (exitCode, output) = LanguageReloadTestHelper.runSubprocess(homeDir, "props-launcher", homeDir.getPath)
      withClue(s"Subprocess output:\n$output\n") {
        exitCode should be(0)
        output.linesIterator.toList should contain("RESULT=en,hi,en,hi")
      }
    }
  }

  test("ScalaToolchain handles fresh install and falls back to legacy Preferences until kojo.properties overrides user.language") {
    // -Djava.util.prefs.userRoot only isolates Unix FileSystemPreferences; avoid mutating real prefs on Win/Mac.
    assume(Preferences.userRoot().getClass.getName == "java.util.prefs.FileSystemPreferences")
    withTempDir { freshHome =>
      val (exitCode, output) = LanguageReloadTestHelper.runSubprocess(freshHome, "fresh-launcher", freshHome.getPath)
      withClue(s"Fresh output:\n$output\n") {
        exitCode should be(0)
        output.linesIterator.toList should contain("RESULT=en,hi")
      }
    }
    withTempDir { legacyHome =>
      val (seedCode, seedOut) = LanguageReloadTestHelper.runSubprocess(legacyHome, "seed-legacy-pref", "tr")
      withClue(s"Seed output:\n$seedOut\n") { seedCode should be(0) }
      val (exitCode, output) = LanguageReloadTestHelper.runSubprocess(legacyHome, "legacy-launcher", legacyHome.getPath)
      withClue(s"Legacy output:\n$output\n") {
        exitCode should be(0)
        output.linesIterator.toList should contain("RESULT=tr,hi,en")
      }
    }
  }

  test("Utils.updateAppProperties preserves properties updated by another process") {
    withTempDir { homeDir =>
      val (seedCode, seedOut) = LanguageReloadTestHelper.runSubprocess(homeDir, "seed-props", "en", "light")
      withClue(s"Seed output:\n$seedOut\n") { seedCode should be(0) }
      val (exitCode, output) = LanguageReloadTestHelper.runSubprocess(homeDir, "stale-writer", homeDir.getPath)
      withClue(s"Stale writer output:\n$output\n") {
        exitCode should be(0)
        output.linesIterator.toList should contain("RESULT=hi,dark")
      }
    }
  }
}

object LanguageReloadTestHelper {
  private[lite] def runSubprocess(homeDir: File, args: String*): (Int, String) = {
    val javaExec = new File(System.getProperty("java.home"), "bin/java").getPath
    val cp = System.getProperty("java.class.path")
    val cmd = Seq(
      javaExec,
      "-cp",
      cp,
      s"-Duser.home=${homeDir.getPath}",
      s"-Djava.util.prefs.userRoot=${homeDir.getPath}",
      "-Duser.language=en",
      getClass.getName.stripSuffix("$")
    ) ++ args
    val pb = new ProcessBuilder(cmd: _*)
    pb.redirectErrorStream(true)
    val proc = pb.start()
    val out = Source.fromInputStream(proc.getInputStream, StandardCharsets.UTF_8.name())
    val text = try out.mkString finally out.close()
    (proc.waitFor(), text)
  }

  private def writePropInChild(homeDir: File, lang: String): Unit = {
    val (code, out) = runSubprocess(homeDir, "write-prop", lang)
    require(code == 0, s"write-prop($lang) failed with $code:\n$out")
  }

  def main(args: Array[String]): Unit = args.toList match {
    case "write-prop" :: lang :: Nil =>
      Utils.updateAppProperties(Map("user.language" -> lang))

    case "seed-props" :: lang :: theme :: Nil =>
      Utils.updateAppProperties(Map("user.language" -> lang, "theme" -> theme))

    case "seed-legacy-pref" :: lang :: Nil =>
      val prefs = Preferences.userRoot().node(ScalaToolchain.prefsNodeName)
      prefs.put("user.language", lang)
      prefs.flush()

    case "props-launcher" :: homePath :: Nil =>
      val homeDir = new File(homePath)
      writePropInChild(homeDir, "en")
      Utils.reloadAppProperties()
      val initial = ScalaToolchain.selectedCode
      writePropInChild(homeDir, "hi")
      Utils.reloadAppProperties()
      val afterHi = ScalaToolchain.selectedCode
      writePropInChild(homeDir, "en")
      Utils.reloadAppProperties()
      val afterEn = ScalaToolchain.selectedCode
      writePropInChild(homeDir, "hi")
      Utils.reloadAppProperties()
      val afterHiAgain = ScalaToolchain.selectedCode
      println(s"RESULT=$initial,$afterHi,$afterEn,$afterHiAgain")

    case "fresh-launcher" :: homePath :: Nil =>
      val homeDir = new File(homePath)
      val initial = ScalaToolchain.selectedCode
      writePropInChild(homeDir, "hi")
      Utils.reloadAppProperties()
      val afterHi = ScalaToolchain.selectedCode
      println(s"RESULT=$initial,$afterHi")

    case "legacy-launcher" :: homePath :: Nil =>
      val homeDir = new File(homePath)
      val fromLegacy = ScalaToolchain.selectedCode
      writePropInChild(homeDir, "hi")
      Utils.reloadAppProperties()
      val afterHi = ScalaToolchain.selectedCode
      writePropInChild(homeDir, "en")
      Utils.reloadAppProperties()
      val afterEn = ScalaToolchain.selectedCode
      println(s"RESULT=$fromLegacy,$afterHi,$afterEn")

    case "stale-writer" :: homePath :: Nil =>
      val homeDir = new File(homePath)
      // Simulate a scratchpad already running with cached user.language=en, theme=light
      require(Utils.appProperty("user.language").contains("en"))
      require(Utils.appProperty("theme").contains("light"))
      // Main window switches language to Hindi in another JVM
      writePropInChild(homeDir, "hi")
      // Scratchpad updates theme without clobbering the main window's user.language=hi
      Utils.updateAppProperties(Map("theme" -> "dark"))
      Utils.reloadAppProperties()
      val lang = ScalaToolchain.selectedCode
      val theme = Utils.appProperty("theme").getOrElse("")
      println(s"RESULT=$lang,$theme")

    case other =>
      throw new IllegalArgumentException(s"Unexpected args: $other")
  }
}
