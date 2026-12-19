package es.safephone.child

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class LabControl : BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        check(virtualLab) { "Lab controls are only available on an emulator" }
        val step=intent.getStringExtra("step") ?: error("Missing lab step")
        require(step.matches(Regex("[A-Za-z0-9_-]+")))
        val home=Home.activeInstance
        if(home==null) {
            context.filesDir.resolve("$step.error").writeText("SafePhone Home is not active")
            return
        }
        when(intent.action) {
            ACTION_BEGIN -> {
                home.begin()
                context.filesDir.resolve(step).writeText(home.qr)
                context.filesDir.resolve("$step.task").writeText(home.taskId.toString())
            }
            ACTION_RECEIVE -> {
                val reply=context.filesDir.resolve("$step.reply").readText().trim()
                home.receive(reply)
                context.filesDir.resolve("$step.done").writeText("received")
            }
            else -> error("Unknown lab action: ${intent.action}")
        }
    }

    companion object {
        const val ACTION_BEGIN="es.safephone.child.lab.BEGIN"
        const val ACTION_RECEIVE="es.safephone.child.lab.RECEIVE"
    }
}
