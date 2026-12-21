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
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class BoomBangWindowService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private var root: LinearLayout? = null
    private var gameView: WebView? = null
    private var resizeHandle: TextView? = null
    private var minimized = false
    private var maximized = false
    private var savedWidth = 0
    private var savedHeight = 0
    private var savedX = 0
    private var savedY = 0

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Concede el permiso de ventana flotante para abrir BoomBang.", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        buildWindow()
    }

    private fun buildWindow() {
        val metrics = resources.displayMetrics
        val screenWidth = metrics.widthPixels
        val screenHeight = metrics.heightPixels
        savedWidth = (screenWidth * 0.58f).toInt().coerceAtLeast(180)
        savedHeight = screenHeight

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF111827.toInt())
            setPadding(3, 3, 3, 3)
        }

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xFF243247.toInt())
        }
        val title = TextView(this).apply {
            text = "  BOOMBANG  ⋮  MOVER"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(8, 12, 8, 12)
        }
        toolbar.addView(title, LinearLayout.LayoutParams(0, -2, 1f))

        val minimizeButton = Button(this).apply {
            text = "—"
            setOnClickListener { toggleMinimize() }
        }
        toolbar.addView(minimizeButton, LinearLayout.LayoutParams(48, -2))
        toolbar.addView(Button(this).apply {
            text = "□"
            setOnClickListener { toggleMaximize() }
        }, LinearLayout.LayoutParams(48, -2))
        toolbar.addView(Button(this).apply {
            text = "×"
            setOnClickListener { stopSelf() }
        }, LinearLayout.LayoutParams(48, -2))
        container.addView(toolbar)

        val web = WebView(this)
        gameView = web
        web.setBackgroundColor(Color.BLACK)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            javaScriptCanOpenWindowsAutomatically = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, true)
        }
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        container.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        web.loadUrl("https://www.boombang.tv/")

        val bottom = LinearLayout(this).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setBackgroundColor(0xFF243247.toInt())
        }
        val hint = TextView(this).apply {
            text = "Arrastra la esquina para cambiar el tamaño"
            textSize = 10f
            setTextColor(0xFFCBD5E1.toInt())
            setPadding(8, 4, 8, 4)
        }
        bottom.addView(hint, LinearLayout.LayoutParams(0, -2, 1f))
        val handle = TextView(this).apply {
            text = "◢"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(12, 0, 12, 4)
        }
        resizeHandle = handle
        bottom.addView(handle, LinearLayout.LayoutParams(-2, 40))
        container.addView(bottom)

        params = WindowManager.LayoutParams(
            savedWidth,
            savedHeight,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenWidth - savedWidth).coerceAtLeast(0)
            y = (screenHeight * 0.08f).toInt()
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        title.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var downX = 0f
            private var downY = 0f
            override fun onTouch(view: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        downX = event.rawX
                        downY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!maximized) {
                            params.x = (startX + event.rawX - downX).toInt().coerceIn(0, (screenWidth - params.width).coerceAtLeast(0))
                            params.y = (startY + event.rawY - downY).toInt().coerceIn(0, (screenHeight - params.height).coerceAtLeast(0))
                            windowManager.updateViewLayout(container, params)
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return true
                }
                return false
            }
        })

        handle.setOnTouchListener(object : View.OnTouchListener {
            private var startWidth = 0
            private var startHeight = 0
            private var downX = 0f
            private var downY = 0f
            override fun onTouch(view: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startWidth = params.width
                        startHeight = params.height
                        downX = event.rawX
                        downY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!maximized && !minimized) {
                            params.width = (startWidth + event.rawX - downX).toInt().coerceIn(180, screenWidth)
                            params.height = (startHeight + event.rawY - downY).toInt().coerceIn(240, screenHeight)
                            savedWidth = params.width
                            savedHeight = params.height
                            windowManager.updateViewLayout(container, params)
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return true
                }
                return false
            }
        })

        root = container
        windowManager.addView(container, params)
        startService(Intent(this, EnfasisConfigWindowService::class.java))
    }

    private fun toggleMinimize() {
        val view = root ?: return
        val web = gameView ?: return
        val handle = resizeHandle ?: return
        minimized = !minimized
        if (minimized) {
            savedWidth = params.width
            savedHeight = params.height
            web.visibility = View.GONE
            handle.visibility = View.GONE
            params.height = (48 * resources.displayMetrics.density).toInt()
        } else {
            web.visibility = View.VISIBLE
            handle.visibility = View.VISIBLE
            params.width = savedWidth
            params.height = savedHeight
        }
        windowManager.updateViewLayout(view, params)
    }

    private fun toggleMaximize() {
        val view = root ?: return
        if (minimized) toggleMinimize()
        if (!maximized) {
            savedWidth = params.width
            savedHeight = params.height
            savedX = params.x
            savedY = params.y
            params.width = resources.displayMetrics.widthPixels
            params.height = resources.displayMetrics.heightPixels
            params.x = 0
            params.y = 0
        } else {
            params.width = savedWidth
            params.height = savedHeight
            params.x = savedX
            params.y = savedY
        }
        maximized = !maximized
        windowManager.updateViewLayout(view, params)
    }

    override fun onDestroy() {
        gameView?.apply {
            stopLoading()
            loadUrl("about:blank")
            clearHistory()
            removeAllViews()
            destroy()
        }
        gameView = null
        stopService(Intent(this, EnfasisConfigWindowService::class.java))
        root?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        root = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
