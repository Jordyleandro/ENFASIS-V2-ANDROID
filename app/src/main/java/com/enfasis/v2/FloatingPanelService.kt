package com.enfasis.v2

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class FloatingPanelService : Service() {
    private lateinit var windowManager: WindowManager
    private var panel: View? = null
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var executionStatus: TextView
    private lateinit var pauseButton: Button
    private lateinit var pingStatus: TextView
    private val pingHandler = Handler(Looper.getMainLooper())
    private val pingRunnable = object : Runnable {
        override fun run() {
            if (panel == null) return
            PingMonitor.measure { latency ->
                if (panel == null || !::pingStatus.isInitialized) return@measure
                pingStatus.text = if (latency != null) {
                    "Conexión BoomBang (TCP): $latency ms"
                } else {
                    "Conexión BoomBang (TCP): sin conexión"
                }
            }
            pingHandler.postDelayed(this, 10000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Concede el permiso de ventana flotante.", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        buildPanel()
        ClickEngine.setUpdateListener("floating_panel") { updateExecutionStatus() }
        updateExecutionStatus()
        pingStatus.text = "Conexión BoomBang (TCP): midiendo..."
        pingRunnable.run()
    }

    private fun buildPanel() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 10, 12, 10)
            setBackgroundColor(0xEE182235.toInt())
        }
        val header = TextView(this).apply {
            text = "ENFASIS V2  ⋮  MOVER"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(8, 8, 8, 12)
        }
        root.addView(header)

        executionStatus = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFFFD166.toInt())
            setPadding(8, 2, 8, 10)
        }
        root.addView(executionStatus)

        pingStatus = TextView(this).apply {
            text = "Conexión BoomBang (TCP): midiendo..."
            textSize = 12f
            setTextColor(0xFF8FC7FF.toInt())
            setPadding(8, 0, 8, 10)
        }
        root.addView(pingStatus)

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(Button(this).apply {
            text = "INICIAR"
            setOnClickListener {
                val ok = ClickEngine.start(this@FloatingPanelService)
                updateExecutionStatus()
                Toast.makeText(this@FloatingPanelService,
                    if (ok) "Secuencia iniciada" else "Configura X/Y y activa Accesibilidad",
                    Toast.LENGTH_SHORT).show()
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        pauseButton = Button(this).apply {
            text = "PAUSAR"
            setOnClickListener {
                ClickEngine.togglePause()
                updateExecutionStatus()
            }
        }
        controls.addView(pauseButton, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(Button(this).apply {
            text = "DETENER"
            setOnClickListener {
                ClickEngine.stop()
                updateExecutionStatus()
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(controls)

        root.addView(Button(this).apply {
            text = "COORDENADAS"
            setOnClickListener {
                val intent = Intent(this@FloatingPanelService, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra("show_coordinates", true)
                startActivity(intent)
            }
        })
        root.addView(Button(this).apply {
            text = "ABRIR BOOMBANG.TV"
            setOnClickListener {
                try {
                    val launch = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.boombang.tv/"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launch)
                } catch (_: Exception) {
                    Toast.makeText(this@FloatingPanelService, "No hay navegador disponible.", Toast.LENGTH_SHORT).show()
                }
            }
        })
        root.addView(Button(this).apply {
            text = "CERRAR PANEL"
            setOnClickListener { stopSelf() }
        })

        val saved = getSharedPreferences("enfasis_panel", MODE_PRIVATE)
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = saved.getInt("x", 16).coerceAtLeast(0)
            y = saved.getInt("y", 180).coerceAtLeast(0)
        }

        header.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = (startX + event.rawX - touchX).toInt().coerceAtLeast(0)
                        params.y = (startY + event.rawY - touchY).toInt().coerceAtLeast(0)
                        windowManager.updateViewLayout(root, params)
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        getSharedPreferences("enfasis_panel", MODE_PRIVATE).edit()
                            .putInt("x", params.x).putInt("y", params.y).apply()
                        return true
                    }
                }
                return false
            }
        })

        panel = root
        windowManager.addView(root, params)
    }

    private fun updateExecutionStatus() {
        if (!::executionStatus.isInitialized) return
        val state = when {
            ClickEngine.paused -> "PAUSADO"
            ClickEngine.running -> "EJECUTANDO"
            else -> "DETENIDO"
        }
        executionStatus.text = "Estado: $state  |  Clics: ${ClickEngine.completedClicks}"
        if (::pauseButton.isInitialized) {
            pauseButton.text = if (ClickEngine.paused) "REANUDAR" else "PAUSAR"
            pauseButton.isEnabled = ClickEngine.running
        }
    }

    override fun onDestroy() {
        pingHandler.removeCallbacks(pingRunnable)
        ClickEngine.setUpdateListener("floating_panel", null)
        ClickEngine.stop()
        panel?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        panel = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
