package com.keme.aisound

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class EffectService : Service() {
    companion object {
        val CUTS = floatArrayOf(60f, 250f, 500f, 2000f, 6000f, 16000f)
        val STUDIO = floatArrayOf(3f, 2f, -1f, 0f, 1.5f, 2f)
        @Volatile var status = "Apagado"
    }

    private val fx = HashMap<Int, DynamicsProcessing>()
    private val owners = HashMap<Int, String>()
    private var global: DynamicsProcessing? = null

    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val s = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -99)
            if (s == -99) return
            val pkg = i.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: "?"
            if (i.action == AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION) open(s, pkg)
            else if (i.action == AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION) close(s)
        }
    }

    private fun tune(dp: DynamicsProcessing) {
        val p = getSharedPreferences("ai", MODE_PRIVATE)
        for (i in 0..5) {
            dp.setPreEqBandAllChannelsTo(i,
                DynamicsProcessing.EqBand(true, CUTS[i], p.getFloat("g$i", STUDIO[i])))
        }
        val comp = p.getBoolean("comp", true)
        val mc = floatArrayOf(250f, 3000f, 20000f)
        for (i in 0..2) {
            dp.setMbcBandAllChannelsTo(i, DynamicsProcessing.MbcBand(
                comp, mc[i], 20f, 200f, 2.5f, -20f, 6f, -90f, 1f, 0f, if (comp) 2f else 0f))
        }
        dp.setLimiterAllChannelsTo(
            DynamicsProcessing.Limiter(true, true, 0, 5f, 60f, 10f, -2f, 0f))
    }

    private fun make(session: Int): DynamicsProcessing? = try {
        val cfg = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2, true, 6, true, 3, false, 0, true).build()
        val dp = DynamicsProcessing(0, session, cfg)
        tune(dp)
        dp.setEnabled(true)
        dp
    } catch (e: Throwable) {
        null
    }

    private fun open(s: Int, pkg: String) {
        fx.remove(s)?.release()
        make(s)?.let { fx[s] = it; owners[s] = pkg }
        refresh()
    }

    private fun close(s: Int) {
        fx.remove(s)?.release()
        owners.remove(s)
        refresh()
    }

    private fun refresh() {
        status = "Activo\nReproductores conectados: ${fx.size}" +
            owners.values.joinToString("") { "\n- $it" } +
            (if (global != null) "\nGlobal: si" else "\nGlobal: no")
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("ai", "AI Sound", NotificationManager.IMPORTANCE_LOW))
        val f = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(this, rx, f, ContextCompat.RECEIVER_EXPORTED)
        global = make(0)
        refresh()
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val n: Notification = NotificationCompat.Builder(this, "ai")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("AI Sound Studio activo")
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        (fx.values + listOfNotNull(global)).forEach {
            try { tune(it) } catch (e: Throwable) { }
        }
        refresh()
        return START_STICKY
    }

    override fun onDestroy() {
        try { unregisterReceiver(rx) } catch (e: Throwable) { }
        fx.values.forEach { it.release() }
        fx.clear()
        global?.release()
        status = "Apagado"
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}
