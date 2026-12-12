package net.kogics.kojo.lite

import java.io.File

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
}
