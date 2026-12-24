package com.arii.fatearchitect

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebChromeClient.FileChooserParams
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import android.widget.Toast
import java.io.ByteArrayInputStream
import java.io.File

/**
 * «Архитектор Судьбы» — Android-приложение на Kotlin.
 *
 * Игровой контент (тот же самый HTML/CSS/JS-билд 1:1, со встроенными шрифтами)
 * лежит в assets/index.html и отдаётся WebView через локальный https-origin
 * appassets.androidplatform.net — это даёт стабильный localStorage, работу
 * Web Audio/вибрации и полную автономность без интернета.
 */
class MainActivity : Activity() {

    companion object {
        private const val HOST = "https://appassets.androidplatform.net/"
        private const val PAGE_URL = HOST + "index.html"
        private const val REQ_FILE = 4101
        private const val TAG = "FateArchitect"
    }

    private lateinit var web: WebView
    private lateinit var splash: View
    private lateinit var splashBar: ProgressBar
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var injected = false
    private var splashHidden = false
    private var lastBackPress = 0L

    private val pageBytes: ByteArray by lazy {
        assets.open("index.html").readBytes()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        setContentView(R.layout.activity_main)

        web = findViewById(R.id.web)
        splash = findViewById(R.id.splash)
        splashBar = findViewById(R.id.splash_bar)

        setupWebView()
        applyFullscreen()
        web.loadUrl(PAGE_URL)
    }

