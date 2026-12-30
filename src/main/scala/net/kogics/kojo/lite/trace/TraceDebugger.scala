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
package net.kogics.kojo
package lite
package trace

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean

import scala.jdk.CollectionConverters._

import com.sun.jdi.AbsentInformationException
import com.sun.jdi.ArrayReference
import com.sun.jdi.Location
import com.sun.jdi.ObjectReference
import com.sun.jdi.StackFrame
import com.sun.jdi.StringReference
import com.sun.jdi.ThreadReference
import com.sun.jdi.Value
import com.sun.jdi.event.StepEvent
import com.sun.jdi.request.EventRequest
import com.sun.jdi.request.StepRequest

sealed trait DebugCommand
object DebugCommand {
  case object StepOver extends DebugCommand
  case object StepInto extends DebugCommand
  case object StepOut extends DebugCommand
  case object Continue extends DebugCommand
  case object RunToEnd extends DebugCommand
  case object Stop extends DebugCommand
}

case class DebugVar(name: String, value: String, scope: String)

case class DebugSnapshot(
    lineNum: Int,
    message: Option[String],
    vars: Vector[DebugVar],
    callStack: Vector[String]
)

class TraceDebugger(tracing: Tracing, traceListener: TraceListener) {
  private case class PendingStep(
      command: DebugCommand,
      startLine: Int,
      startDepth: Int,
      startMethod: String,
      leftStartFrame: Boolean,
      stopOnScriptEntry: Boolean
  )

  private val commandQueue = new LinkedBlockingQueue[DebugCommand]()
  @volatile private var ignoreBreakpoints = false
  @volatile private var stopped = false
  @volatile private var activeStepRequest: StepRequest = _
  private var pendingStep: Option[PendingStep] = None
  private var skipNextBreakpoint: Option[(Int, Int)] = None

  private val TrailingIndexPattern = """^([^$]+)\$\d+$""".r
  private val ExactIgnoredNames = Set("this", "$outer", "MODULE$", "serialVersionUID", "_sq", "builtins")
  private val IgnoredPrefixes = Vector("bitmap$", "evidence$", "eta$", "$anon", "$this", "arg$")
  private val SyntheticScriptMethods = Set("entry", "$init$")

  def reset(): Unit = {
    commandQueue.clear()
    ignoreBreakpoints = false
    stopped = false
    activeStepRequest = null
    pendingStep = None
    skipNextBreakpoint = None
  }

  def stop(): Unit = {
    stopped = true
    commandQueue.offer(DebugCommand.Stop)
  }

  private[trace] def suspendStepRequest(thread: ThreadReference): Boolean = {
    if (activeStepRequest != null && thread != null) {
      deleteActiveStepRequest(thread)
      true
    }
    else {
      false
    }
  }

  private[trace] def resumeStepRequest(thread: ThreadReference): Unit = {
    if (stopped || thread == null) {
      return
    }
    pendingStep.foreach { step =>
      val currDepth =
        try { thread.frameCount() }
        catch { case _: Throwable => return }
      val jdiDepth = step.command match {
        case DebugCommand.StepOut => StepRequest.STEP_OUT
        case DebugCommand.StepOver | DebugCommand.StepInto =>
          if (currDepth > step.startDepth) StepRequest.STEP_OUT else StepRequest.STEP_OVER
        case _ => return
      }
      armStepRequest(thread, jdiDepth)
    }
  }

  def onBreakpoint(thread: ThreadReference, callerLineNum: Int, message: Option[String]): Boolean = {
    if (stopped || ignoreBreakpoints) {
      return stopped
    }

    val frameCount =
      try { thread.frameCount() }
      catch { case _: Throwable => 0 }
    if (frameCount < 2) {
      return false
    }

    val callerDepth = frameCount - 1
    if (skipNextBreakpoint.contains((callerLineNum, callerDepth))) {
      skipNextBreakpoint = None
      return false
    }
    skipNextBreakpoint = None

    // Clear any in-flight StepRequest before invoking target methods or arming a new step
    deleteActiveStepRequest(thread)
    pendingStep = None

    val callerFrame = thread.frame(1)
    val callerMethod = callerFrame.location.method.name
    val snapshot = captureSnapshot(thread, frameIndex = 1, lineNumOverride = Some(callerLineNum), message = message)
    val cmd = awaitCommand(snapshot)
    applyCommand(
      cmd = cmd,
      thread = thread,
      userLine = callerLineNum,
      userDepth = callerDepth,
      userMethod = callerMethod,
      fromBreakpoint = true
    )
  }

