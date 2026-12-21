package com.enfasis.v2

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class EnfasisConfigWindowService : Service() {
    private lateinit var wm: WindowManager
    private var panel: FrameLayout? = null
    private var bubble: View? = null
    private var coordinateMarker: View? = null
    private var coordinateToolbar: View? = null
    private var coordinateMarkerParams: WindowManager.LayoutParams? = null
    private var coordinateToolbarParams: WindowManager.LayoutParams? = null
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var status: TextView
    private lateinit var pauseButton: Button
    private lateinit var xField: EditText
    private lateinit var yField: EditText
    private lateinit var intervalField: EditText
    private lateinit var delayField: EditText
    private lateinit var clicksField: EditText
    private lateinit var autoEveryField: EditText
    private lateinit var autoDurationField: EditText
    private var body: View? = null
    private var resizeHandle: TextView? = null
    private var minimized = false
    private var savedWidth = 0
    private var savedHeight = 0
    private var savedX = 0
    private var savedY = 0

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Concede el permiso de ventana flotante.", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        buildPanel()
        loadCurrent()
        ClickEngine.setUpdateListener("config_window") { refreshStatus() }
        refreshStatus()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun buildPanel() {
        val dm = resources.displayMetrics
        savedWidth = (dm.widthPixels * 0.82f).toInt().coerceIn(dp(260), dm.widthPixels)
        savedHeight = (dm.heightPixels * 0.72f).toInt().coerceIn(dp(320), dm.heightPixels)
        val root = FrameLayout(this).apply { setBackgroundColor(0xF0182235.toInt()) }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(7), dp(6), dp(7), dp(6))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xFF26364D.toInt())
            setPadding(dp(5), dp(2), dp(3), dp(2))
        }
        val heading = TextView(this).apply {
            text = "ENFASIS V2   ⋮   MOVER"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(dp(7), dp(9), dp(5), dp(9))
        }
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(makeHeaderButton("—") { minimizePanel() }, LinearLayout.LayoutParams(dp(44), dp(42)))
        header.addView(makeHeaderButton("×") { stopSelf() }, LinearLayout.LayoutParams(dp(44), dp(42)))
        column.addView(header)
        makeDraggable(header, root)

        status = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFFFD166.toInt())
            setPadding(dp(6), dp(7), dp(6), dp(7))
        }
        column.addView(status)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = true
        }
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(10))
        }
        xField = addField(fields, "COORDENADA X (px)", "0")
        yField = addField(fields, "COORDENADA Y (px)", "0")
        intervalField = addField(fields, "INTERVALO (ms)", "250")
        delayField = addField(fields, "DELAY ADICIONAL (ms)", "0")
        clicksField = addField(fields, "CANTIDAD DE CLICS (0 = continuo)", "0")
        autoEveryField = addField(fields, "PAUSA AUTOMÁTICA CADA N CLICS", "0")
        autoDurationField = addField(fields, "DURACIÓN DE PAUSA (ms)", "0")
        fields.addView(makeButton("GUARDAR AJUSTES") { saveCurrent() })
        fields.addView(makeButton("INICIAR") {
            if (saveCurrent()) {
                val ok = ClickEngine.start(this)
                Toast.makeText(this, if (ok) "ENFASIS iniciado" else "Activa Accesibilidad y revisa X/Y", Toast.LENGTH_LONG).show()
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
        fields.addView(makeButton("SELECCIONAR PUNTO EN PANTALLA") {
            showCoordinatePicker()
        })
        fields.addView(makeButton("CARGAR CONFIG[1]") { loadProfile(1) })
        fields.addView(makeButton("GUARDAR CONFIG[1]") { saveProfile(1) })
        fields.addView(makeButton("CARGAR CONFIG[2]") { loadProfile(2) })
        fields.addView(makeButton("GUARDAR CONFIG[2]") { saveProfile(2) })
        scroll.addView(fields)
        body = scroll
        column.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val resize = TextView(this).apply {
            text = "◢"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(0xFF354A65.toInt())
            contentDescription = "Cambiar tamaño del panel"
            setPadding(dp(8), 0, dp(8), 0)
        }
        resizeHandle = resize
        val resizeLp = FrameLayout.LayoutParams(dp(38), dp(34), Gravity.BOTTOM or Gravity.END)
        root.addView(column, FrameLayout.LayoutParams(-1, -1))
        root.addView(resize, resizeLp)
        resize.setOnTouchListener(makeResizeListener(root))

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        params = WindowManager.LayoutParams(
            savedWidth, savedHeight, type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(10)
            y = dp(45)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        panel = root
        wm.addView(root, params)
    }

    private fun makeHeaderButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 18f
        setPadding(0, 0, 0, 0)
        setOnClickListener { action() }
    }

    private fun addField(parent: LinearLayout, label: String, initial: String): EditText {
        parent.addView(TextView(this).apply {
            text = label
            textSize = 11f
            setTextColor(0xFFDCE6F2.toInt())
            setPadding(dp(3), dp(5), dp(2), 0)
        })
        return EditText(this).apply {
            setSingleLine(true)
            textSize = 14f
            setText(initial)
            setTextColor(Color.WHITE)
            setHintTextColor(0xFFAAAAAA.toInt())
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            parent.addView(this, LinearLayout.LayoutParams(-1, dp(46)))
        }
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 12f
        setOnClickListener { action() }
    }

    private fun makeDraggable(handle: View, view: View) {
        handle.setOnTouchListener(object : View.OnTouchListener {
            private var downX = 0f
            private var downY = 0f
            private var originX = 0
            private var originY = 0
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX; downY = event.rawY
                        originX = params.x; originY = params.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val maxX = (resources.displayMetrics.widthPixels - params.width).coerceAtLeast(0)
                        val maxY = (resources.displayMetrics.heightPixels - params.height).coerceAtLeast(0)
                        params.x = (originX + event.rawX - downX).toInt().coerceIn(0, maxX)
                        params.y = (originY + event.rawY - downY).toInt().coerceIn(0, maxY)
                        wm.updateViewLayout(view, params)
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return true
                }
                return true
            }
        })
    }

    private fun makeResizeListener(view: View) = View.OnTouchListener { _, event ->
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                resizeStartWidth = params.width
                resizeStartHeight = params.height
                resizeDownX = event.rawX
                resizeDownY = event.rawY
                true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!minimized) {
                    val dm = resources.displayMetrics
                    params.width = (resizeStartWidth + event.rawX - resizeDownX).toInt().coerceIn(dp(260), dm.widthPixels)
                    params.height = (resizeStartHeight + event.rawY - resizeDownY).toInt().coerceIn(dp(320), dm.heightPixels)
                    savedWidth = params.width
                    savedHeight = params.height
                    wm.updateViewLayout(view, params)
                }
                true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
            else -> true
        }
    }

    private var resizeStartWidth = 0
    private var resizeStartHeight = 0
    private var resizeDownX = 0f
    private var resizeDownY = 0f

    private fun minimizePanel() {
        val root = panel ?: return
        if (minimized) return
        savedWidth = params.width
        savedHeight = params.height
        savedX = params.x
        savedY = params.y
        wm.removeView(root)
        panel = null
        val mini = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), dp(4), dp(5), dp(4))
            setBackgroundColor(0xEE26364D.toInt())
        }
        val startMini = Button(this).apply {
            text = "INICIAR"
            textSize = 10f
            isAllCaps = false
            setPadding(dp(3), 0, dp(3), 0)
            setOnClickListener {
                if (saveCurrent()) {
                    val ok = ClickEngine.start(this@EnfasisConfigWindowService)
                    Toast.makeText(
                        this@EnfasisConfigWindowService,
                        if (ok) "ENFASIS iniciado" else "Activa Accesibilidad y revisa X/Y",
                        Toast.LENGTH_LONG
                    ).show()
                    refreshStatus()
                }
            }
        }
        val stopMini = Button(this).apply {
            text = "DETENER"
            textSize = 10f
            isAllCaps = false
            setPadding(dp(3), 0, dp(3), 0)
            setOnClickListener {
                ClickEngine.stop()
                refreshStatus()
            }
        }
        val openMini = Button(this).apply {
            text = "ABRIR"
            textSize = 10f
            isAllCaps = false
            setPadding(dp(3), 0, dp(3), 0)
            setOnClickListener { restorePanel() }
        }
        mini.addView(startMini, LinearLayout.LayoutParams(0, -1, 1f))
        mini.addView(stopMini, LinearLayout.LayoutParams(0, -1, 1f))
        mini.addView(openMini, LinearLayout.LayoutParams(0, -1, 1f))
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val miniParams = WindowManager.LayoutParams(
            dp(270), dp(54), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }
        bubble = mini
        wm.addView(mini, miniParams)
        minimized = true
    }

    private fun restorePanel() {
        val mini = bubble ?: return
        try { wm.removeView(mini) } catch (_: IllegalArgumentException) { }
        bubble = null
        val root = buildPanelViewAgain()
        panel = root
        params.width = savedWidth
        params.height = savedHeight
        params.x = savedX
        params.y = savedY
        wm.addView(root, params)
        minimized = false
    }

    private fun buildPanelViewAgain(): FrameLayout {
        // Rebuild the same controls while preserving the values currently displayed.
        val values = listOf(
            xField.text.toString(), yField.text.toString(), intervalField.text.toString(),
            delayField.text.toString(), clicksField.text.toString(), autoEveryField.text.toString(),
            autoDurationField.text.toString()
        )
        val root = FrameLayout(this).apply { setBackgroundColor(0xF0182235.toInt()) }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(7), dp(6), dp(7), dp(6)) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(0xFF26364D.toInt()) }
        val heading = TextView(this).apply { text = "ENFASIS V2   ⋮   MOVER"; textSize = 15f; setTextColor(Color.WHITE); setPadding(dp(7), dp(9), dp(5), dp(9)) }
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(makeHeaderButton("—") { minimizePanel() }, LinearLayout.LayoutParams(dp(44), dp(42)))
        header.addView(makeHeaderButton("×") { stopSelf() }, LinearLayout.LayoutParams(dp(44), dp(42)))
        column.addView(header); makeDraggable(header, root)
        status = TextView(this).apply { textSize = 13f; setTextColor(0xFFFFD166.toInt()); setPadding(dp(6), dp(7), dp(6), dp(7)) }
        column.addView(status)
        val scroll = ScrollView(this)
        val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(2), dp(4), dp(10)) }
        xField = addField(fields, "COORDENADA X (px)", values[0])
        yField = addField(fields, "COORDENADA Y (px)", values[1])
        intervalField = addField(fields, "INTERVALO (ms)", values[2])
        delayField = addField(fields, "DELAY ADICIONAL (ms)", values[3])
        clicksField = addField(fields, "CANTIDAD DE CLICS (0 = continuo)", values[4])
        autoEveryField = addField(fields, "PAUSA AUTOMÁTICA CADA N CLICS", values[5])
        autoDurationField = addField(fields, "DURACIÓN DE PAUSA (ms)", values[6])
        fields.addView(makeButton("GUARDAR AJUSTES") { saveCurrent() })
        fields.addView(makeButton("INICIAR") { if (saveCurrent()) ClickEngine.start(this).also { refreshStatus() } })
        pauseButton = makeButton("PAUSAR") { ClickEngine.togglePause(); refreshStatus() }
        fields.addView(pauseButton)
        fields.addView(makeButton("DETENER") { ClickEngine.stop(); refreshStatus() })
        fields.addView(makeButton("SELECCIONAR PUNTO EN PANTALLA") {
            showCoordinatePicker()
        })
        fields.addView(makeButton("CARGAR CONFIG[1]") { loadProfile(1) })
        fields.addView(makeButton("GUARDAR CONFIG[1]") { saveProfile(1) })
        fields.addView(makeButton("CARGAR CONFIG[2]") { loadProfile(2) })
        fields.addView(makeButton("GUARDAR CONFIG[2]") { saveProfile(2) })
        scroll.addView(fields); column.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val resize = TextView(this).apply { text = "◢"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setBackgroundColor(0xFF354A65.toInt()) }
        root.addView(column, FrameLayout.LayoutParams(-1, -1))
        root.addView(resize, FrameLayout.LayoutParams(dp(38), dp(34), Gravity.BOTTOM or Gravity.END))
        resizeHandle = resize
        resize.setOnTouchListener(makeResizeListener(root))
        refreshStatus()
        return root
    }

    private fun showCoordinatePicker() {
        if (coordinateMarker != null) return
        panel?.visibility = View.GONE
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val dm = resources.displayMetrics
        val markerSize = dp(54)
        val marker = TextView(this).apply {
            text = "✚"
            textSize = 32f
            gravity = Gravity.CENTER
            setTextColor(Color.YELLOW)
            setBackgroundColor(0xAA26364D.toInt())
            elevation = dp(8).toFloat()
            contentDescription = "Arrastra esta mira al punto donde quieres hacer clic"
        }
        val markerLp = WindowManager.LayoutParams(
            markerSize, markerSize, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (resources.displayMetrics.widthPixels / 2) - markerSize / 2
            y = (resources.displayMetrics.heightPixels / 2) - markerSize / 2
        }
        marker.setOnTouchListener(object : View.OnTouchListener {
            private var downRawX = 0f
            private var downRawY = 0f
            private var startX = 0
            private var startY = 0
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startX = markerLp.x
                        startY = markerLp.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val maxX = (resources.displayMetrics.widthPixels - markerSize).coerceAtLeast(0)
                        val maxY = (resources.displayMetrics.heightPixels - markerSize).coerceAtLeast(0)
                        markerLp.x = (startX + event.rawX - downRawX).toInt().coerceIn(0, maxX)
                        markerLp.y = (startY + event.rawY - downRawY).toInt().coerceIn(0, maxY)
                        try { wm.updateViewLayout(marker, markerLp) } catch (_: Exception) { }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return true
                }
                return true
            }
        })
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(4), dp(6), dp(4))
            setBackgroundColor(0xEE26364D.toInt())
        }
        toolbar.addView(makeButton("GUARDAR PUNTO") {
            val px = (markerLp.x + markerSize / 2).toFloat()
            val py = (markerLp.y + markerSize / 2).toFloat()
            xField.setText(px.toInt().toString())
            yField.setText(py.toInt().toString())
            getSharedPreferences("enfasis_config", MODE_PRIVATE).edit()
                .putFloat("x", px).putFloat("y", py).apply()
            closeCoordinatePicker()
            Toast.makeText(this, "Punto guardado: X=${'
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
        Toast.makeText(this, "CONFIG[$index] guardada.", Toast.LENGTH_SHORT).show()
    }

    private fun loadProfile(index: Int) {
        val p = getSharedPreferences("enfasis_profiles", MODE_PRIVATE)
        if (!p.getBoolean("saved_$index", false)) {
            Toast.makeText(this, "CONFIG[$index] todavía no está guardada.", Toast.LENGTH_SHORT).show()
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
            ClickEngine.running -> "EJECUTANDO"
            else -> "DETENIDO"
        }
        status.text = "$state  |  CLICS: ${ClickEngine.completedClicks}"
        if (::pauseButton.isInitialized) {
            pauseButton.text = if (ClickEngine.paused) "REANUDAR" else "PAUSAR"
            pauseButton.isEnabled = ClickEngine.running
        }
    }

    override fun onDestroy() {
        ClickEngine.setUpdateListener("config_window", null)
        panel?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        bubble?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        coordinateMarker?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        coordinateToolbar?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        panel = null
        bubble = null
        coordinateMarker = null
        coordinateToolbar = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}}{px.toInt()}  Y=${'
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
        Toast.makeText(this, "CONFIG[$index] guardada.", Toast.LENGTH_SHORT).show()
    }

    private fun loadProfile(index: Int) {
        val p = getSharedPreferences("enfasis_profiles", MODE_PRIVATE)
        if (!p.getBoolean("saved_$index", false)) {
            Toast.makeText(this, "CONFIG[$index] todavía no está guardada.", Toast.LENGTH_SHORT).show()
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
            ClickEngine.running -> "EJECUTANDO"
            else -> "DETENIDO"
        }
        status.text = "$state  |  CLICS: ${ClickEngine.completedClicks}"
        if (::pauseButton.isInitialized) {
            pauseButton.text = if (ClickEngine.paused) "REANUDAR" else "PAUSAR"
            pauseButton.isEnabled = ClickEngine.running
        }
    }

    override fun onDestroy() {
        ClickEngine.setUpdateListener("config_window", null)
        panel?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        bubble?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        panel = null
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}}{py.toInt()}", Toast.LENGTH_LONG).show()
        }, LinearLayout.LayoutParams(dp(150), dp(52)))
        toolbar.addView(makeButton("CANCELAR") { closeCoordinatePicker() }, LinearLayout.LayoutParams(dp(120), dp(52)))
        val toolbarLp = WindowManager.LayoutParams(
            dp(280), dp(60), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(30)
        }
        coordinateMarker = marker
        coordinateToolbar = toolbar
        coordinateMarkerParams = markerLp
        coordinateToolbarParams = toolbarLp
        try {
            wm.addView(marker, markerLp)
            wm.addView(toolbar, toolbarLp)
        } catch (e: Exception) {
            closeCoordinatePicker()
            Toast.makeText(this, "No se pudo abrir el selector. Revisa el permiso de ventana flotante.", Toast.LENGTH_LONG).show()
        }
    }

    private fun closeCoordinatePicker() {
        coordinateMarker?.let { try { wm.removeView(it) } catch (_: Exception) { } }
        coordinateToolbar?.let { try { wm.removeView(it) } catch (_: Exception) { } }
        coordinateMarker = null
        coordinateToolbar = null
        coordinateMarkerParams = null
        coordinateToolbarParams = null
        panel?.visibility = View.VISIBLE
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
        Toast.makeText(this, "CONFIG[$index] guardada.", Toast.LENGTH_SHORT).show()
    }

    private fun loadProfile(index: Int) {
        val p = getSharedPreferences("enfasis_profiles", MODE_PRIVATE)
        if (!p.getBoolean("saved_$index", false)) {
            Toast.makeText(this, "CONFIG[$index] todavía no está guardada.", Toast.LENGTH_SHORT).show()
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
            ClickEngine.running -> "EJECUTANDO"
            else -> "DETENIDO"
        }
        status.text = "$state  |  CLICS: ${ClickEngine.completedClicks}"
        if (::pauseButton.isInitialized) {
            pauseButton.text = if (ClickEngine.paused) "REANUDAR" else "PAUSAR"
            pauseButton.isEnabled = ClickEngine.running
        }
    }

    override fun onDestroy() {
        ClickEngine.setUpdateListener("config_window", null)
        panel?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        bubble?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        panel = null
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}