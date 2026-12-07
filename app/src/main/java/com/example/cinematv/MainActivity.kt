package com.example.cinematv

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var web: WebView
    private lateinit var cursor: CursorView

    private var customView: View? = null
    private var customCb: WebChromeClient.CustomViewCallback? = null
    private var cx = 0f
    private var cy = 0f

    /** true — стрілки переміщують підсвічену рамку; false — рухають курсор (кнопка Menu перемикає). */
    private var focusMode = true

    private val desktopUa =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120.0.0.0 Safari/537.36"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this)
        web = WebView(this)
        cursor = CursorView(this)
        root.addView(web, FrameLayout.LayoutParams(-1, -1))
        root.addView(cursor, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        hideSystemUi()
        setupWeb()
        applyMode()
        root.post {
            cx = root.width / 2f
            cy = root.height / 2f
            syncCursor()
        }
        web.loadUrl(BuildConfig.SITE_URL)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWeb() {
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportMultipleWindows(false)
            userAgentString = desktopUa
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, true)
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = false

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                view.evaluateJavascript(TvScript.JS, null)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                view.evaluateJavascript(TvScript.JS, null)
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                customView = view
                customCb = callback
                root.addView(view, FrameLayout.LayoutParams(-1, -1))
                web.visibility = View.GONE
                cursor.visibility = View.GONE
            }

            override fun onHideCustomView() {
                customView?.let { root.removeView(it) }
                customView = null
                customCb?.onCustomViewHidden()
                customCb = null
                web.visibility = View.VISIBLE
                applyMode()
            }
        }
        web.requestFocus()
    }

    private fun applyMode() {
        cursor.visibility = if (focusMode) View.GONE else View.VISIBLE
    }

    // ---------- Керування пультом ----------

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val down = e.action == KeyEvent.ACTION_DOWN
        val inPlayer = customView != null

        when (e.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (down) togglePlay()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (down) seek(-10)
                return true
            }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                if (down) seek(10)
                return true
            }
            KeyEvent.KEYCODE_MENU -> {
                if (down && e.repeatCount == 0 && !inPlayer) {
                    focusMode = !focusMode
                    applyMode()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (inPlayer) {
                    // Повноекранне відео: ←/→ перемотка, OK — пауза/відтворення
                    if (down && e.repeatCount == 0) {
                        when (e.keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> seek(-10)
                            KeyEvent.KEYCODE_DPAD_RIGHT -> seek(10)
                            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {}
                            else -> togglePlay()
                        }
                    }
                    return true
                }
                if (down) {
                    if (focusMode) {
                        when (e.keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> jsMove("left")
                            KeyEvent.KEYCODE_DPAD_RIGHT -> jsMove("right")
                            KeyEvent.KEYCODE_DPAD_UP -> jsMove("up")
                            KeyEvent.KEYCODE_DPAD_DOWN -> jsMove("down")
                            else -> if (e.repeatCount == 0) focusOk()
                        }
                    } else {
                        when (e.keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> moveCursor(-1, 0, e.repeatCount)
                            KeyEvent.KEYCODE_DPAD_RIGHT -> moveCursor(1, 0, e.repeatCount)
                            KeyEvent.KEYCODE_DPAD_UP -> moveCursor(0, -1, e.repeatCount)
                            KeyEvent.KEYCODE_DPAD_DOWN -> moveCursor(0, 1, e.repeatCount)
                            else -> if (e.repeatCount == 0) tapAt(cx, cy)
                        }
                    }
                }
                return true
            }
        }
        return super.dispatchKeyEvent(e)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            customView != null -> web.webChromeClient?.onHideCustomView()
            web.canGoBack() -> web.goBack()
            else -> super.onBackPressed()
        }
    }

    private fun jsMove(dir: String) {
        web.evaluateJavascript("window.__tvMove && window.__tvMove('$dir')", null)
    }

    /** OK у режимі фокуса: беремо координати виділеного елемента зі сторінки й робимо справжній дотик. */
    private fun focusOk() {
        web.evaluateJavascript("window.__tvCenter ? window.__tvCenter() : null") { r ->
            val parts = r?.trim('"')?.split(",") ?: return@evaluateJavascript
            if (parts.size == 3) {
                val k = web.width / parts[2].toFloat()
                tapAt(parts[0].toFloat() * k, parts[1].toFloat() * k)
            }
        }
    }

    private fun moveCursor(dx: Int, dy: Int, repeat: Int) {
        val step = 18f + minOf(repeat, 25) * 4f
        cx = (cx + dx * step).coerceIn(0f, root.width - 1f)
        cy = (cy + dy * step).coerceIn(0f, root.height - 1f)
        val edge = 60
        if (dy > 0 && cy > root.height - edge) web.scrollBy(0, (step * 2).toInt())
        if (dy < 0 && cy < edge) web.scrollBy(0, -(step * 2).toInt())
        syncCursor()
    }

    private fun syncCursor() {
        cursor.px = cx
        cursor.py = cy
        cursor.invalidate()
    }

    private fun tapAt(x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, x, y, 0)
        down.source = InputDevice.SOURCE_TOUCHSCREEN
        up.source = InputDevice.SOURCE_TOUCHSCREEN
        web.dispatchTouchEvent(down)
        web.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
    }

    // ---------- Керування відео через JS ----------

    private fun seek(sec: Int) = web.evaluateJavascript(
        "(function(){var v=document.querySelector('video');if(v){v.currentTime+=($sec);}})()", null
    )

    private fun togglePlay() = web.evaluateJavascript(
        "(function(){var v=document.querySelector('video');if(v){if(v.paused){v.play();}else{v.pause();}}})()",
        null
    )

    // ---------- Життєвий цикл ----------

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    override fun onPause() { super.onPause(); web.onPause() }
    override fun onResume() { super.onResume(); web.onResume() }
    override fun onDestroy() { web.destroy(); super.onDestroy() }
}