  def onMethodEntry(thread: ThreadReference, loc: Location): Boolean = {
    if (stopped) {
      return true
    }
    val step = pendingStep match {
      case Some(ps) if ps.stopOnScriptEntry => ps
      case _                                => return false
    }
    if (!isUserScriptMethodEntry(loc)) {
      return false
    }

    val currDepth =
      try { thread.frameCount() }
      catch { case _: Throwable => return false }
    val currLine = scriptLineNum(loc)
    val currMethod = loc.method.name

    deleteActiveStepRequest(thread)
    pendingStep = None
    skipNextBreakpoint = None

    val snapshot = captureSnapshot(thread, frameIndex = 0, lineNumOverride = Some(currLine), message = None)
    val cmd = awaitCommand(snapshot)
    applyCommand(
      cmd = cmd,
      thread = thread,
      userLine = currLine,
      userDepth = currDepth,
      userMethod = currMethod,
      fromBreakpoint = false
    )
  }

  def onStepEvent(stepEvt: StepEvent): Boolean = {
    val thread = stepEvt.thread
    val req = stepEvt.request
    if (activeStepRequest != null && activeStepRequest == req) {
      deleteActiveStepRequest(thread)
    }
    else {
      try { thread.virtualMachine.eventRequestManager.deleteEventRequest(req) }
      catch { case _: Throwable => }
      return false
    }

    if (stopped) {
      pendingStep = None
      return true
    }

    val step = pendingStep match {
      case Some(ps) => ps
      case None     => return false
    }

    val loc = stepEvt.location
    val currDepth =
      try { thread.frameCount() }
      catch { case _: Throwable => return false }
    val currMethod = loc.method.name
    val isScriptLoc = isUserScriptLocation(loc)
    val currLine = if (isScriptLoc) scriptLineNum(loc) else -1
    val declType = loc.declaringType.name
    val inLambdaProxy = declType.contains("$$Lambda")
    val leftFrame = step.leftStartFrame || currDepth < step.startDepth

    // StepOut: wait until we are in a user-script frame strictly shallower than startDepth
    if (step.command == DebugCommand.StepOut) {
      if (!isScriptLoc || currDepth >= step.startDepth) {
        pendingStep = Some(step.copy(leftStartFrame = leftFrame))
        armStepRequest(thread, StepRequest.STEP_OUT)
        return false
      }
    }
    else {
      // If StepOver/StepInto had to re-arm as STEP_OUT after withEventsDisabled inside a callee,
      // keep stepping out until we return to startDepth or shallower.
      if (currDepth > step.startDepth) {
        pendingStep = Some(step)
        armStepRequest(thread, StepRequest.STEP_OUT)
        return false
      }

      // StepOver / StepInto: skip non-script frames (e.g. $$Lambda bridges) and same-line synthetic hops
      if (!isScriptLoc) {
        if (inLambdaProxy || step.startMethod.contains("$anonfun")) {
          // Exiting a repeat/closure lambda: arm STEP_OUT to catch leaving the loop AND
          // stopOnScriptEntry to catch entering the next iteration's $anonfun via MethodEntryEvent
          // (avoiding StepRequest.STEP_INTO, which collides with MethodEntryEvent on JDK 21).
          pendingStep = Some(step.copy(leftStartFrame = leftFrame, stopOnScriptEntry = true))
          armStepRequest(thread, StepRequest.STEP_OUT)
        }
        else {
          pendingStep = Some(step.copy(leftStartFrame = leftFrame))
          armStepRequest(thread, StepRequest.STEP_OVER)
        }
        return false
      }

      val isSameLocationWithoutLeaving =
        !step.leftStartFrame &&
          currDepth == step.startDepth &&
          currLine == step.startLine &&
          currMethod == step.startMethod

      if (isSameLocationWithoutLeaving) {
        pendingStep = Some(step)
        armStepRequest(thread, StepRequest.STEP_OVER)
        return false
      }
    }

    // Valid pause point reached
    pendingStep = None
    skipNextBreakpoint = None

    val snapshot = captureSnapshot(thread, frameIndex = 0, lineNumOverride = Some(currLine), message = None)
    val cmd = awaitCommand(snapshot)
    applyCommand(
      cmd = cmd,
      thread = thread,
      userLine = currLine,
      userDepth = currDepth,
      userMethod = currMethod,
      fromBreakpoint = false
    )
  }

