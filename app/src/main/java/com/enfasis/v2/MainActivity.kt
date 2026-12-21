package com.enfasis.v2

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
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
    private lateinit var clicksInput: EditText
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var completedClicks = 0
    private var targetClicks = 0
    private var intervalMs = 250L
    private var targetX = 0f
    private var targetY = 0f
    private val clickTask = Runnable { performNextClick() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        if (intent.getBooleanExtra("show_coordinates", false)) coordinatePanel.visibility = View.VISIBLE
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
            text = "Cantidad de clics (0 = continuo)"
            setTextColor(0xFFFFFFFF.toInt())
        }, matchWidth())
        clicksInput = numberField("0")
        root.addView(clicksInput, matchWidth())
        root.addView(Button(this).apply {
            text = "INICIAR"
            setOnClickListener { startClicking() }
        }, matchWidth())
        root.addView(Button(this).apply {
            text = "DETENER"
            setOnClickListener { stopClicking("Detenido por el usuario.") }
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
            text = "ABRIR PANEL FLOTANTE"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Primero concede el permiso de ventana flotante.", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else {
                    if (saveOverlayConfiguration()) {
                        startService(Intent(this@MainActivity, FloatingPanelService::class.java))
                        Toast.makeText(this@MainActivity, "Panel flotante abierto.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }, matchWidth())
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

    private fun saveOverlayConfiguration(): Boolean {
        val x = xInput.text.toString().toFloatOrNull()
        val y = yInput.text.toString().toFloatOrNull()
        val interval = intervalInput.text.toString().toLongOrNull()
        val count = clicksInput.text.toString().toIntOrNull()
        if (x == null || y == null || interval == null || count == null || x < 0f || y < 0f || interval !in 50L..60000L || count < 0) {
            Toast.makeText(this, "Completa X/Y, intervalo y cantidad antes de abrir el panel.", Toast.LENGTH_LONG).show()
            return false
        }
        getSharedPreferences("enfasis_config", MODE_PRIVATE).edit()
            .putFloat("x", x).putFloat("y", y)
            .putLong("interval", interval).putInt("count", count).apply()
        return true
    }

    private fun numberField(value: String): EditText = EditText(this).apply {
        inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        setText(value)
        setTextColor(0xFFFFFFFF.toInt())
        setHintTextColor(0xFFAAAAAA.toInt())
    }

    private fun startClicking() {
        if (running) return
        if (EnfasisAccessibilityService.instance == null) {
            Toast.makeText(this, "Activa primero el servicio de accesibilidad.", Toast.LENGTH_LONG).show()
            return
        }
        val x = xInput.text.toString().toFloatOrNull()
        val y = yInput.text.toString().toFloatOrNull()
        val interval = intervalInput.text.toString().toLongOrNull()
        val count = clicksInput.text.toString().toIntOrNull()
        if (x == null || y == null || interval == null || count == null ||
            x < 0f || y < 0f || interval < 50L || interval > 60000L || count < 0) {
            Toast.makeText(this, "Revisa X/Y, intervalo (50–60000 ms) y cantidad (0 o más).", Toast.LENGTH_LONG).show()
            return
        }
        targetX = x
        targetY = y
        getSharedPreferences("enfasis_config", MODE_PRIVATE).edit()
            .putFloat("x", x).putFloat("y", y)
            .putLong("interval", interval).putInt("count", count).apply()
        intervalMs = interval
        targetClicks = count
        completedClicks = 0
        running = true
        refreshStatus()
        performNextClick()
    }

    private fun performNextClick() {
        if (!running) return
        val service = EnfasisAccessibilityService.instance
        if (service == null) {
            stopClicking("Servicio de accesibilidad desconectado.")
            return
        }
        if (targetClicks > 0 && completedClicks >= targetClicks) {
            stopClicking("Secuencia completada.")
            return
        }
        service.tap(targetX, targetY) { success ->
            runOnUiThread {
                if (!running) return@runOnUiThread
                if (!success) {
                    stopClicking("Android canceló el gesto.")
                    return@runOnUiThread
                }
                completedClicks++
                refreshStatus()
                if (targetClicks > 0 && completedClicks >= targetClicks) {
                    stopClicking("Secuencia completada.")
                } else {
                    handler.postDelayed(clickTask, intervalMs)
                }
            }
        }
    }

    private fun stopClicking(message: String) {
        handler.removeCallbacks(clickTask)
        val wasRunning = running
        running = false
        refreshStatus()
        if (wasRunning) Toast.makeText(this, "$message Clics: $completedClicks", Toast.LENGTH_SHORT).show()
    }

    private fun refreshStatus() {
        val enabled = EnfasisAccessibilityService.instance != null
        val overlay = Settings.canDrawOverlays(this)
        status.text = "Accesibilidad: ${if (enabled) "ACTIVA" else "PENDIENTE"}\n" +
            "Ventana flotante: ${if (overlay) "PERMITIDA" else "PENDIENTE"}\n" +
            "Estado: ${if (running) "EJECUTANDO" else "DETENIDO"} | Clics: $completedClicks"
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        running = false
        super.onDestroy()
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )
}
