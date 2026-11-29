package com.keme.aisound

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (c.getSharedPreferences("ai", Context.MODE_PRIVATE).getBoolean("boot", false)) {
            ContextCompat.startForegroundService(c, Intent(c, EffectService::class.java))
        }
    }
}