  private def applyCommand(
      cmd: DebugCommand,
      thread: ThreadReference,
      userLine: Int,
      userDepth: Int,
      userMethod: String,
      fromBreakpoint: Boolean
  ): Boolean = {
    if (stopped) {
      pendingStep = None
      return true
    }

    cmd match {
      case DebugCommand.Stop =>
        pendingStep = None
        tracing.stop()
        true

      case DebugCommand.Continue =>
        pendingStep = None
        if (!fromBreakpoint) {
          skipNextBreakpoint = Some((userLine, userDepth))
        }
        false

      case DebugCommand.RunToEnd =>
        pendingStep = None
        ignoreBreakpoints = true
        false

      case DebugCommand.StepOver =>
        if (!fromBreakpoint) {
          skipNextBreakpoint = Some((userLine, userDepth))
        }
        pendingStep = Some(
          PendingStep(
            command = DebugCommand.StepOver,
            startLine = userLine,
            startDepth = userDepth,
            startMethod = userMethod,
            leftStartFrame = false,
            stopOnScriptEntry = false
          )
        )
        armStepRequest(thread, StepRequest.STEP_OVER)
        false

      case DebugCommand.StepInto =>
        if (!fromBreakpoint) {
          skipNextBreakpoint = Some((userLine, userDepth))
        }
        // Use STEP_OVER + MethodEntryEvent on user script methods instead of StepRequest.STEP_INTO:
        // builtin commands (forward, right, etc.) execute identically to StepOver without JVMTI
        // single-stepping inside library code, while user defs and repeat/closure blocks pause on entry.
        pendingStep = Some(
          PendingStep(
            command = DebugCommand.StepInto,
            startLine = userLine,
            startDepth = userDepth,
            startMethod = userMethod,
            leftStartFrame = false,
            stopOnScriptEntry = !fromBreakpoint
          )
        )
        armStepRequest(thread, StepRequest.STEP_OVER)
        false

      case DebugCommand.StepOut =>
        if (!fromBreakpoint) {
          skipNextBreakpoint = Some((userLine, userDepth))
        }
        pendingStep = Some(
          PendingStep(
            command = DebugCommand.StepOut,
            startLine = userLine,
            startDepth = userDepth,
            startMethod = userMethod,
            leftStartFrame = false,
            stopOnScriptEntry = false
          )
        )
        armStepRequest(thread, StepRequest.STEP_OUT)
        false
    }
  }

  private def awaitCommand(snapshot: DebugSnapshot): DebugCommand = {
    commandQueue.clear()
    if (stopped) {
      return DebugCommand.Stop
    }

    val sent = new AtomicBoolean(false)
    val send: DebugCommand => Unit = { cmd =>
      if (sent.compareAndSet(false, true)) {
        commandQueue.offer(cmd)
      }
    }

    try {
      traceListener.onDebugPause(snapshot, send)
      if (stopped) {
        DebugCommand.Stop
      }
      else {
        val cmd = commandQueue.take()
        if (stopped) DebugCommand.Stop else cmd
      }
    }
    catch {
      case _: InterruptedException =>
        Thread.currentThread().interrupt()
        DebugCommand.Stop
    }
    finally {
      traceListener.onDebugResume()
    }
  }

  private def armStepRequest(thread: ThreadReference, stepDepth: Int): Unit = {
    deleteActiveStepRequest(thread)
    val erm = thread.virtualMachine.eventRequestManager
    val req = erm.createStepRequest(thread, StepRequest.STEP_LINE, stepDepth)
    req.addClassFilter("Wrapper*")
    req.setSuspendPolicy(EventRequest.SUSPEND_ALL)
    req.enable()
    activeStepRequest = req
  }

