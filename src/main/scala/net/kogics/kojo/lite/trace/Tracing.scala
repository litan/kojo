/*
 * Copyright (C) 2013 "Sami Jaber" <jabersami@gmail.com>
 * Copyright (C) 2013 Lalit Pant <pant.lalit@gmail.com>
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
package net.kogics.kojo
package lite
package trace

import java.awt.geom.AffineTransform
import java.awt.geom.Point2D
import java.awt.Color
import java.awt.Font
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.logging.Level
import java.util.logging.Logger

import scala.collection.mutable.ArrayBuffer
import scala.collection.mutable.HashMap
import scala.jdk.CollectionConverters._
import scala.reflect.internal.util.BatchSourceFile
import scala.reflect.internal.util.Position
import scala.tools.nsc.reporters.Reporter
import scala.tools.nsc.Global
import scala.tools.nsc.Settings
import scala.util.control.Breaks.break
import scala.util.control.Breaks.breakable

import com.sun.jdi.connect.LaunchingConnector
import com.sun.jdi.event.BreakpointEvent
import com.sun.jdi.event.ClassPrepareEvent
import com.sun.jdi.event.ExceptionEvent
import com.sun.jdi.event.MethodEntryEvent
import com.sun.jdi.event.MethodExitEvent
import com.sun.jdi.event.StepEvent
import com.sun.jdi.event.ThreadStartEvent
import com.sun.jdi.event.VMDeathEvent
import com.sun.jdi.event.VMDisconnectEvent
import com.sun.jdi.event.VMStartEvent
import com.sun.jdi.request.EventRequest
import com.sun.jdi.AbsentInformationException
import com.sun.jdi.ArrayReference
import com.sun.jdi.Bootstrap
import com.sun.jdi.DoubleValue
import com.sun.jdi.IntegerValue
import com.sun.jdi.InvocationException
import com.sun.jdi.LocalVariable
import com.sun.jdi.ObjectReference
import com.sun.jdi.ReferenceType
import com.sun.jdi.StackFrame
import com.sun.jdi.StringReference
import com.sun.jdi.ThreadReference
import com.sun.jdi.Value
import com.sun.jdi.VirtualMachine
import net.kogics.kojo.core.Picture
import net.kogics.kojo.core.RunContext
import net.kogics.kojo.core.Turtle
import net.kogics.kojo.core.TwMode
import net.kogics.kojo.picture.Pic
import net.kogics.kojo.util.Utils
import net.kogics.kojo.xscala.CompilerOutputHandler

class Tracing(builtins: Builtins, traceListener: TraceListener, runCtx: RunContext) {
  private val Log = Logger.getLogger(getClass.getName)
  @volatile var currThread: ThreadReference = _
  @volatile private var currVm: VirtualMachine = _
  @volatile private var stopRequested = false
  private val traceActive = new AtomicBoolean(false)
  private val endNotified = new AtomicBoolean(true)
  private val debugger = new TraceDebugger(this, traceListener)
  val tmpdir = "%s/kojo_%s".format(System.getProperty("java.io.tmpdir"), System.getProperty("user.name"))
  val tmpDirOnDisk = new File(tmpdir)
  if (!tmpDirOnDisk.exists()) {
    tmpDirOnDisk.mkdirs()
  }
  val settings = makeSettings()
  val turtles = new HashMap[Long, Turtle]
  val pictures = new HashMap[Long, Picture]
  @volatile var evtReqs: Vector[EventRequest] = _
  @volatile var hiddenEventCount = 0
  @volatile var codeLines: Vector[String] = _
  @volatile var vmRunning = false
  @volatile var verboseTrace = false
  @volatile var traceLevel = 1

  val currEvtVec = new HashMap[String, MethodEvent]

  val listener = new CompilerOutputHandler(runCtx)

  private val traceCompileErrorHeader =
    "This script cannot be traced because it either has an error\n" +
      "or uses an operation that is not supported under tracing.\n\n"
  @volatile private var reportedTraceErrorHeader = false

  private def reportTraceErrorHeaderIfNeeded(): Unit = {
    if (!reportedTraceErrorHeader) {
      reportedTraceErrorHeader = true
      runCtx.reportError(traceCompileErrorHeader)
    }
  }

  val reporter = new Reporter {
    override def info0(position: Position, msg: String, severity: Severity, force: Boolean): Unit = {
//      severity.count += 1
      lazy val line = position.line - lineNumOffset
      lazy val offset = position.point - offsetDelta
      severity match {
        case ERROR if position.isDefined =>
          reportTraceErrorHeaderIfNeeded()
          listener.error(msg, line, position.column, offset, position.lineContent)
        case WARNING if position.isDefined =>
          listener.warning(msg, line, position.column)
        case INFO if position.isDefined =>
          listener.info(msg, line, position.column)
        case _ =>
          listener.message(msg)
      }
    }
  }
  val compiler = new Global(settings, reporter)

  val prefix0 = """object Wrapper {
val builtins = net.kogics.kojo.lite.trace.TracingBuiltins
import builtins._
import TSCanvas._
import turtle0.{ clear => _, _ }
net.kogics.kojo.lite.i18n.LangInit()
net.kogics.kojo.lite.i18n.LangInit.initPhase2(builtins)
val _sq = 1 to 5 // speed things up for Scala 2.10.3
class UserCode {
"""

  val prefix = "%s%s\n".format(prefix0, Utils.initCode(TwMode).getOrElse(""))
  val prefixLines = prefix.linesIterator.size
  @volatile var includedLines = 0
  def lineNumOffset = prefixLines + includedLines
  @volatile var offsetDelta = 0

  val codeTemplate = """%s%s
}
    
def _main() {
    new UserCode
}
def main(args: Array[String]) {
  _main()
}
}
"""

  private def notifyEndOnce(): Unit = {
    if (endNotified.compareAndSet(false, true)) {
      traceListener.onEnd()
    }
  }

  def stop(): Unit = {
    stopRequested = true
    debugger.stop()
    notifyEndOnce()
    val vm = currVm
    if (vm != null) {
      vmRunning = false
      try { vm.exit(1) }
      catch { case _: Throwable => }
    }
    else if (vmRunning && currThread != null) {
      vmRunning = false
      try { currThread.virtualMachine.exit(1) }
      catch { case _: Throwable => }
    }
  }

  private def compileExpanded(code0: String, inclLines: Int, includedChars: Int): Boolean = {
    reportedTraceErrorHeader = false
    includedLines = inclLines
    offsetDelta = prefix.length + includedChars
    val code = codeTemplate.format(prefix, code0)
    val codeFile = new BatchSourceFile("scripteditor", code)
    val run = new compiler.Run
    reporter.reset()
    run.compileSources(List(codeFile))
    !reporter.hasErrors
  }

  def compile(code00: String): Boolean = {
    reportedTraceErrorHeader = false
    try {
      val (code0, inclLines, includedChars) = Utils.preProcessInclude(code00)
      compileExpanded(code0, inclLines, includedChars)
    }
    catch {
      case iae: IllegalArgumentException =>
        reportTraceErrorHeaderIfNeeded()
        runCtx.reportError(s"${Utils.exceptionMessage(iae)}\n"); false
      case e: Throwable => throw e
    }
  }

  def makeSettings() = {
    val iSettings = new Settings()
    iSettings.usejavacp.value = true
    iSettings.outputDirs.setSingleOutput(tmpdir)
    iSettings.g.value = "notailcalls"
    iSettings.nowarn.value = true
    iSettings
  }

  def launchVM() = {
    val conns = Bootstrap.virtualMachineManager.allConnectors
    val connector =
      conns.asScala.find(_.name.equals("com.sun.jdi.RawCommandLineLaunch")).get.asInstanceOf[LaunchingConnector]

    // set connector arguments
    val connArgs = connector.defaultArguments()
    val command = connArgs.get("command")
    if (command == null)
      throw new Error("Bad launching connector")

    val port = 8001 + builtins.random(1000)

    val cmdLine =
      if (System.getProperty("os.name").contains("Windows"))
        s"""-Xrunjdwp:transport=dt_shmem,address=127.0.0.1:$port,suspend=y -classpath "$tmpdir${File.pathSeparator}${System
            .getProperty("java.class.path")}" -client -Xms32m -Xmx768m Wrapper"""
      else
        s"""-Xrunjdwp:transport=dt_socket,address=127.0.0.1:$port,suspend=y -classpath "$tmpdir${File.pathSeparator}${System
            .getProperty("java.class.path")}" -client -Xms32m -Xmx768m Wrapper"""

    val javaHome = System.getProperty("java.home")
    val javaExec =
      if (new File(javaHome + "/bin/javaw.exe").exists) {
        javaHome + "/bin/javaw"
      }
      else {
        javaHome + "/bin/java"
      }

    command.setValue(s""""$javaExec" $cmdLine""")

    //    println(s"command: $command")

    val address = connArgs.get("address")
    address.setValue(s"127.0.0.1:$port")

    val vm = connector.launch(connArgs)
    vm
  }

  val ignoreMethods = Set("main", "_main", "<clinit>", "$init$")
  val notSupported = Vector("animate", "Story", "Staging.", "Mw.", "runInBackground")
  private lazy val execPragmaRegex = {
    val keywords = Vector("exec", Utils.execPragma).distinct.map(java.util.regex.Pattern.quote).mkString("|")
    (s"""(?m)^[ \\t]*//[ \\t]*#($keywords)(?:\\s|$$)""").r
  }

  private def stripComments(code: String): String = {
    val sb = new StringBuilder(code.length)
    var i = 0
    val len = code.length
    while (i < len) {
      val c = code.charAt(i)
      if (c == '"' && i + 2 < len && code.charAt(i + 1) == '"' && code.charAt(i + 2) == '"') {
        sb.append("\"\"\"")
        i += 3
        var closed = false
        while (i < len && !closed) {
          if (code.charAt(i) == '"' && i + 2 < len && code.charAt(i + 1) == '"' && code.charAt(i + 2) == '"') {
            sb.append("\"\"\"")
            i += 3
            closed = true
          }
          else {
            sb.append(code.charAt(i))
            i += 1
          }
        }
      }
      else if (c == '"') {
        sb.append(c)
        i += 1
        var closed = false
        while (i < len && !closed) {
          val ch = code.charAt(i)
          sb.append(ch)
          i += 1
          if (ch == '\\' && i < len) {
            sb.append(code.charAt(i))
            i += 1
          }
          else if (ch == '"' || ch == '\n') {
            closed = true
          }
        }
      }
      else if (c == '/' && i + 1 < len && code.charAt(i + 1) == '/') {
        i += 2
        while (i < len && code.charAt(i) != '\n') {
          i += 1
        }
      }
      else if (c == '/' && i + 1 < len && code.charAt(i + 1) == '*') {
        i += 2
        var depth = 1
        while (i < len && depth > 0) {
          if (code.charAt(i) == '/' && i + 1 < len && code.charAt(i + 1) == '*') {
            depth += 1
            i += 2
          }
          else if (code.charAt(i) == '*' && i + 1 < len && code.charAt(i + 1) == '/') {
            depth -= 1
            i += 2
          }
          else {
            if (code.charAt(i) == '\n') sb.append('\n')
            i += 1
          }
        }
      }
      else {
        sb.append(c)
        i += 1
      }
    }
    sb.toString
  }

  private def findUnsupported(code: String): Option[String] = {
    execPragmaRegex
      .findFirstMatchIn(code)
      .map(m => s"#${m.group(1)}")
      .orElse {
        val codeWithoutComments = stripComments(code)
        notSupported.find(codeWithoutComments.contains)
      }
  }

  def getThread(vm: VirtualMachine, name: String): ThreadReference =
    vm.allThreads.asScala.find(_.name == name).getOrElse(null)

  def trace(code: String) = {
    if (!traceActive.get()) {
      Utils.runAsync { realTrace(code) }
    }
  }

  def realTrace(code: String): Unit = {
    if (!traceActive.compareAndSet(false, true)) {
      return
    }
    var traceStarted = false
    try {
      stopRequested = false
      currVm = null
      debugger.reset()
      runCtx.onCompileStart()
      verboseTrace = if (System.getProperty("kojo.trace.verbose") == "true") true else false
      traceLevel =
        try { System.getProperty("kojo.trace.level", "1").toInt }
        catch { case t: Throwable => 1 }
      turtles.clear()
      pictures.clear()
      currPicture = None
      evtReqs = Vector[EventRequest]()
      currEvtVec.clear()
      hiddenEventCount = 0
      codeLines = code.linesIterator.toVector

      reportedTraceErrorHeader = false
      val (code0, inclLines, includedChars) =
        try {
          Utils.preProcessInclude(code)
        }
        catch {
          case iae: IllegalArgumentException =>
            reportTraceErrorHeaderIfNeeded()
            runCtx.reportError(s"${Utils.exceptionMessage(iae)}\n")
            runCtx.onCompileError()
            return
        }

      findUnsupported(code0) match {
        case Some(w) =>
          runCtx.reportError(s"Tracing is not supported for scripts that use $w\n")
          runCtx.onCompileError()
          return
        case None =>
      }

      val success = compileExpanded(code0, inclLines, includedChars)
      if (!success) {
        reportTraceErrorHeaderIfNeeded()
        runCtx.onCompileError()
        return
      }

      endNotified.set(false)
      traceListener.onStart()
      traceStarted = true
      if (stopRequested) {
        return
      }

      val vm = launchVM()
      currVm = vm
      if (stopRequested) {
        stop()
        return
      }
      println("Tracing started...")
      val excludes = Array(
        "java.*",
        "javax.*",
        "jdk.internal.*",
        "sun.*",
        "com.sun.*",
        "com.apple.*",
        "edu.umd.cs.piccolo.*",
        "net.kogics.kojo.util.*",
        "org.apache.commons.math.*"
      )

      val evtQueue = vm.eventQueue

      breakable {
        while (true) {
          val evtSet = evtQueue.remove()
          var stepEvtOpt: Option[StepEvent] = None
          var shouldBreak = false
          for (evt <- evtSet.eventIterator.asScala) {
            if (!shouldBreak) {
              evt match {

                case stepEvt: StepEvent =>
                  stepEvtOpt = Some(stepEvt)

                case threadStartEvt: ThreadStartEvent =>
                  val name = threadStartEvt.thread.name
                  if (name.contains("Thread-")) {
                    createMethodRequests(excludes, vm, threadStartEvt.thread)
                  }

                case methodEnterEvt: MethodEntryEvent =>
                  if (!ignoreMethods.contains(methodEnterEvt.method.name)) {
                    currThread = methodEnterEvt.thread
                    try {
                      if (handleMethodEntry(methodEnterEvt)) {
                        shouldBreak = true
                      }
                    }
                    catch {
                      case _: com.sun.jdi.VMDisconnectedException if stopRequested =>
                        shouldBreak = true
                      case t: Throwable =>
                        println(s"[Exception] [Method Enter] ${methodEnterEvt.method.name} -- ${t.getMessage}")
                    }
                  }

                case methodExitEvt: MethodExitEvent =>
                  if (!ignoreMethods.contains(methodExitEvt.method.name)) {
                    currThread = methodExitEvt.thread
                    try {
                      handleMethodExit(methodExitEvt)
                    }
                    catch {
                      case _: com.sun.jdi.VMDisconnectedException if stopRequested =>
                        shouldBreak = true
                      case t: Throwable =>
                        println(s"[Exception] [Method Exit] ${methodExitEvt.method.name} -- ${t.getMessage}")
                    }
                  }

                case classPrepare: ClassPrepareEvent =>
                  if (classPrepare.referenceType.name == "Wrapper$") {
                    classPrepare.request.disable()
                    createBreakpointRequest(classPrepare.referenceType, vm, currThread)
                  }

                case bkpt: BreakpointEvent =>
                  bkpt.request.disable()
                  createMethodRequests(excludes, vm, currThread)
                  createExceptionRequest(excludes, vm)
                //                watchThreadStarts()

                case ee: ExceptionEvent =>
                  println(s"Exception in Target: ${ee.exception} at ${ee.location}")

                case vmDcEvt: VMDisconnectEvent =>
                  vmRunning = false
                  currVm = null
                  println("#")
                  shouldBreak = true

                case vmStartEvt: VMStartEvent =>
                  vmRunning = true
                  print(">")
                  currThread = vmStartEvt.thread
                  createClassPrepareRequest(excludes, vm)

                case vmDeathEvt: VMDeathEvent =>
                  vmRunning = false
                  print("<")

                case ue @ _ =>
                  println(s"Unhandled trace event: $ue")
              }
            }
          }
          if (!shouldBreak && !stopRequested) {
            stepEvtOpt.foreach { stepEvt =>
              currThread = stepEvt.thread
              try {
                if (debugger.onStepEvent(stepEvt)) {
                  shouldBreak = true
                }
              }
              catch {
                case _: com.sun.jdi.VMDisconnectedException if stopRequested =>
                  shouldBreak = true
                case t: Throwable =>
                  println(s"[Exception] [Step] -- ${t.getMessage}")
              }
            }
          }
          if (shouldBreak || stopRequested) {
            break()
          }
          evtSet.resume()
        }
      }
    }
    catch {
      case _: com.sun.jdi.VMDisconnectedException if stopRequested =>
        vmRunning = false
      case t: Throwable =>
        if (!traceStarted) {
          Log.log(Level.SEVERE, "Tracing Compiler Problem", t)
          runCtx.onInternalCompilerError()
        }
        else {
          System.err.println(s"[Problem] -- ${t.getMessage}")
          vmRunning = false
          stop()
        }
    }
    finally {
      currVm = null
      traceActive.set(false)
      if (traceStarted) {
        notifyEndOnce()
      }
    }
  }

  def printFrameVarInfo(stkfrm: StackFrame): Unit = {
    try {
      println(s"Visible Vars: ${stkfrm.visibleVariables}")
      println(s"Argument Values: ${stkfrm.getArgumentValues}")
    }
    catch {
      case t: Throwable =>
    }
  }

  def getCurrentMethodEvent: Option[MethodEvent] = currEvtVec.get(currThread.name)

  def updateCurrentMethodEvent(oNewEvt: Option[MethodEvent]) = oNewEvt match {
    case Some(newEvt) =>
      currEvtVec(currThread.name) = newEvt
    case None =>
      currEvtVec.remove(currThread.name)
  }

  def handleHiddenEvent(me: MethodEvent, enter: Boolean): Unit = {
    if (verboseTrace) {
      handleOutputEvent(me, enter, "[> Method Enter]", "[< Method Exit]")
    }
    else {
      //      hiddenEventCount += 1
      //      if (hiddenEventCount % 30 == 0) {
      //        print(".")
      //        if (hiddenEventCount % (30 * 30) == 0) {
      //          print("\n")
      //        }
      //      }
    }
  }

  def handleOutputEvent(me: MethodEvent, enter: Boolean, enterTag: String, exitTag: String): Unit = {
    val prefix = s"${"  " * me.level}<${me.level}> ${if (enter) enterTag else exitTag}"
    print(s"$prefix ${me.rawName}${me.pargs}")
    if (!enter) {
      print(s": ${me.pret}")
    }
    println(s" in ${me.declaringType}")
  }

  def handleOutputUiEvent(me: MethodEvent, enter: Boolean): Unit = {
    if (verboseTrace) {
      handleOutputEvent(me, enter, "[> UI Method Enter]", "[< UI Method Exit]")
    }
  }

  private def withEventsDisabled[T](fn: => T): T = {
    evtReqs.foreach(_.disable)
    val suspendedStep = debugger.suspendStepRequest(currThread)
    try {
      fn
    }
    finally {
      if (suspendedStep) {
        debugger.resumeStepRequest(currThread)
      }
      evtReqs.foreach(_.enable)
    }
  }

  def targetToString(frameVal: Value): String = {
    if (frameVal == null) {
      return "null"
    }

    if (
      frameVal.isInstanceOf[ObjectReference] &&
      !frameVal.isInstanceOf[StringReference] &&
      !frameVal.isInstanceOf[ArrayReference]
    ) {
      val objRef = frameVal.asInstanceOf[ObjectReference]
      objRef.referenceType.methodsByName("toString").asScala.find(_.argumentTypeNames.isEmpty) match {
        case None => frameVal.toString
        case Some(mthd) =>
          withEventsDisabled {
            try {
              //        println(s"Invoking toString for $frameVal")
              val rtrndValue =
                objRef.invokeMethod(currThread, mthd, new java.util.ArrayList, ObjectReference.INVOKE_SINGLE_THREADED)
              //        println(s"toString done: $rtrndValue")
              if (rtrndValue == null) "null" else rtrndValue.asInstanceOf[StringReference].value()
            }
            catch {
              case inv: InvocationException =>
                println(s"error0 in invokeMethod: ${inv.exception}")
                frameVal.toString
              case inv: Throwable =>
                println(s"error in invokeMethod for $mthd: ${inv.getMessage}")
                frameVal.toString
            }
          }
      }
    }
    else {
      frameVal.toString
    }
  }

  def localToString(frameVal: Value) = String.valueOf(frameVal)

  def desugar(name0: String, methodObjectType: String) = {
    val name = name0.replace("$minus$greater", "->").replace("$times", "*").replace("_$eq", "")
    val dindex = name.indexOf('$')
    val ret = if (dindex == -1) {
      name
    }
    else {
      val ret = name.substring(0, dindex)
      if (ret.length == 0) name else ret
    }
    if (ret == "apply")
      methodObjectType.substring(methodObjectType.lastIndexOf(".") + 1).replace("$", "")
    else
      ret
  }

  def traceLevelEntry(name: String, callerLineNum: Int): Boolean = {
    (traceLevel > 2 ||
      (traceLevel == 2 &&
        name != "<init>" &&
        !name.startsWith("box") &&
        !name.startsWith("unbox") &&
        !name.startsWith("wrap"))) &&
    (callerLineNum > 0 &&
      callerLineNum <= codeLines.size)
  }

  private def isLibraryConstantGetter(method: com.sun.jdi.Method): Boolean = {
    if (traceLevel > 1 || method.returnTypeName == "void" || !method.argumentTypeNames.isEmpty) {
      return false
    }
    val declType = method.declaringType
    val declName = declType.name
    if (declName.startsWith("Wrapper")) {
      return false
    }
    val isConstantHolder =
      declName.endsWith("$") || declName.startsWith("net.kogics.kojo.lite.trace.TracingBuiltins$")
    if (!isConstantHolder) {
      return false
    }
    val rawName = method.name
    declType.fieldByName(rawName) != null && declType.methodsByName(rawName + "_$eq").isEmpty
  }

  def handleMethodEntry(methodEnterEvt: MethodEntryEvent): Boolean = {

    def methodArgs(value: Value => String): collection.Seq[String] = try {
      val args = methodEnterEvt.method.arguments.asScala
      if (args.nonEmpty) {
        val initialFrame = methodEnterEvt.thread.frame(0)
        if (initialFrame.location.method != methodEnterEvt.method) {
          Seq()
        }
        else {
          args.map { n =>
            val frame = methodEnterEvt.thread.frame(0)
            val frameVal = frame.getValue(n)
            s"${n.name} = ${value(frameVal)}"
          }
        }
      }
      else {
        Seq()
      }
    }
    catch {
      case e: AbsentInformationException => Seq("AbsentInformationException")
    }

    val stkfrm = currThread.frame(0)
    def freshStkfrm = currThread.frame(0)
    val methodObject = stkfrm.thisObject
    val methodObjectType = if (methodObject != null) methodObject.referenceType.name else ""

    val methodName = desugar(methodEnterEvt.method.name, methodObjectType)
    val srcName =
      try { methodEnterEvt.location.sourceName }
      catch { case e: Throwable => "N/A" }
    val callerSrcName =
      try { currThread.frame(1).location.sourceName }
      catch { case _: Throwable => "N/A" }
    val lOffset = if (srcName == "scripteditor") lineNumOffset else 0
    val clOffset = if (callerSrcName == "scripteditor") lineNumOffset else 0
    val lineNum = methodEnterEvt.location.lineNumber - lOffset
    val callerLineNum =
      try { currThread.frame(1).location.lineNumber - clOffset }
      catch { case _: Throwable => -1 }
    val callerLine =
      if (callerSrcName == "scripteditor")
        try { codeLines(callerLineNum - 1) }
        catch { case _: Throwable => "N/A" }
      else
        ""
    val srcLine =
      if (srcName == "scripteditor")
        try { codeLines(lineNum - 1) }
        catch { case _: Throwable => "N/A" }
      else
        ""
    val localArgs =
      try { methodEnterEvt.method.arguments.asScala.toList }
      catch { case e: AbsentInformationException => List[LocalVariable]() }

    val isCommand = methodEnterEvt.method.returnTypeName == "void"
    def isTurtleCommand = isCommand && methodObjectType.contains("TracingTurtle")
    def isCanvasCommand = isCommand && methodObjectType.contains("TracingTSCanvas")
    def isBuiltinsCommand = isCommand && methodObjectType.endsWith("TracingBuiltins$")
    def isPicturePackageMethod = methodObjectType contains "net.kogics.kojo.picture."
    def isPictureMethod = methodObjectType == "net.kogics.kojo.picture.Pic"
    def isPictureDraw = methodName == "draw" && isPicturePackageMethod && methodEnterEvt.method.signature == "()V"

    val newEvt = new MethodEvent()
    val mthdEvent = getCurrentMethodEvent
    newEvt.methodName = methodName
    newEvt.rawName = methodEnterEvt.method.name
    newEvt.entryLineNum = lineNum
    newEvt.setParent(mthdEvent)
    newEvt.sourceName = srcName
    newEvt.callerSourceName = callerSrcName
    newEvt.srcLine = srcLine
    newEvt.callerLine = callerLine
    newEvt.callerLineNum = callerLineNum
    newEvt.targetType = methodObjectType
    newEvt.declaringType = methodEnterEvt.method.declaringType.name
    newEvt.returnType = methodEnterEvt.method.returnTypeName

    var shouldDebugPause = false
    var breakpointMsg: Option[String] = None

    try {
      if (isTurtleCommand) {
        runTurtleCommand(methodName, stkfrm, localArgs, newEvt)
      }
      else if (isCanvasCommand) {
        runCanvasCommand(methodName, freshStkfrm, localArgs)
      }
      else if (isBuiltinsCommand) {
        runBuiltinsCommand(methodName, stkfrm, localArgs)
      }
      else if (isPictureDraw) {
        val caller = methodObject.uniqueID
        currPicture = pictures.get(caller)
      }
      //    else if (isPicturePackageMethod) {
      //      runPictureMethod(methodName, methodEnterEvt.method.signature, methodObject, methodObjectType, stkfrm, localArgs)
      //    }
      newEvt.picture = currPicture

      if (
        (!isLibraryConstantGetter(methodEnterEvt.method) &&
          callerSrcName == "scripteditor" &&
          (callerLine.contains(methodName) || traceLevelEntry(methodName, callerLineNum))) ||
        isPictureDraw
      ) {
        newEvt.args = methodArgs(targetToString)
        newEvt.targetObject = targetToString(methodObject)
        newEvt.visible = true
        traceListener.onMethodEnter(newEvt)
        handleOutputUiEvent(newEvt, true)
        if (isBuiltinsCommand && methodName == "breakpoint" && callerSrcName == "scripteditor") {
          shouldDebugPause = true
          breakpointMsg = localArgs.headOption.map { arg =>
            anyToString(freshStkfrm.getValue(arg))
          }
        }
      }
      else {
        if (verboseTrace) {
          newEvt.args = methodArgs(localToString)
        }
        handleHiddenEvent(newEvt, true)
      }
    }
    finally {
      updateCurrentMethodEvent(Some(newEvt))
    }

    if (shouldDebugPause) {
      debugger.onBreakpoint(currThread, callerLineNum, breakpointMsg)
    }
    else {
      debugger.onMethodEntry(currThread, methodEnterEvt.location)
    }
  }

  def handleMethodExit(methodExitEvt: MethodExitEvent): Unit = {
    val stkfrm = currThread.frame(0)
    val methodObject = stkfrm.thisObject
    val methodObjectType = if (methodObject != null) methodObject.referenceType.name else ""

    val methodName = desugar(methodExitEvt.method.name, methodObjectType)
    val localArgs =
      try { methodExitEvt.method.arguments.asScala.toList }
      catch { case e: AbsentInformationException => List[LocalVariable]() }
    val retVal = methodExitEvt.returnValue

    val mthdEvent = getCurrentMethodEvent
    try {
      handleMethodReturn(
        methodName,
        methodExitEvt.method.declaringType.name,
        methodExitEvt.method.signature,
        stkfrm,
        localArgs,
        retVal
      )

      mthdEvent.foreach { ce =>
        val lOffset = if (ce.sourceName == "scripteditor") lineNumOffset else 0
        val lineNum = methodExitEvt.location.lineNumber - lOffset
        val retValStr = localToString(retVal)
        ce.exitLineNum = lineNum

        if (
          ce.visible &&
          ce.callerSourceName == "scripteditor" &&
          (ce.callerLine.contains(methodName) || traceLevelEntry(methodName, ce.callerLineNum)) &&
          (ce.returnType != "void" || ce.hasVisibleSubcall)
        ) {
          ce.returnVal = targetToString(retVal)
          traceListener.onMethodExit(ce)
          handleOutputUiEvent(ce, false)
        }
        else {
          ce.returnVal = retValStr
          handleHiddenEvent(ce, false)
        }
      }
    }
    finally {
      mthdEvent.foreach { ce =>
        updateCurrentMethodEvent(ce.parent)
      }
    }
  }

  var currPicture: Option[Picture] = None

  def runPictureMethod(
      name: String,
      signature: String,
      methodObject: ObjectReference,
      methodObjectType: String,
      stkfrm: StackFrame,
      localArgs: List[LocalVariable]
  ): Unit = {
    if (currPicture.isDefined) {
      return
    }
    println(s"RunPictureMethod: $methodObjectType::${name}${signature}")

    val caller = methodObject.uniqueID
    name match {
      case "translate" if signature.endsWith("CorePicOps;") =>
        val tx = stkfrm.getValue(localArgs(0)).toString.toDouble
        val ty = stkfrm.getValue(localArgs(1)).toString.toDouble
        pictures(caller).translate(tx, ty)
      case "rotate" if signature.endsWith("CorePicOps;") =>
        val angle = stkfrm.getValue(localArgs(0)).toString.toDouble
        pictures(caller).rotate(angle)
      case "scale" if signature.endsWith("CorePicOps;") =>
        val fx = stkfrm.getValue(localArgs(0)).toString.toDouble
        val fy =
          if (localArgs.length == 2)
            stkfrm.getValue(localArgs(1)).toString.toDouble
          else fx
        pictures(caller).scale(fx, fy)
      case m @ _ =>
      //        println(s"**TODO** - Unimplemented Picture method - $m")
    }
  }

  def runBuiltinsCommand(name: String, stkfrm: StackFrame, localArgs: List[LocalVariable]): Unit = {
    import builtins.TSCanvas
    import builtins.kojoCtx
    name match {
      case "setBackground" =>
        colorValueOption(stkfrm.getValue(localArgs(0))).foreach { c =>
          TSCanvas.tCanvas.setCanvasBackground(c)
        }
      case "print" =>
        val toPrint = anyToString(stkfrm.getValue(localArgs(0)))
        builtins.print(toPrint)
      case "showScriptInOutput" =>
        kojoCtx.showScriptInOutput()
      case "hideScriptInOutput" =>
        kojoCtx.hideScriptInOutput()
      case c @ _ =>
      //        println(s"**TODO** - Unimplemented Builtins command - $c")
    }
  }

  def runCanvasCommand(name: String, stkfrm: => StackFrame, localArgs: List[LocalVariable]): Unit = {
    import builtins.TSCanvas
    name match {
      case "clear" =>
        TSCanvas.clear()
      case "cleari" =>
        TSCanvas.cleari()
      case "axesOn" =>
        TSCanvas.axesOn()
      case "axesOff" =>
        TSCanvas.axesOff()
      case "gridOn" =>
        TSCanvas.gridOn()
      case "gridOff" =>
        TSCanvas.gridOff()
      case "zoom" =>
        if (localArgs.length == 1) {
          val factor = stkfrm.getValue(localArgs(0)).toString.toDouble
          TSCanvas.zoom(factor)
        }
        else if (localArgs.length == 3) {
          val (factor, cx, cy) = (
            stkfrm.getValue(localArgs(0)).toString.toDouble,
            stkfrm.getValue(localArgs(1)).toString.toDouble,
            stkfrm.getValue(localArgs(2)).toString.toDouble
          )
          TSCanvas.zoom(factor, cx, cy)
        }
      case "setBackgroundH" =>
        for {
          c1 <- colorValueOption(stkfrm.getValue(localArgs(0)))
          c2 <- colorValueOption(stkfrm.getValue(localArgs(1)))
        } TSCanvas.setBackgroundH(c1, c2)
      case "setBackgroundV" =>
        for {
          c1 <- colorValueOption(stkfrm.getValue(localArgs(0)))
          c2 <- colorValueOption(stkfrm.getValue(localArgs(1)))
        } TSCanvas.setBackgroundV(c1, c2)
      case c @ _ =>
      //        println(s"**TODO** - Unimplemented Canvas command - $c")
    }
  }

  def runTurtleCommand(name: String, stkfrm: StackFrame, localArgs: List[LocalVariable], me: MethodEvent): Unit = {
    val caller = stkfrm.thisObject.uniqueID
    val turtle =
      if (currPicture.isDefined)
        currPicture.get.asInstanceOf[Pic].t
      else
        turtles.getOrElse(caller, builtins.TSCanvas.turtle0)
    val createdTurtle = turtles.contains(caller)

    def traceForward(me2: MethodEvent, step: Double): Unit = {
      turtle.forward(step)
      val line = turtle.lastLine
      if (line.isDefined) {
        me2.turtlePoints = line
      }
      else {
        me2.turtleHop = turtle.lastHop
      }
    }

    def traceMoveTo(me2: MethodEvent, x: Double, y: Double): Unit = {
      val t2 = turtle.asInstanceOf[net.kogics.kojo.turtle.Turtle]
      val d = Utils.runInSwingThreadAndWait {
        val newTheta = t2.towardsHelper(x, y)
        t2.changeHeading(newTheta)
        t2.distanceTo(x, y)
      }
      traceForward(me2, d)
    }

    def traceArc2(r: Double, a: Double): Unit = {
      if (a == 0) {
        return
      }

      def x(t: Double) = r * math.cos(t.toRadians)
      def y(t: Double) = r * math.sin(t.toRadians)
      def makeArc(): Unit = {
        val head = turtle.heading
        if (r != 0) {
          val pos = turtle.position
          var currAngle = 0.0
          val trans = new AffineTransform()
          trans.translate(pos.x, pos.y)
          trans.rotate((head - 90).toRadians)
          trans.translate(-r, 0)
          val step = if (a > 0) 1 else -1
          val pt = new Point2D.Double(0, 0)
          val aabs = a.abs
          val aabsFloor = aabs.floor
          while (currAngle.abs < aabsFloor) {
            currAngle += step
            pt.setLocation(x(currAngle), y(currAngle))
            trans.transform(pt, pt)
            val falseMe = new MethodEvent()
            falseMe.setParent(Some(me))
            traceMoveTo(falseMe, pt.x, pt.y)
          }
          if (a.floor != a) {
            currAngle += (aabs - aabs.floor) * step
            pt.setLocation(x(currAngle), y(currAngle))
            trans.transform(pt, pt)
            val falseMe = new MethodEvent()
            falseMe.setParent(Some(me))
            traceMoveTo(falseMe, pt.x, pt.y)
          }
        }
        if (a > 0) {
          turtle.setHeading(head + a)
        }
        else {
          turtle.setHeading(head + 180 + a)
        }
      }

      if (turtle.animationDelay < 11) Utils.runInSwingThreadAndWait {
        makeArc()
      }
      else {
        makeArc()
      }
    }

    name match {
      case "clear" =>
        turtle.clear()
      case "invisible" =>
        turtle.invisible()
      case "visible" =>
        turtle.visible()
      case "forward" =>
        if (localArgs.length == 1) {
          val step = stkfrm.getValue(localArgs(0)).toString.toDouble
          traceForward(me, step)
        }
      case "turn" =>
        if (localArgs.length == 1) {
          val angle = stkfrm.getValue(localArgs(0)).toString.toDouble
          turtle.turn(angle)
          me.turtleTurn = turtle.lastTurn.map { case (pos, oldTheta, newTheta) =>
            TraceTurn(pos, oldTheta, newTheta, angle)
          }
        }
      case "towards" =>
        if (localArgs.length == 2) {
          val x = stkfrm.getValue(localArgs(0)).asInstanceOf[DoubleValue].value
          val y = stkfrm.getValue(localArgs(1)).asInstanceOf[DoubleValue].value
          turtle.towards(x, y)
          me.turtleTurn = turtle.lastTurn.map { case (pos, oldTheta, newTheta) =>
            TraceTurn(pos, oldTheta, newTheta, TraceTurn.normalizedDeltaDeg(oldTheta, newTheta))
          }
        }
      case "jumpTo" =>
        if (localArgs.length == 2) {
          val (x, y) =
            (stkfrm.getValue(localArgs(0)).toString.toDouble, stkfrm.getValue(localArgs(1)).toString.toDouble)
          turtle.jumpTo(x, y)
        }
      case "setCostume" =>
        val costume = stringValue(stkfrm.getValue(localArgs(0)))
        turtle.setCostume(costume)
      case "nextCostume" =>
        turtle.nextCostume()
      case "setCostumes" =>
        val arg0 = stkfrm.getValue(localArgs(0)).asInstanceOf[ObjectReference]
        if (arg0 != null && arg0.toString.contains("Vector")) {
          var costumes = Vector[String]()
          val head = arg0.referenceType.methodsByName("head").get(0)
          val tail = arg0.referenceType.methodsByName("tail").get(0)
          var arg = arg0
          var done = false

          while (!done) {
            withEventsDisabled {
              try {
                val headValue =
                  arg.invokeMethod(currThread, head, new java.util.ArrayList, ObjectReference.INVOKE_SINGLE_THREADED)
                val tailValue =
                  arg.invokeMethod(currThread, tail, new java.util.ArrayList, ObjectReference.INVOKE_SINGLE_THREADED)
                val costume = headValue.asInstanceOf[StringReference].value
                arg = tailValue.asInstanceOf[ObjectReference]
                costumes = costumes :+ costume
              }
              catch {
                case inv: InvocationException =>
                  done = true
                  turtle.setCostumes(costumes)
              }
            }
          }
        }
      case "setPenColor" =>
        val arg = stkfrm.getValue(localArgs(0))
        if (arg == null) turtle.setPenColor(null)
        else colorValueOption(arg).foreach(turtle.setPenColor)
      case "setFillColor" =>
        val arg = stkfrm.getValue(localArgs(0))
        if (arg == null) turtle.setFillColor(null)
        else colorValueOption(arg).foreach(turtle.setFillColor)
      case "setAnimationDelay" =>
        val step = stkfrm.getValue(localArgs(0)).toString.toLong
        turtle.setAnimationDelay(step)
      case "setPenThickness" =>
        val thickness = stkfrm.getValue(localArgs(0)).toString.toDouble
        turtle.setPenThickness(thickness)
      case "penUp" =>
        turtle.penUp()
      case "penDown" =>
        turtle.penDown()
      case "savePosHe" =>
        turtle.savePosHe()
      case "restorePosHe" =>
        turtle.restorePosHe()
      case "newTurtle" =>
      // handled on the exit event
      case "changePosition" =>
        val (x, y) = (stkfrm.getValue(localArgs(0)).toString.toDouble, stkfrm.getValue(localArgs(1)).toString.toDouble)
        turtle.changePosition(x, y)
      case "scaleCostume" =>
        val a = stkfrm.getValue(localArgs(0)).toString.toDouble
        turtle.scaleCostume(a)
      case "saveStyle" =>
        turtle.saveStyle()
      case "restoreStyle" =>
        turtle.restoreStyle()
      case "remove" =>
        turtle.remove()
      case "beamsOn" =>
        turtle.beamsOn()
      case "beamsOff" =>
        turtle.beamsOff()
      case "setPenFontSize" =>
        val n = stkfrm.getValue(localArgs(0)).toString.toInt
        turtle.setPenFontSize(n)
      case "setPenFont" =>
        val font = fontValue(stkfrm.getValue(localArgs(0)))
        turtle.setPenFont(font)
      case "write" =>
        val arg = stkfrm.getValue(localArgs(0))
        if (arg.isInstanceOf[StringReference]) {
          val text = stringValue(arg)
          turtle.write(text)
        }
      case "arc2" =>
        val (r, a) = (stkfrm.getValue(localArgs(0)).toString.toDouble, stkfrm.getValue(localArgs(1)).toString.toDouble)
        traceArc2(r, a)
      case c @ _ =>
      //        println(s"**TODO** - Unimplemented Turtle command - $c")
    }
  }

  def targetList(list: ObjectReference): List[ObjectReference] = {
    if (list == null || list.referenceType.name == "scala.collection.immutable.Nil$") {
      return Nil
    }
    val listFields = list.referenceType.fields.asScala
    val hdf = listFields.find(_.name.endsWith("head")).get
    val tlf = listFields.find(f => f.name.endsWith("next") || f.name.endsWith("tl")).get
    val lpics = new ArrayBuffer[ObjectReference]
    var curr = list
    while (curr != null && curr.referenceType.name != "scala.collection.immutable.Nil$") {
      lpics += curr.getValue(hdf).asInstanceOf[ObjectReference]
      curr = curr.getValue(tlf).asInstanceOf[ObjectReference]
    }
    lpics.toList
  }

  def handleMethodReturn(
      name: String,
      declaringType: String,
      signature: String,
      stkfrm: StackFrame,
      localArgs: List[LocalVariable],
      retVal: Value
  ): Unit = {
    name match {
      case "newTurtle" =>
        import builtins.TSCanvas
        if (localArgs.length == 3) {
          val (x, y, costume) = (
            stkfrm.getValue(localArgs(0)).toString.toDouble,
            stkfrm.getValue(localArgs(1)).toString.toDouble,
            stringValue(stkfrm.getValue(localArgs(2)))
          )
          val newTurtle = TSCanvas.newTurtle(x, y, costume)
          val ref = retVal.asInstanceOf[ObjectReference].uniqueID
          turtles(ref) = newTurtle
        }

      case "<init>" =>
        import builtins.TSCanvas
        val caller = stkfrm.thisObject.uniqueID
        declaringType match {
          case "net.kogics.kojo.picture.Pic" =>
            val newPic = picture.Pic { t => }(TSCanvas.tCanvas)
            pictures(caller) = newPic
          case "net.kogics.kojo.picture.Scale" =>
            if (localArgs.length == 2) {
              val factor = stkfrm.getValue(localArgs(0)).toString.toDouble
              val pic = stkfrm.getValue(localArgs(1)).asInstanceOf[ObjectReference].uniqueID
              pictures.get(pic).foreach { p =>
                pictures(caller) = picture.Scale(factor)(p)
              }
            }
          case "net.kogics.kojo.picture.Rot" =>
            if (localArgs.length == 2) {
              val angle = stkfrm.getValue(localArgs(0)).toString.toDouble
              val pic = stkfrm.getValue(localArgs(1)).asInstanceOf[ObjectReference].uniqueID
              pictures.get(pic).foreach { p =>
                pictures(caller) = picture.Rot(angle)(p)
              }
            }
          case "net.kogics.kojo.picture.Trans" =>
            if (localArgs.length == 3) {
              val x = stkfrm.getValue(localArgs(0)).toString.toDouble
              val y = stkfrm.getValue(localArgs(1)).toString.toDouble
              val pic = stkfrm.getValue(localArgs(2)).asInstanceOf[ObjectReference].uniqueID
              pictures.get(pic).foreach { p =>
                pictures(caller) = picture.Trans(x, y)(p)
              }
            }
          case "net.kogics.kojo.picture.GPics" =>
            val pics = stkfrm.getValue(localArgs(0)).asInstanceOf[ObjectReference]
            val picVals = targetList(pics)
            val resolved = picVals.flatMap(pr => pictures.get(pr.uniqueID))
            if (resolved.size == picVals.size && resolved.nonEmpty) {
              pictures(caller) = picture.GPics(resolved)
            }

          case "net.kogics.kojo.picture.HPics" =>
            val pics = stkfrm.getValue(localArgs(0)).asInstanceOf[ObjectReference]
            val picVals = targetList(pics)
            val resolved = picVals.flatMap(pr => pictures.get(pr.uniqueID))
            if (resolved.size == picVals.size && resolved.nonEmpty) {
              pictures(caller) = picture.HPics(resolved)
            }

          case "net.kogics.kojo.picture.VPics" =>
            val pics = stkfrm.getValue(localArgs(0)).asInstanceOf[ObjectReference]
            val picVals = targetList(pics)
            val resolved = picVals.flatMap(pr => pictures.get(pr.uniqueID))
            if (resolved.size == picVals.size && resolved.nonEmpty) {
              pictures(caller) = picture.VPics(resolved)
            }

          case _ =>
        }

      case "draw" if signature == "()V" =>
        val mthdEvent = getCurrentMethodEvent
        var parentPicture = false
        if (mthdEvent.isDefined) {
          if (mthdEvent.get.parent.isDefined) {
            if (mthdEvent.get.parent.get.picture.isDefined) {
              currPicture = mthdEvent.get.parent.get.picture
              parentPicture = true
            }
          }
        }

        if (!parentPicture && currPicture.isDefined) {
          currPicture.get.draw()
          currPicture = None
        }

      case _ =>
    }
  }

  def fontValue(arg: Value): Font = {
    if (arg == null) {
      return null
    }
    val fontVal = arg.asInstanceOf[ObjectReference]

    withEventsDisabled {
      val nameMthd = fontVal.referenceType.methodsByName("getFontName").get(0)
      val nameValue =
        fontVal.invokeMethod(currThread, nameMthd, new java.util.ArrayList, ObjectReference.INVOKE_SINGLE_THREADED)
      val name = nameValue.asInstanceOf[StringReference].value

      val styleMthd = fontVal.referenceType.methodsByName("getStyle").get(0)
      val styleValue =
        fontVal.invokeMethod(currThread, styleMthd, new java.util.ArrayList, ObjectReference.INVOKE_SINGLE_THREADED)
      val style = styleValue.asInstanceOf[IntegerValue].value

      val sizeMthd = fontVal.referenceType.methodsByName("getSize").get(0)
      val sizeValue =
        fontVal.invokeMethod(currThread, sizeMthd, new java.util.ArrayList, ObjectReference.INVOKE_SINGLE_THREADED)
      val size = sizeValue.asInstanceOf[IntegerValue].value

      new Font(name, style, size)
    }
  }

  def colorValueOption(arg: Value): Option[Color] = {
    if (arg == null || !arg.isInstanceOf[ObjectReference]) {
      return None
    }
    val colorVal = arg.asInstanceOf[ObjectReference]
    val refType = colorVal.referenceType
    def noArgMethod(name: String) = refType.methodsByName(name).asScala.find(_.argumentTypeNames.isEmpty)
    for {
      redMthd <- noArgMethod("getRed")
      greenMthd <- noArgMethod("getGreen")
      blueMthd <- noArgMethod("getBlue")
      alphaMthd <- noArgMethod("getAlpha")
    } yield withEventsDisabled {
      def invokeInt(mthd: com.sun.jdi.Method): Int =
        colorVal
          .invokeMethod(currThread, mthd, new java.util.ArrayList, ObjectReference.INVOKE_SINGLE_THREADED)
          .asInstanceOf[IntegerValue]
          .value
      new Color(invokeInt(redMthd), invokeInt(greenMthd), invokeInt(blueMthd), invokeInt(alphaMthd))
    }
  }

  def colorValue(arg: Value): Color = colorValueOption(arg).orNull

  def anyToString(arg: Value): String = arg match {
    case sr: StringReference => sr.value
    case other               => targetToString(other)
  }

  def stringValue(arg: Value): String = {
    arg.asInstanceOf[StringReference].value
  }

  def watchThreadStarts(): Unit = {
    val evtReqMgr = currThread.virtualMachine.eventRequestManager

    val thrdStartVal = evtReqMgr.createThreadStartRequest
    thrdStartVal.setSuspendPolicy(EventRequest.SUSPEND_ALL)
    // thrdStartVal.addThreadFilter(mainThread)
    thrdStartVal.enable()
    evtReqs = evtReqs :+ thrdStartVal
  }

  def createMethodRequests(excludes: Array[String], vm: VirtualMachine, thread: ThreadReference): Unit = {
    val evtReqMgr = vm.eventRequestManager

    val mthdEnterVal = evtReqMgr.createMethodEntryRequest
    excludes.foreach { mthdEnterVal.addClassExclusionFilter(_) }
    mthdEnterVal.addThreadFilter(thread)
    mthdEnterVal.setSuspendPolicy(EventRequest.SUSPEND_ALL)
    mthdEnterVal.enable()
    evtReqs = evtReqs :+ mthdEnterVal

    val mthdExitVal = evtReqMgr.createMethodExitRequest
    excludes.foreach { mthdExitVal.addClassExclusionFilter(_) }
    mthdExitVal.addThreadFilter(thread)
    mthdExitVal.setSuspendPolicy(EventRequest.SUSPEND_ALL)
    mthdExitVal.enable()
    evtReqs = evtReqs :+ mthdExitVal
  }

  def createExceptionRequest(excludes: Array[String], vm: VirtualMachine): Unit = {
    val evtReqMgr = vm.eventRequestManager
    val exceptionRequest = evtReqMgr.createExceptionRequest(null, true, true)
    excludes.foreach { exceptionRequest.addClassExclusionFilter(_) }
    exceptionRequest.setSuspendPolicy(EventRequest.SUSPEND_ALL)
    exceptionRequest.enable()
    evtReqs = evtReqs :+ exceptionRequest
  }

  def createClassPrepareRequest(excludes: Array[String], vm: VirtualMachine): Unit = {
    val evtReqMgr = vm.eventRequestManager
    val request = evtReqMgr.createClassPrepareRequest
    excludes.foreach { request.addClassExclusionFilter(_) }
    request.setSuspendPolicy(EventRequest.SUSPEND_ALL)
    request.enable()
  }

  def createBreakpointRequest(wrapperType: ReferenceType, vm: VirtualMachine, thread: ThreadReference): Unit = {
    val evtReqMgr = vm.eventRequestManager
    val realMain = wrapperType.methodsByName("_main").get(0)
    val request = evtReqMgr.createBreakpointRequest(realMain.location)
    request.addThreadFilter(thread)
    request.setSuspendPolicy(EventRequest.SUSPEND_ALL)
    request.enable()
  }
}
