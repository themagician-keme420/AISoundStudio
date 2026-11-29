package com.keme.aisound

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.Toast
import androidx.core.content.ContextCompat
import org.json.JSONObject

class MainActivity : Activity() {
    private val BG = 0xFF0B0D12.toInt()
    private val CARD = 0xFF151922.toInt()
    private val ACC = 0xFF39FF9A.toInt()
    private val TXT = 0xFFE6E9EF.toInt()

    private val names = listOf("Sub 60Hz", "Bajos 250Hz", "Low-mid 500Hz",
        "Medios 2kHz", "Presencia 6kHz", "Aire 16kHz")
    private val bars = ArrayList<SeekBar>()
    private lateinit var inBar: SeekBar
    private lateinit var eq: EqView
    private lateinit var status: TextView
    private lateinit var comp: Switch
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val ev = EffectService.events
            status.text = EffectService.status + "\n\nEventos:\n" +
                (if (ev.isEmpty()) "(ninguno aun)" else ev.joinToString("\n"))
            h.postDelayed(this, 1500)
        }
    }
    private val prefs by lazy { getSharedPreferences("ai", MODE_PRIVATE) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun svc() = Intent(this, EffectService::class.java)
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun label(t: String): TextView {
        val l = TextView(this)
        l.text = t
        l.setTextColor(TXT)
        l.textSize = 13f
        l.setPadding(0, dp(10), 0, 0)
        return l
    }

    private fun tint(sb: SeekBar) {
        sb.progressTintList = ColorStateList.valueOf(ACC)
        sb.thumbTintList = ColorStateList.valueOf(ACC)
    }

    private fun btn(t: String, f: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.isAllCaps = false
        b.textSize = 12f
        b.setTextColor(TXT)
        val g = GradientDrawable()
        g.setColor(CARD)
        g.cornerRadius = dp(14).toFloat()
        g.setStroke(dp(1), ACC)
        b.background = g
        b.setOnClickListener { f() }
        val lp = LinearLayout.LayoutParams(0, dp(46), 1f)
        lp.setMargins(dp(3), dp(4), dp(3), dp(4))
        b.layoutParams = lp
        return b
    }

    private fun row(vararg v: Button): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        v.forEach { r.addView(it) }
        return r
    }

    private fun updateEq() {
        eq.gains = FloatArray(6) { bars[it].progress - 12f }
    }

    private fun save() {
        val e = prefs.edit()
        bars.forEachIndexed { i, s -> e.putFloat("g$i", (s.progress - 12).toFloat()) }
        e.putFloat("ingain", (inBar.progress - 6).toFloat())
        e.apply()
        if (EffectService.status != "Apagado") ContextCompat.startForegroundService(this, svc())
    }

    private fun preset(v: FloatArray) {
        v.forEachIndexed { i, g -> bars[i].progress = Math.round(g + 12) }
        updateEq()
        save()
    }

    private fun saveMine() {
        val e = prefs.edit()
        bars.forEachIndexed { i, s -> e.putFloat("m$i", (s.progress - 12).toFloat()) }
        e.apply()
        toast("Preset guardado")
    }

    private fun loadMine() {
        if (!prefs.contains("m0")) { toast("Aun no guardas uno"); return }
        preset(FloatArray(6) { prefs.getFloat("m$it", 0f) })
    }

    private fun pickBrain() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        startActivityForResult(i, 7)
    }

    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        super.onActivityResult(rc, res, d)
        if (rc != 7 || res != RESULT_OK) return
        try {
            val txt = contentResolver.openInputStream(d!!.data!!)!!
                .bufferedReader().use { it.readText() }
            val o = JSONObject(txt)
            val a = o.getJSONArray("g")
            val v = FloatArray(6) { a.getDouble(it).toFloat().coerceIn(-12f, 12f) }
            comp.isChecked = o.optBoolean("comp", true)
            preset(v)
            toast("Cerebro cargado")
        } catch (e: Throwable) {
            toast("Archivo no valido")
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        window.statusBarColor = BG
        window.navigationBarColor = BG

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(36), dp(16), dp(24))

        val title = TextView(this)
        title.text = "AI SOUND STUDIO"
        title.textSize = 26f
        title.setTextColor(ACC)
        title.typeface = Typeface.DEFAULT_BOLD
        root.addView(title)
        val sub = TextView(this)
        sub.text = "The Magician Keme 420"
        sub.setTextColor(TXT)
        sub.textSize = 13f
        root.addView(sub)

        eq = EqView(this)
        eq.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(150))
        root.addView(eq)

        val sw = Switch(this)
        sw.text = "ACTIVAR"
        sw.setTextColor(ACC)
        sw.typeface = Typeface.DEFAULT_BOLD
        sw.isChecked = EffectService.status != "Apagado"
        sw.setOnCheckedChangeListener { _, on ->
            if (on) ContextCompat.startForegroundService(this, svc()) else stopService(svc())
        }
        root.addView(sw)

        for (i in 0..5) {
            val lb = label("")
            root.addView(lb)
            val sb = SeekBar(this)
            sb.max = 24
            sb.progress = Math.round(prefs.getFloat("g$i", EffectService.STUDIO[i]) + 12)
            tint(sb)
            lb.text = names[i] + ": " + (sb.progress - 12) + " dB"
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    lb.text = names[i] + ": " + (p - 12) + " dB"
                    if (bars.size == 6) updateEq()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) { save() }
            })
            bars.add(sb)
            root.addView(sb)
        }
        updateEq()

        val inLb = label("")
        root.addView(inLb)
        inBar = SeekBar(this)
        inBar.max = 12
        inBar.progress = Math.round(prefs.getFloat("ingain", 0f) + 6)
        tint(inBar)
        inLb.text = "Ganancia de entrada: " + (inBar.progress - 6) + " dB"
        inBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                inLb.text = "Ganancia de entrada: " + (p - 6) + " dB"
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) { save() }
        })
        root.addView(inBar)

        comp = Switch(this)
        comp.text = "Compresor"
        comp.setTextColor(TXT)
        comp.isChecked = prefs.getBoolean("comp", true)
        comp.setOnCheckedChangeListener { _, on ->
            prefs.edit().putBoolean("comp", on).apply()
            save()
        }
        root.addView(comp)

        val boot = Switch(this)
        boot.text = "Iniciar con el telefono"
        boot.setTextColor(TXT)
        boot.isChecked = prefs.getBoolean("boot", false)
        boot.setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean("boot", on).apply() }
        root.addView(boot)

        root.addView(row(
            btn("Studio") { preset(floatArrayOf(3f, 2f, -1f, 0f, 1.5f, 2f)) },
            btn("Bass") { preset(floatArrayOf(6f, 4f, 0f, -1f, 0f, 1f)) },
            btn("Voz") { preset(floatArrayOf(-2f, -1f, 0f, 2f, 3f, 1f)) },
            btn("Plano") { preset(floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)) }))
        root.addView(row(
            btn("Guardar mio") { saveMine() },
            btn("Cargar mio") { loadMine() },
            btn("Cargar cerebro") { pickBrain() }))

        status = TextView(this)
        status.setTextColor(TXT)
        status.textSize = 12f
        status.setPadding(0, dp(14), 0, 0)
        root.addView(status)

        val sc = ScrollView(this)
        sc.setBackgroundColor(BG)
        sc.addView(root)
        setContentView(sc)
    }

    override fun onResume() { super.onResume(); h.post(tick) }
    override fun onPause() { super.onPause(); h.removeCallbacks(tick) }
}
