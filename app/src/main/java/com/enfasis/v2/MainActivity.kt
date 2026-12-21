package com.enfasis.v2

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var coordinatePanel: LinearLayout
    private lateinit var xInput: EditText
    private lateinit var yInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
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
        root.addView(Button(this).apply {
            text = "INICIAR"
            setOnClickListener {
                val service = EnfasisAccessibilityService.instance
                if (service == null) {
                    Toast.makeText(this@MainActivity, "Activa primero la accesibilidad.", Toast.LENGTH_LONG).show()
                } else {
                    val x = xInput.text.toString().toFloatOrNull()
                    val y = yInput.text.toString().toFloatOrNull()
                    if (x == null || y == null) {
                        Toast.makeText(this@MainActivity, "Introduce coordenadas X e Y válidas.", Toast.LENGTH_SHORT).show()
                    } else {
                        service.tap(x, y) { ok ->
                            runOnUiThread {
                                Toast.makeText(this@MainActivity, if (ok) "Toque enviado." else "No se pudo completar el toque.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }, matchWidth())
        root.addView(Button(this).apply {
            text = "DETENER"
            setOnClickListener { Toast.makeText(this@MainActivity, "No hay una secuencia activa.", Toast.LENGTH_SHORT).show() }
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
        xInput = EditText(this).apply {
            hint = "Coordenada X"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(0xFFFFFFFF.toInt())
        }
        yInput = EditText(this).apply {
            hint = "Coordenada Y"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(0xFFFFFFFF.toInt())
        }
        coordinatePanel.addView(xInput, matchWidth())
        coordinatePanel.addView(yInput, matchWidth())
        root.addView(coordinatePanel, matchWidth())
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
        setContentView(root)
    }

    private fun refreshStatus() {
        val enabled = EnfasisAccessibilityService.instance != null
        val overlay = Settings.canDrawOverlays(this)
        status.text = "Accesibilidad: ${if (enabled) "ACTIVA" else "PENDIENTE"}\nVentana flotante: ${if (overlay) "PERMITIDA" else "PENDIENTE"}"
    }
    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }
    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )
}
