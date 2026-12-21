package com.enfasis.v2

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class EnfasisConfigWindowService : Service() {
    private lateinit var wm: WindowManager
    private var panel: LinearLayout? = null
    private lateinit var status: TextView
    private lateinit var pauseButton: Button
    private lateinit var xField: EditText
    private lateinit var yField: EditText
    private lateinit var intervalField: EditText
    private lateinit var delayField: EditText
    private lateinit var clicksField: EditText
    private lateinit var autoEveryField: EditText
    private lateinit var autoDurationField: EditText

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        buildPanel()
        loadCurrent()
        ClickEngine.setUpdateListener("config_window") { refreshStatus() }
        refreshStatus()
    }

    private fun buildPanel() {
        val dm = resources.displayMetrics
        val width = (dm.widthPixels * 0.42f).toInt().coerceAtLeast(145)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(5, 5, 5, 5)
            setBackgroundColor(0xF0182235.toInt())
        }
        val heading = TextView(this).apply {
            text = "ENFASIS V2"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(5, 8, 3, 8)
        }
        root.addView(heading)
        status = TextView(this).apply {
            textSize = 11f
            setTextColor(0xFFFFD166.toInt())
            setPadding(4, 2, 4, 8)
        }
        root.addView(status)
        val scroll = ScrollView(this)
        val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        xField = addField(fields, "COORDENADA X", "0")
        yField = addField(fields, "COORDENADA Y", "0")
        intervalField = addField(fields, "INTERVALO ms", "250")
        delayField = addField(fields, "DELAY EXTRA ms", "0")
        clicksField = addField(fields, "CANTIDAD (0 = continuo)", "0")
        autoEveryField = addField(fields, "PAUSA CADA N CLICS", "0")
        autoDurationField = addField(fields, "DURACIÓN PAUSA ms", "0")
        fields.addView(makeButton("GUARDAR AJUSTES") { saveCurrent() })
        fields.addView(makeButton("INICIAR") {
            if (saveCurrent()) {
                val ok = ClickEngine.start(this)
                Toast.makeText(this, if (ok) "Iniciado" else "Activa Accesibilidad y revisa X/Y", Toast.LENGTH_SHORT).show()
                refreshStatus()
            }
        })
        pauseButton = makeButton("PAUSAR") {
            ClickEngine.togglePause()
            refreshStatus()
        }
        fields.addView(pauseButton)
        fields.addView(makeButton("DETENER") {
            ClickEngine.stop()
            refreshStatus()
        })
        fields.addView(makeButton("CARGAR PERFIL 1") { loadProfile(1) })
        fields.addView(makeButton("GUARDAR PERFIL 1") { saveProfile(1) })
        fields.addView(makeButton("CARGAR PERFIL 2") { loadProfile(2) })
        fields.addView(makeButton("GUARDAR PERFIL 2") { saveProfile(2) })
        fields.addView(makeButton("CERRAR ENFASIS") { stopSelf() })
        scroll.addView(fields)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        panel = root
        val params = WindowManager.LayoutParams(
            width, dm.heightPixels,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        wm.addView(root, params)
    }

    private fun addField(parent: LinearLayout, label: String, initial: String): EditText {
        parent.addView(TextView(this).apply {
            text = label
            textSize = 10f
            setTextColor(0xFFDCE6F2.toInt())
            setPadding(3, 5, 2, 0)
        })
        return EditText(this).apply {
            setSingleLine(true)
            textSize = 13f
            setText(initial)
            setTextColor(Color.WHITE)
            setHintTextColor(0xFFAAAAAA.toInt())
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            parent.addView(this, LinearLayout.LayoutParams(-1, 42))
        }
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 10f
        setPadding(1, 2, 1, 2)
        setOnClickListener { action() }
    }

    private fun loadCurrent() {
        val p = getSharedPreferences("enfasis_config", MODE_PRIVATE)
        xField.setText(p.getFloat("x", 0f).toString())
        yField.setText(p.getFloat("y", 0f).toString())
        intervalField.setText(p.getLong("interval", 250L).toString())
        delayField.setText(p.getLong("delay_ms", 0L).toString())
        clicksField.setText(p.getInt("count", 0).toString())
        autoEveryField.setText(p.getInt("auto_pause_every", 0).toString())
        autoDurationField.setText(p.getLong("auto_pause_duration", 0L).toString())
    }

    private fun saveCurrent(): Boolean {
        val x = xField.text.toString().toFloatOrNull()
        val y = yField.text.toString().toFloatOrNull()
        val interval = intervalField.text.toString().toLongOrNull()
        val delay = delayField.text.toString().toLongOrNull()
        val count = clicksField.text.toString().toIntOrNull()
        val every = autoEveryField.text.toString().toIntOrNull()
        val duration = autoDurationField.text.toString().toLongOrNull()
        val dm = resources.displayMetrics
        if (x == null || y == null || interval == null || delay == null || count == null ||
            every == null || duration == null || !x.isFinite() || !y.isFinite() ||
            x < 0f || y < 0f || x >= dm.widthPixels || y >= dm.heightPixels ||
            interval !in 50L..60000L || delay !in 0L..60000L || count < 0 ||
            every < 0 || duration !in 0L..600000L || (every > 0 && duration < 1000L)) {
            Toast.makeText(this, "Revisa coordenadas y valores.", Toast.LENGTH_LONG).show()
            return false
        }
        getSharedPreferences("enfasis_config", MODE_PRIVATE).edit()
            .putFloat("x", x).putFloat("y", y)
            .putLong("interval", interval).putLong("delay_ms", delay)
            .putInt("count", count).putInt("auto_pause_every", every)
            .putLong("auto_pause_duration", duration).apply()
        Toast.makeText(this, "Ajustes guardados", Toast.LENGTH_SHORT).show()
        return true
    }

    private fun saveProfile(index: Int) {
        if (!saveCurrent()) return
        val p = getSharedPreferences("enfasis_config", MODE_PRIVATE)
        getSharedPreferences("enfasis_profiles", MODE_PRIVATE).edit()
            .putFloat("x_$index", p.getFloat("x", 0f))
            .putFloat("y_$index", p.getFloat("y", 0f))
            .putLong("interval_$index", p.getLong("interval", 250L))
            .putLong("delay_ms_$index", p.getLong("delay_ms", 0L))
            .putInt("count_$index", p.getInt("count", 0))
            .putInt("auto_pause_every_$index", p.getInt("auto_pause_every", 0))
            .putLong("auto_pause_duration_$index", p.getLong("auto_pause_duration", 0L))
            .putBoolean("saved_$index", true).apply()
        Toast.makeText(this, "Perfil $index guardado", Toast.LENGTH_SHORT).show()
    }

    private fun loadProfile(index: Int) {
        val p = getSharedPreferences("enfasis_profiles", MODE_PRIVATE)
        if (!p.getBoolean("saved_$index", false)) {
            Toast.makeText(this, "Perfil $index vacío", Toast.LENGTH_SHORT).show()
            return
        }
        xField.setText(p.getFloat("x_$index", 0f).toString())
        yField.setText(p.getFloat("y_$index", 0f).toString())
        intervalField.setText(p.getLong("interval_$index", 250L).toString())
        delayField.setText(p.getLong("delay_ms_$index", 0L).toString())
        clicksField.setText(p.getInt("count_$index", 0).toString())
        autoEveryField.setText(p.getInt("auto_pause_every_$index", 0).toString())
        autoDurationField.setText(p.getLong("auto_pause_duration_$index", 0L).toString())
        saveCurrent()
    }

    private fun refreshStatus() {
        if (!::status.isInitialized) return
        val state = when {
            ClickEngine.paused -> "PAUSADO"
            ClickEngine.running -> "ACTIVO"
            else -> "DETENIDO"
        }
        status.text = "$state\nClics: ${ClickEngine.completedClicks}"
        if (::pauseButton.isInitialized) {
            pauseButton.text = if (ClickEngine.paused) "REANUDAR" else "PAUSAR"
            pauseButton.isEnabled = ClickEngine.running
        }
    }

    override fun onDestroy() {
        ClickEngine.setUpdateListener("config_window", null)
        panel?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        panel = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
