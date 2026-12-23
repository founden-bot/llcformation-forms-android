package cc.llcformation.forms

import android.annotation.SuppressLint
import android.content.Context
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.json.JSONTokener
import java.time.LocalDate
import kotlin.coroutines.resume

/** The one thing the script may ask of the phone: a blank IRS form from the app's own files. */
private class Host(private val context: Context) {
    @JavascriptInterface
    fun readForm(path: String): String = runCatching {
        context.assets.open("Forms/" + path.substringAfterLast('/')).use { Base64.encodeToString(it.readBytes(), Base64.NO_WRAP) }
    }.getOrDefault("")
}

/**
 * Runs the site's own form fillers on the phone, in a page nobody sees and that cannot go online: the app holds no INTERNET permission.
 * Everything in and out is a string.
 */
class Engine(context: Context) {
    private val app = context.applicationContext
    private val script by lazy { app.assets.open("engine.js").use { it.readBytes().decodeToString() } }
    private val turn = Mutex()
    private var page: WebView? = null
    private var ready = CompletableDeferred<Unit>()

    @SuppressLint("SetJavaScriptEnabled")
    private fun open(): WebView = page ?: WebView(app).also { view ->
        page = view
        view.settings.apply { javaScriptEnabled = true; blockNetworkLoads = true; allowFileAccess = false; allowContentAccess = false }
        view.addJavascriptInterface(Host(app), "Host")
        view.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String?) {
                v.evaluateJavascript("$script\nfunction readForm(p){return Host.readForm(p)}\nvar made=null,failed=null;function makeForm(f,k,s,t){made=failed=null;FormsApp.engine.make(f,k,s,t).then(function(r){made=r},function(e){failed=String(e)})}\nFormsApp.engine.language('${Said.lang}')") { ready.complete(Unit) }
            }
            /** Android may end the page to win back memory: the next question opens a new one. */
            override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean {
                page = null
                ready = CompletableDeferred()
                v.destroy()
                return true
            }
        }
        view.loadDataWithBaseURL("https://forms.invalid/", "<!doctype html><title>forms</title>", "text/html", "utf-8", null)
    }

    private suspend fun run(code: String): String? {
        val view = open()
        ready.await()
        return suspendCancellableCoroutine { wait -> view.evaluateJavascript(code) { wait.resume(JSONTokener(it ?: "null").nextValue() as? String) } }
    }
    private fun list(values: Array<out Any>) = values.joinToString(",") { if (it is Boolean) it.toString() else JSONObject.quote(it as String) }

    private suspend fun ask(name: String, vararg values: Any): String = withContext(Dispatchers.Main.immediate) {
        val code = "FormsApp.engine.$name(${list(values)})"
        // Asked again once, in a new page, when Android took the page away in the middle of an answer.
        withTimeoutOrNull(15_000) { run(code) } ?: withTimeoutOrNull(15_000) { run(code) } ?: error("$name gave no answer")
    }

    suspend fun language(tag: String): String = ask("language", tag)
    suspend fun forms(): List<FormGroup> = readGroups(ask("forms"))
    suspend fun start(form: String): String = ask("start", form, today())
    suspend fun describe(form: String, kept: String): FormScreen = readScreen(ask("describe", form, kept, today()))
    suspend fun answer(form: String, kept: String, row: String, value: Any): String = ask("answer", form, kept, row, value, today())
    suspend fun request(form: String): String = ask("ask", form)

    /** Writes the PDF. Null when the script could not, which no answer should cause. */
    suspend fun make(form: String, kept: String, signature: Signature?): MadeForm? = turn.withLock {
        withContext(Dispatchers.Main.immediate) {
            runCatching {
                withTimeout(40_000) {
                    run("makeForm(${list(arrayOf(form, kept, signature?.json()?.toString() ?: "", today()))})")
                    var answer: String? = null
                    while (answer == null) { answer = run("failed?'!'+failed:made"); if (answer == null) delay(40) }
                    if (answer.startsWith("!")) null else readMade(answer)
                }
            }.getOrNull()
        }
    }

    companion object { fun today(): String = LocalDate.now().toString() }
}