  private def deleteActiveStepRequest(thread: ThreadReference): Unit = {
    val req = activeStepRequest
    activeStepRequest = null
    if (req != null) {
      try {
        req.disable()
        thread.virtualMachine.eventRequestManager.deleteEventRequest(req)
      }
      catch {
        case _: Throwable =>
      }
    }
  }

  private def scriptLineNum(loc: Location): Int =
    loc.lineNumber - tracing.lineNumOffset

  private def isUserScriptLocation(loc: Location): Boolean = {
    val srcName =
      try { loc.sourceName }
      catch { case _: Throwable => "" }
    if (srcName != "scripteditor") {
      return false
    }
    val ln = scriptLineNum(loc)
    val lines = tracing.codeLines
    if (ln <= 0 || lines == null || ln > lines.size) {
      return false
    }
    val m = loc.method
    val mName = m.name
    if (SyntheticScriptMethods.contains(mName)) {
      return false
    }
    if (loc.declaringType.name.contains("$$Lambda")) {
      return false
    }
    true
  }

  private def isUserScriptMethodEntry(loc: Location): Boolean = {
    if (!isUserScriptLocation(loc)) {
      return false
    }
    val declType = loc.declaringType
    if (!declType.name.startsWith("Wrapper$")) {
      return false
    }
    val m = loc.method
    val mName = m.name
    if (mName == "<clinit>" || mName.endsWith("_$eq") || mName.contains("$default$")) {
      return false
    }
    // Skip Scala val/var field getters (0-arg method matching a backing field of the same name)
    if (m.argumentTypeNames.isEmpty && declType.fieldByName(mName) != null) {
      return false
    }
    if (m.isBridge) {
      return false
    }
    if (m.isSynthetic && !mName.contains("$anonfun")) {
      return false
    }
    true
  }

  private def formatFrameLabel(loc: Location): String = {
    val ln = scriptLineNum(loc)
    val declName = loc.declaringType.name
    val mName = loc.method.name
    val label =
      if (declName == "Wrapper$UserCode$" && (mName == "<clinit>" || mName == "<init>")) "<script>"
      else if (mName.contains("$anonfun")) "<block>"
      else tracing.desugar(mName, declName)
    s"$label:$ln"
  }

  private def captureSnapshot(
      thread: ThreadReference,
      frameIndex: Int,
      lineNumOverride: Option[Int],
      message: Option[String]
  ): DebugSnapshot = {
    // Extract ALL JDI StackFrame / ObjectReference values BEFORE calling targetToString (which invokes methods
    // on the target thread and invalidates all StackFrame handles).
    val frames =
      try { thread.frames.asScala.toVector }
      catch { case _: Throwable => Vector.empty[StackFrame] }

    val targetFrameOpt =
      if (frameIndex >= 0 && frameIndex < frames.size) Some(frames(frameIndex))
      else None

    val lineNum = lineNumOverride.getOrElse {
      targetFrameOpt.map(f => scriptLineNum(f.location)).getOrElse(-1)
    }

    val callStack = frames
      .drop(frameIndex)
      .map(_.location)
      .filter(isUserScriptLocation)
      .map(formatFrameLabel)

    val rawLocals = targetFrameOpt.map(extractFrameLocals).getOrElse(Vector.empty)
    val rawScriptVars = extractUserCodeFields(thread, frames)

    // Now safe to format values (invoking toString on target thread)
    val localVars = rawLocals.map { case (name, value) =>
      DebugVar(name, formatValue(value), "local")
    }
    val scriptVars = rawScriptVars.map { case (name, value) =>
      DebugVar(name, formatValue(value), "script")
    }

    DebugSnapshot(
      lineNum = lineNum,
      message = message,
      vars = localVars ++ scriptVars,
      callStack = callStack
    )
  }

  private def extractFrameLocals(frame: StackFrame): Vector[(String, Value)] = {
    try {
      val visible = frame.visibleVariables.asScala.toVector
      if (visible.isEmpty) {
        return Vector.empty
      }
      val values = frame.getValues(visible.asJava)
      val seen = scala.collection.mutable.LinkedHashMap[String, Value]()
      visible.foreach { lv =>
        cleanVarName(lv.name).foreach { displayName =>
          seen(displayName) = unwrapRef(values.get(lv))
        }
      }
      seen.toVector
    }
    catch {
      case _: AbsentInformationException => Vector.empty
      case _: Throwable                  => Vector.empty
    }
  }