    private fun setupWebView() {
        val s = web.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.allowFileAccess = false
        s.allowContentAccess = true
        s.loadsImagesAutomatically = true
        s.mediaPlaybackRequiresUserGesture = false
        s.javaScriptCanOpenWindowsAutomatically = false
        s.setSupportMultipleWindows(false)
        s.setSupportZoom(false)
        s.builtInZoomControls = false
        s.displayZoomControls = false
        s.textZoom = 100
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.setBackgroundColor(Color.parseColor("#07090F"))
        web.setBackgroundColor(Color.parseColor("#07090F"))
        web.overScrollMode = View.OVER_SCROLL_NEVER

        web.addJavascriptInterface(GameBridge(), "AndroidGame")

        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val url = request?.url?.toString() ?: return null
                if (url.startsWith(HOST)) {
                    val path = url.substring(HOST.length)
                        .substringBefore('?')
                        .substringBefore('#')
                        .trimStart('/')
                    if (path.isEmpty() || path == "index.html") {
                        return WebResourceResponse(
                            "text/html",
                            "utf-8",
                            200,
                            "OK",
                            mapOf("Cache-Control" to "no-store"),
                            ByteArrayInputStream(pageBytes)
                        )
                    }
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        404,
                        "Not Found",
                        emptyMap(),
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                return WebResourceResponse(
                    "text/plain",
                    "utf-8",
                    403,
                    "Forbidden",
                    emptyMap(),
                    ByteArrayInputStream(ByteArray(0))
                )
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return true
                return !url.startsWith(HOST)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (!injected) {
                    injected = true
                    view?.evaluateJavascript(COMPAT_JS, null)
                    hideSplash()
                }
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                splashBar.progress = newProgress
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                val m = consoleMessage ?: return true
                Log.d(TAG, m.message() + " (" + m.sourceId() + ":" + m.lineNumber() + ")")
                return true
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = filePathCallback
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                return try {
                    startActivityForResult(
                        Intent.createChooser(intent, "Выберите файл сохранения"),
                        REQ_FILE
                    )
                    true
                } catch (e: Exception) {
                    fileCallback = null
                    false
                }
            }
        }
    }

    private fun hideSplash() {
        if (splashHidden) return
        splashHidden = true
        splash.animate()
            .alpha(0f)
            .setDuration(260L)
            .withEndAction { splash.visibility = View.GONE }
            .start()
    }

    private fun applyFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            val c = window.insetsController
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                c.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyFullscreen()
    }

    override fun onResume() {
        super.onResume()
        if (::web.isInitialized) web.onResume()
        applyFullscreen()
    }

    override fun onPause() {
        if (::web.isInitialized) {
            try {
                web.evaluateJavascript(
                    "try{if(typeof save==='function')save();}catch(e){}",
                    null
                )
            } catch (_: Exception) {
            }
            web.onPause()
        }
        super.onPause()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_FILE) {
            val cb = fileCallback
            fileCallback = null
            if (cb != null) {
                val uri = if (resultCode == RESULT_OK) data?.data else null
                cb.onReceiveValue(if (uri != null) arrayOf(uri) else null)
            }
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!::web.isInitialized) {
            super.onBackPressed()
            return
        }
        web.evaluateJavascript(
            "(function(){try{return !!(window.__androidBack&&window.__androidBack());}catch(e){return false;}})()"
        ) { res ->
            if (res == "true") return@evaluateJavascript
            val now = SystemClock.uptimeMillis()
            if (now - lastBackPress < 2000L) {
                finish()
            } else {
                lastBackPress = now
                Toast.makeText(this, R.string.exit_hint, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        if (::web.isInitialized) {
            fileCallback?.onReceiveValue(null)
            fileCallback = null
            web.removeJavascriptInterface("AndroidGame")
            web.destroy()
        }
        super.onDestroy()
    }

    /** Нативный мост для экспорта/импорта сохранений из WebView. */
    inner class GameBridge {

        @JavascriptInterface
        fun copyText(text: String) {
            runOnUiThread {
                try {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Архитектор Судьбы", text))
                } catch (_: Exception) {
                }
            }
        }

        @JavascriptInterface
        fun saveFile(name: String, content: String): String {
            val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifEmpty { "fate-architect.json" }
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safe)
                        put(MediaStore.Downloads.MIME_TYPE, "application/json")
                        put(
                            MediaStore.Downloads.RELATIVE_PATH,
                            Environment.DIRECTORY_DOWNLOADS + "/FateArchitect"
                        )
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: return ""
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    }
                    val done = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(uri, done, null, null)
                    "Download/FateArchitect/$safe"
                } else {
                    val base = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                    val dir = File(base, "FateArchitect")
                    if (!dir.exists()) dir.mkdirs()
                    val f = File(dir, safe)
                    f.writeText(content, Charsets.UTF_8)
                    f.absolutePath
                }
            } catch (_: Exception) {
                ""
            }
        }
    }

    private val COMPAT_JS = """
(function(){
  if(!window.AndroidGame) return;
  try{
    if(typeof A!=='undefined'){
      A.backupCopy=function(){
        var ta=document.getElementById('backup_data');
        var txt=(typeof backupString==='function')?backupString():'';
        if(ta){ ta.value=txt; ta.focus(); ta.select(); }
        try{ AndroidGame.copyText(txt); }catch(e){}
        try{ snd.click(); }catch(e){}
        try{ toast('Сохранение скопировано в буфер обмена','clipboard'); }catch(e){}
      };
      A.backupFile=function(){
        try{
          var d=new Date(), p=function(n){return String(n).padStart(2,'0');};
          var name='fate-architect-'+d.getFullYear()+p(d.getMonth()+1)+p(d.getDate())+'-'+p(d.getHours())+p(d.getMinutes())+'.json';
          var saved=AndroidGame.saveFile(name, JSON.stringify(S));
          try{ snd.click(); }catch(e){}
          if(saved){ toast('Сохранение сохранено: '+saved,'down'); }
          else { toast('Не удалось сохранить файл','lock'); }
        }catch(e){ try{ toast('Не удалось сохранить файл','lock'); }catch(_){} }
      };
    }
    window.__androidBack=function(){
      try{
        if(typeof modal!=='undefined' && modal){ modal=''; if(typeof render==='function') render(); return true; }
        if(typeof hatchReveal!=='undefined' && hatchReveal){ if(typeof A!=='undefined' && A.closeHatch){ A.closeHatch(); } return true; }
        if(typeof skFinale!=='undefined' && skFinale){ if(typeof A!=='undefined' && A.skFinaleClose){ A.skFinaleClose(); } return true; }
        if(typeof invMenuOpen!=='undefined' && invMenuOpen){ invMenuOpen=false; if(typeof render==='function') render(); return true; }
        if(typeof eraFx!=='undefined' && eraFx){ return true; }
        if(typeof tab!=='undefined' && tab!=='game'){ if(typeof A!=='undefined' && A.tab){ A.tab('game'); } return true; }
      }catch(e){}
      return false;
    };
  }catch(e){}
})();
""".trimIndent()
}
