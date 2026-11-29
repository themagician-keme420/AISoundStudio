package com.keme.aisound

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private val names = listOf("Sub 60Hz", "Bajos 250Hz", "Low-mid 500Hz",
        "Medios 2kHz", "Presencia 6kHz", "Aire 16kHz")
    private val bars = ArrayList<SeekBar>()
    private val labels = ArrayList<TextView>()
    private lateinit var status: TextView
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            status.text = EffectService.status
            h.postDelayed(this, 1500)
        }
    }
    private val prefs by lazy { getSharedPreferences("ai", MODE_PRIVATE) }

    private fun svc() = Intent(this, EffectService::class.java)

    private fun save() {
        val e = prefs.edit()
        bars.forEachIndexed { i, s -> e.putFloat("g$i", (s.progress - 12).toFloat()) }
        e.apply()
        if (EffectService.status != "Apagado") ContextCompat.startForegroundService(this, svc())
    }

    private fun preset(v: FloatArray) {
        v.forEachIndexed { i, g -> bars[i].progress = (g + 12).toInt() }
        save()
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(40, 80, 40, 40)

        val title = TextView(this)
        title.text = "AI Sound Studio\nThe Magician Keme 420"
        title.textSize = 22f
        root.addView(title)

        val sw = Switch(this)
        sw.text = "Activar"
        sw.isChecked = EffectService.status != "Apagado"
        sw.setOnCheckedChangeListener { _, on ->
            if (on) ContextCompat.startForegroundService(this, svc()) else stopService(svc())
        }
        root.addView(sw)

        for (i in 0..5) {
            val lb = TextView(this)
            root.addView(lb)
            val sb = SeekBar(this)
            sb.max = 24
            sb.progress = (prefs.getFloat("g$i", EffectService.STUDIO[i]) + 12).toInt()
            lb.text = names[i] + ": " + (sb.progress - 12) + " dB"
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    lb.text = names[i] + ": " + (p - 12) + " dB"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) { save() }
            })
            bars.add(sb)
            labels.add(lb)
            root.addView(sb)
        }

        val comp = Switch(this)
        comp.text = "Compresor"
        comp.isChecked = prefs.getBoolean("comp", true)
        comp.setOnCheckedChangeListener { _, on ->
            prefs.edit().putBoolean("comp", on).apply()
            save()
        }
        root.addView(comp)

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val presets = listOf(
            "Studio" to floatArrayOf(3f, 2f, -1f, 0f, 1.5f, 2f),
            "Bass" to floatArrayOf(6f, 4f, 0f, -1f, 0f, 1f),
            "Voz" to floatArrayOf(-2f, -1f, 0f, 2f, 3f, 1f),
            "Plano" to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f))
        for ((n, v) in presets) {
            val bt = Button(this)
            bt.text = n
            bt.setOnClickListener { preset(v) }
            row.addView(bt)
        }
        root.addView(row)

        status = TextView(this)
        status.setPadding(0, 30, 0, 0)
        root.addView(status)

        val sc = ScrollView(this)
        sc.addView(root)
        setContentView(sc)
    }

    override fun onResume() { super.onResume(); h.post(tick) }
    override fun onPause() { super.onPause(); h.removeCallbacks(tick) }
}
