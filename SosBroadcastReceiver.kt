package com.example.myapplication

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Receives the ACTION_SOS_TRIGGERED broadcast sent by SosService when
 * a shake is detected in the background.
 *
 * Brings MainActivity to the foreground so the full SOS flow runs there.
 */
class SosBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == SosService.ACTION_SOS_TRIGGERED) {
            val activityIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("SHAKE_TRIGGERED", true)
            }
            context.startActivity(activityIntent)
        }
    }
}
