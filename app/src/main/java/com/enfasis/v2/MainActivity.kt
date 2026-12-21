package com.enfasis.v2

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var coordinatePanel: LinearLayout
    private lateinit var xInput: EditText
    private lateinit var yInput: EditText
    private lateinit var intervalInput: EditText
    private lateinit var delayInput: EditText
    private lateinit var paceProtectionInput: CheckBox
    private lateinit var clicksInput: EditText
    private lateinit var autoPauseEveryInput: EditText
    private lateinit var autoPauseDurationInput: EditText
    private lateinit var pauseButton: Button
    private lateinit var pingStatus: TextView
    private val pingHandler = Handler(Looper.getMainLooper())
    private var pingScreenActive = false
    private val pingRunnable = object : Runnable {
        override fun run() {
            if (!pingScreenActive) return
            PingMonitor.measure { latency ->
                if (!pingScreenActive) return@measure
                pingStatus.text = if (latency != null) {
                    "Ping de conexión BoomBang (TCP): $latency ms"
                } else {
                    "Ping de conexión BoomBang (TCP): sin conexión"
                }
            }
            pingHandler.postDelayed(this, 10000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        restoreConfiguration()
        if (intent.getBooleanExtra("show_coordinates", false)) coordinatePanel.visibility = View.VISIBLE
        refreshStatus()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("show_coordinates", false) && ::coordinatePanel.isInitialized) {
            coordinatePanel.visibility = View.VISIBLE
            xInput.requestFocus()
        }
        refreshStatus()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(0xFF101522.toInt())
        }
        val title = TextView(this).apply {
            text = "SOFTWARE ENFA\$I\$ [V2]"
            textSize = 23f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFFFD166.toInt())
            setPadding(0, 18, 0, 18)
        }
        root.addView(title, matchWidth())
        root.addView(status, matchWidth())
        pingStatus = TextView(this).apply {
            text = "Ping de conexión BoomBang (TCP): midiendo..."
            textSize = 13f
            setTextColor(0xFF8FC7FF.toInt())
            setPadding(0, 0, 0, 14)
        }
        root.addView(pingStatus, matchWidth())
        root.addView(Button(this).apply {
            text = "ACTIVAR ACCESIBILIDAD"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }, matchWidth())
        root.addView(TextView(this).apply {
            text = "Intervalo entre clics (ms)"
            setTextColor(0xFFFFFFFF.toInt())
        }, matchWidth())
        intervalInput = numberField("250")
        root.addView(intervalInput, matchWidth())
        root.addView(TextView(this).apply {
            text = "Delay adicional entre clics (ms, 0 = desactivado)"
            setTextColor(0xFFFFFFFF.toInt())
        }, matchWidth())
        delayInput = numberField("0")
        root.addView(delayInput, matchWidth())
        paceProtectionInput = CheckBox(this).apply {
            text = "PROTECCIÓN DE RITMO (mínimo 500 ms y pausa cada 50 clics)"
            setTextColor(0xFFFFFFFF.toInt())
        }
        root.addView(paceProtectionInput, matchWidth())
        root.addView(TextView(this).apply {
            text = "Cantidad de clics (0 = continuo)"
            setTextColor(0xFFFFFFFF.toInt())
        }, matchWidth())
        clicksInput = numberField("0")
        root.addView(clicksInput, matchWidth())
        root.addView(TextView(this).apply {
            text = "Pausa automática: cada cuántos clics (0 = desactivada)"
            setTextColor(0xFFFFFFFF.toInt())
        }, matchWidth())
        autoPauseEveryInput = numberField("0")
        root.addView(autoPauseEveryInput, matchWidth())
        root.addView(TextView(this).apply {
            text = "Duración de pausa automática (ms, mínimo 1000)"
            setTextColor(0xFFFFFFFF.toInt())
        }, matchWidth())
        autoPauseDurationInput = numberField("0")
        root.addView(autoPauseDurationInput, matchWidth())
        root.addView(Button(this).apply {
            text = "INICIAR"
            setOnClickListener { startClicking() }
        }, matchWidth())
        pauseButton = Button(this).apply {
            text = "PAUSAR"
            setOnClickListener {
                ClickEngine.togglePause()
                refreshStatus()
            }
        }
        root.addView(pauseButton, matchWidth())
        root.addView(Button(this).apply {
            text = "DETENER"
            setOnClickListener { stopClicking() }
        }, matchWidth())
        root.addView(Button(this).apply {
            text = "COORDENADAS"
            setOnClickListener {
                coordinatePanel.visibility = if (coordinatePanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
        }, matchWidth())
        coordinatePanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.VISIBLE
            setPadding(0, 12, 0, 12)
        }
        xInput = numberField("")
        xInput.hint = "Coordenada X (px)"
        yInput = numberField("")
        yInput.hint = "Coordenada Y (px)"
        coordinatePanel.addView(xInput, matchWidth())
        coordinatePanel.addView(yInput, matchWidth())
        root.addView(coordinatePanel, matchWidth())
        root.addView(Button(this).apply {
            text = "GUARDAR COORDENADAS Y AJUSTES"
            setOnClickListener { if (saveConfiguration()) Toast.makeText(this@MainActivity, "Configuración guardada.", Toast.LENGTH_SHORT).show() }
        }, matchWidth())
        root.addView(Button(this).apply {
            text = "ABRIR BOOMBANG EN VENTANA"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Concede el permiso de ventana flotante para abrir BoomBang.", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else {
                    startService(Intent(this@MainActivity, BoomBangWindowService::class.java))
                }
            }
        }, matchWidth())
        root.addView(Button(this).apply {
            text = "ABRIR PANEL FLOTANTE"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Primero concede el permiso de ventana flotante.", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else if (saveConfiguration()) {
                    startService(Intent(this@MainActivity, FloatingPanelService::class.java))
                    Toast.makeText(this@MainActivity, "Panel flotante abierto.", Toast.LENGTH_SHORT).show()
                }
            }
        }, matchWidth())
        root.addView(TextView(this).apply {
            text = "CONFIGS — 2 PERFILES"
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 18, 0, 6)
        }, matchWidth())
        addProfileControls(root)
        root.addView(Button(this).apply {
            text = "PERMISO DE VENTANA FLOTANTE"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else {
                    Toast.makeText(this@MainActivity, "Permiso de ventana flotante concedido.", Toast.LENGTH_SHORT).show()
                }
            }
        }, matchWidth())
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun restoreConfiguration() {
        val prefs = getSharedPreferences("enfasis_config", MODE_PRIVATE)
        val x = prefs.getFloat("x", -1f)
        val y = prefs.getFloat("y", -1f)
        if (x >= 0f) xInput.setText(x.toString())
        if (y >= 0f) yInput.setText(y.toString())
        intervalInput.setText(prefs.getLong("interval", 250L).toString())
        delayInput.setText(prefs.getLong("delay_ms", 0L).toString())
        paceProtectionInput.isChecked = prefs.getBoolean("pace_protection", false)
        clicksInput.setText(prefs.getInt("count", 0).toString())
        autoPauseEveryInput.setText(prefs.getInt("auto_pause_every", 0).toString())
        autoPauseDurationInput.setText(prefs.getLong("auto_pause_duration", 0L).toString())
    }

    private fun saveConfiguration(): Boolean {
        val x = xInput.text.toString().toFloatOrNull()
        val y = yInput.text.toString().toFloatOrNull()
        val interval = intervalInput.text.toString().toLongOrNull()
        val delay = delayInput.text.toString().toLongOrNull()
        val count = clicksInput.text.toString().toIntOrNull()
        val pauseEvery = autoPauseEveryInput.text.toString().toIntOrNull()
        val pauseDuration = autoPauseDurationInput.text.toString().toLongOrNull()
        if (x == null || y == null) {
            Toast.makeText(this, "Introduce coordenadas X e Y válidas.", Toast.LENGTH_LONG).show()
            return false
        }
        val displayMetrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(displayMetrics)
        val coordinatesValid = x.isFinite() && y.isFinite() &&
            x >= 0f && y >= 0f &&
            x < displayMetrics.widthPixels && y < displayMetrics.heightPixels

        if (!coordinatesValid || interval == null || delay == null || count == null ||
            pauseEvery == null || pauseDuration == null ||
            interval !in 50L..60000L || delay !in 0L..60000L || count < 0 ||
            pauseEvery < 0 || pauseDuration !in 0L..600000L ||
            (pauseEvery > 0 && pauseDuration < 1000L)) {
            Toast.makeText(
                this,
                "Revisa X/Y: deben estar dentro de la pantalla (${displayMetrics.widthPixels} × ${displayMetrics.heightPixels} px). También revisa intervalo, cantidad y pausa automática.",
                Toast.LENGTH_LONG
            ).show()
            return false
        }
        getSharedPreferences("enfasis_config", MODE_PRIVATE).edit()
            .putFloat("x", x).putFloat("y", y)
            .putLong("interval", interval).putLong("delay_ms", delay)
            .putBoolean("pace_protection", paceProtectionInput.isChecked).putInt("count", count)
            .putInt("auto_pause_every", pauseEvery)
            .putLong("auto_pause_duration", pauseDuration).apply()
        return true
    }

    private fun addProfileControls(root: LinearLayout) {
        for (index in 1..2) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(Button(this).apply {
                text = "CARGAR $index"
                setOnClickListener { loadProfile(index) }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Button(this).apply {
                text = "GUARDAR $index"
                setOnClickListener { saveProfile(index) }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            root.addView(row, matchWidth())
        }
    }

    private fun saveProfile(index: Int) {
        if (!saveConfiguration()) return
        val prefs = getSharedPreferences("enfasis_config", MODE_PRIVATE)
        getSharedPreferences("enfasis_profiles", MODE_PRIVATE).edit()
            .putFloat("x_$index", prefs.getFloat("x", -1f))
            .putFloat("y_$index", prefs.getFloat("y", -1f))
            .putLong("interval_$index", prefs.getLong("interval", 250L))
            .putLong("delay_ms_$index", prefs.getLong("delay_ms", 0L))
            .putBoolean("pace_protection_$index", prefs.getBoolean("pace_protection", false))
            .putInt("count_$index", prefs.getInt("count", 0))
            .putInt("auto_pause_every_$index", prefs.getInt("auto_pause_every", 0))
            .putLong("auto_pause_duration_$index", prefs.getLong("auto_pause_duration", 0L))
            .putBoolean("saved_$index", true)
            .apply()
        Toast.makeText(this, "CONFIG[$index] guardada.", Toast.LENGTH_SHORT).show()
    }

    private fun loadProfile(index: Int) {
        val profiles = getSharedPreferences("enfasis_profiles", MODE_PRIVATE)
        if (!profiles.getBoolean("saved_$index", false)) {
            Toast.makeText(this, "CONFIG[$index] todavía no está guardada.", Toast.LENGTH_SHORT).show()
            return
        }
        val x = profiles.getFloat("x_$index", -1f)
        val y = profiles.getFloat("y_$index", -1f)
        val interval = profiles.getLong("interval_$index", 250L)
        val delay = profiles.getLong("delay_ms_$index", 0L)
        val count = profiles.getInt("count_$index", 0)
        val pauseEvery = profiles.getInt("auto_pause_every_$index", 0)
        val pauseDuration = profiles.getLong("auto_pause_duration_$index", 0L)
        xInput.setText(x.toString())
        yInput.setText(y.toString())
        intervalInput.setText(interval.toString())
        delayInput.setText(delay.toString())
        paceProtectionInput.isChecked = profiles.getBoolean("pace_protection_$index", false)
        clicksInput.setText(count.toString())
        autoPauseEveryInput.setText(pauseEvery.toString())
        autoPauseDurationInput.setText(pauseDuration.toString())
        saveConfiguration()
        Toast.makeText(this, "CONFIG[$index] cargada.", Toast.LENGTH_SHORT).show()
    }

    private fun numberField(value: String): EditText = EditText(this).apply {
        inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        setText(value)
        setTextColor(0xFFFFFFFF.toInt())
        setHintTextColor(0xFFAAAAAA.toInt())
    }

    private fun startClicking() {
        if (EnfasisAccessibilityService.instance == null) {
            Toast.makeText(this, "Activa primero el servicio de accesibilidad.", Toast.LENGTH_LONG).show()
            return
        }
        if (!saveConfiguration()) return
        val started = ClickEngine.start(this)
        if (!started) {
            Toast.makeText(this, "No se pudo iniciar. Revisa las coordenadas y Accesibilidad.", Toast.LENGTH_LONG).show()
        }
        refreshStatus()
    }

    private fun stopClicking() {
        ClickEngine.stop()
        refreshStatus()
        Toast.makeText(this, "Secuencia detenida. Clics: ${ClickEngine.completedClicks}", Toast.LENGTH_SHORT).show()
    }

    private fun refreshStatus() {
        if (!::status.isInitialized) return
        val enabled = EnfasisAccessibilityService.instance != null
        val overlay = Settings.canDrawOverlays(this)
        val state = when {
            ClickEngine.paused -> "PAUSADO"
            ClickEngine.running -> "EJECUTANDO"
            else -> "DETENIDO"
        }
        status.text = "Accesibilidad: ${if (enabled) "ACTIVA" else "PENDIENTE"}\n" +
            "Ventana flotante: ${if (overlay) "PERMITIDA" else "PENDIENTE"}\n" +
            "Estado: $state | Clics: ${ClickEngine.completedClicks}"
        if (::pauseButton.isInitialized) {
            pauseButton.text = if (ClickEngine.paused) "REANUDAR" else "PAUSAR"
            pauseButton.isEnabled = ClickEngine.running
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) {
            ClickEngine.setUpdateListener("main_activity") { refreshStatus() }
            refreshStatus()
            pingScreenActive = true
            pingRunnable.run()
        }
    }

    override fun onPause() {
        pingScreenActive = false
        pingHandler.removeCallbacks(pingRunnable)
        ClickEngine.setUpdateListener("main_activity", null)
        super.onPause()
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )
}
