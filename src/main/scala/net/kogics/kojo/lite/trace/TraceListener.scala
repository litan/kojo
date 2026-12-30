package net.kogics.kojo.lite.trace

trait TraceListener {
  def onStart(): Unit
  def onMethodEnter(me: MethodEvent): Unit
  def onMethodExit(me: MethodEvent): Unit
  def onEnd(): Unit
  def onDebugPause(snapshot: DebugSnapshot, send: DebugCommand => Unit): Unit = send(DebugCommand.Continue)
  def onDebugResume(): Unit = {}
}