  private def extractUserCodeFields(thread: ThreadReference, frames: Vector[StackFrame]): Vector[(String, Value)] = {
    val userCodeTypeOpt =
      try { thread.virtualMachine.classesByName("Wrapper$UserCode$").asScala.headOption }
      catch { case _: Throwable => None }

    userCodeTypeOpt match {
      case None => Vector.empty
      case Some(rt) =>
        try {
          val allFields = rt.fields.asScala.toVector.filter(f => cleanVarName(f.name).isDefined)
          if (allFields.isEmpty) {
            return Vector.empty
          }
          val (staticFields, instanceFields) = allFields.partition(_.isStatic)
          val seen = scala.collection.mutable.LinkedHashMap[String, Value]()

          if (staticFields.nonEmpty) {
            val staticVals = rt.getValues(staticFields.asJava)
            staticFields.foreach { f =>
              cleanVarName(f.name).foreach { displayName =>
                seen(displayName) = unwrapRef(staticVals.get(f))
              }
            }
          }

          if (instanceFields.nonEmpty) {
            val userCodeObjOpt: Option[ObjectReference] = {
              val fromFrames = frames.iterator
                .flatMap { f =>
                  try { Option(f.thisObject) }
                  catch { case _: Throwable => None }
                }
                .find(_.referenceType.name == "Wrapper$UserCode$")
              fromFrames.orElse {
                Option(rt.fieldByName("MODULE$")).flatMap { mf =>
                  rt.getValue(mf) match {
                    case obj: ObjectReference => Some(obj)
                    case _                    => None
                  }
                }
              }
            }
            userCodeObjOpt.foreach { userCodeObj =>
              val instVals = userCodeObj.getValues(instanceFields.asJava)
              instanceFields.foreach { f =>
                cleanVarName(f.name).foreach { displayName =>
                  seen(displayName) = unwrapRef(instVals.get(f))
                }
              }
            }
          }

          seen.toVector
        }
        catch {
          case _: Throwable => Vector.empty
        }
    }
  }

  private def cleanVarName(raw: String): Option[String] = {
    if (raw == null || raw.isEmpty || ExactIgnoredNames.contains(raw)) {
      return None
    }
    if (IgnoredPrefixes.exists(raw.startsWith)) {
      return None
    }
    val demangled = raw match {
      case TrailingIndexPattern(base) => base
      case other                      => other
    }
    if (demangled.isEmpty || demangled.contains('$') || ExactIgnoredNames.contains(demangled)) {
      None
    }
    else {
      Some(demangled)
    }
  }

  private def isScalaRuntimeRef(typeName: String): Boolean =
    typeName.startsWith("scala.runtime.") && typeName.endsWith("Ref")

  private def unwrapRef(value: Value): Value = value match {
    case obj: ObjectReference if isScalaRuntimeRef(obj.referenceType.name) =>
      try {
        val elemField = obj.referenceType.fieldByName("elem")
        if (elemField != null) obj.getValue(elemField) else obj
      }
      catch {
        case _: Throwable => obj
      }
    case other => other
  }

  private def formatValue(value: Value, depth: Int = 0): String = value match {
    case null                => "null"
    case sr: StringReference => s""""${sr.value}""""
    case arr: ArrayReference => formatArray(arr, depth)
    case obj: ObjectReference =>
      tracing.targetToString(obj)
    case other => other.toString
  }

  private def formatArray(arr: ArrayReference, depth: Int): String = {
    if (depth >= 2) {
      return arr.toString
    }
    try {
      val len = arr.length()
      val limit = math.min(len, 10)
      val elems = (0 until limit).map(i => formatValue(arr.getValue(i), depth + 1))
      if (len > limit) s"Array(${elems.mkString(", ")}, ... ($len items))"
      else s"Array(${elems.mkString(", ")})"
    }
    catch {
      case _: Throwable => arr.toString
    }
  }
}
