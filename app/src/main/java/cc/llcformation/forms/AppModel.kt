package cc.llcformation.forms

import android.app.Application
import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

enum class Tab { FORMS, SAVED, ABOUT }

/** A page opened over the tabs; the back button closes the last one. */
sealed interface Page {
    data class Form(val id: String) : Page
    data class Done(val id: String) : Page
}

/** A form someone is filling in or has made. The PDF is made again from its answers whenever it is opened. */
data class SavedForm(
    val id: String, val form: String, /** The answers, as the engine writes them. */ val kept: String, val who: String = "", val signature: Signature? = null,
    /** Made into a PDF since its last change. */ val made: Boolean = false, /** Nothing is kept of a form nobody typed in. */ val touched: Boolean = false, val changed: Long = System.currentTimeMillis(),
) {
    fun json(): JSONObject = JSONObject().put("id", id).put("form", form).put("kept", kept).put("who", who).put("made", made).put("changed", changed).also { o -> signature?.let { o.put("signature", it.json()) } }
    companion object {
        fun of(o: JSONObject) = SavedForm(o.getString("id"), o.getString("form"), o.getString("kept"), o.optString("who"), Signature.of(o.optJSONObject("signature")), o.optBoolean("made"), true, o.optLong("changed"))
    }
}

/** The answers of one form on the screen, and the screen the engine draws from them. Answers are taken one after another, in the order they were given. */
class FormWork(private val model: AppModel, first: SavedForm) {
    val id = first.id
    val form = first.form
    private var kept = first.kept
    private val turn = Mutex()
    var screen by mutableStateOf<FormScreen?>(null)
        private set
    /** Answers the engine has still to read back. */
    private var waiting = 0
    /** What was typed since the engine last caught up, by row: a field shows this first, so a slow answer never takes back a letter. */
    private val typed = mutableStateMapOf<String, String>()
    var making by mutableStateOf(false)
        private set
    var problem by mutableStateOf<String?>(null)
        private set

    init { model.viewModelScope.launch { turn.withLock { screen = model.engine.describe(form, kept) } } }

    fun shown(row: Row): String = typed[row.id] ?: row.value
    fun type(row: String, text: String) { typed[row] = text; answer(row, text) }
    fun answer(row: String, value: Any) {
        problem = null
        waiting++
        model.viewModelScope.launch {
            turn.withLock {
                try {
                    kept = model.engine.answer(form, kept, row, value)
                    val now = model.engine.describe(form, kept)
                    screen = now
                    model.change(id, kept, now.who)
                } finally { if (--waiting == 0) typed.clear() }
            }
        }
    }
    fun make() {
        if (making) return
        making = true
        model.viewModelScope.launch {
            val made = turn.withLock { model.engine.make(form, kept, null) }
            making = false
            problem = if (made == null) t("The form could not be made. Go back, check the answers and try again.") else made.problem
            if (made?.pdf != null && made.problem == null) { model.finish(id, made, null); model.pages += Page.Done(id) }
        }
    }
}

class AppModel(app: Application) : AndroidViewModel(app) {
    val engine = Engine(app)
    private val prefs = app.getSharedPreferences("app", Context.MODE_PRIVATE)
    /** Kept in the app's own storage, which Android encrypts, in the folder no backup copies. */
    private val file = AtomicFile(File(app.noBackupFilesDir, "forms.json"))
    private val writer = Executors.newSingleThreadExecutor()
    /** Made-up people for the store's pictures: nothing of it is saved. */
    private var demo = false
    /** The store picture of the page someone signs on. */
    var showsSigning = false
        private set

    var groups by mutableStateOf<List<FormGroup>>(emptyList())
        private set
    var forms by mutableStateOf(runCatching { JSONArray(file.readFully().decodeToString()).let { all -> List(all.length()) { SavedForm.of(all.getJSONObject(it)) } } }.getOrDefault(emptyList()))
        private set
    var tab by mutableStateOf(Tab.FORMS)
    val pages = mutableStateListOf<Page>()
    /** The PDFs made since the app was opened. */
    private val pdfs = mutableMapOf<String, MadeForm>()
    private val works = mutableMapOf<String, FormWork>()

    init {
        File(app.cacheDir, "forms").listFiles()?.forEach { it.delete() }
        viewModelScope.launch { groups = engine.forms() }
    }

    val saved get() = forms.filter { it.touched }.sortedByDescending { it.changed }
    val unfinished get() = saved.filter { !it.made }
    fun entry(id: String) = forms.firstOrNull { it.id == id }
    fun kind(form: String?) = groups.flatMap { it.forms }.firstOrNull { it.id == form }
    fun back() { pages.removeLastOrNull() }

    private var spoken = Said.lang
    /** The phone's language was changed while the app was open: everything the engine said is asked again. */
    fun speak() {
        if (spoken == Said.lang) return
        spoken = Said.lang
        works.clear()
        pdfs.clear()
        viewModelScope.launch { engine.language(spoken); groups = engine.forms() }
    }
    /** Whether a form's pages read from right to left: only when its own words do. */
    fun reads(form: String?) = Said.rtl && kind(form)?.own == true

    /** Opens a new form, with answers of an earlier one when there are any. */
    fun begin(form: String, from: String? = null) { viewModelScope.launch { pages += Page.Form(add(form, from)) } }
    private suspend fun add(form: String, from: String?): String {
        val entry = SavedForm(UUID.randomUUID().toString(), form, from ?: engine.start(form), touched = from != null)
        forms = forms + entry
        return entry.id
    }
    /** The next person a payer makes a 1099-NEC for: the payer stays filled in. */
    fun again(id: String) { entry(id)?.let { e -> viewModelScope.launch { pages += Page.Form(add(e.form, engine.answer(e.form, e.kept, "next", true))) } } }
    fun work(entry: SavedForm): FormWork = works.getOrPut(entry.id) { FormWork(this, entry) }

    fun change(id: String, kept: String, who: String) {
        pdfs.remove(id)
        edit(id) { it.copy(kept = kept, who = who, signature = null, made = false, touched = true, changed = System.currentTimeMillis()) }
    }
    fun finish(id: String, made: MadeForm, signature: Signature?) {
        pdfs[id] = made
        edit(id) { it.copy(made = true, touched = true, signature = signature) }
    }
    fun remove(ids: List<String>) {
        ids.forEach { pdfs.remove(it); works.remove(it) }
        forms = forms.filter { it.id !in ids }
        write()
    }
    /** The finished form, made again when the app was closed since. */
    suspend fun made(id: String): MadeForm? {
        val e = entry(id) ?: return null
        pdfs[id]?.takeIf { it.signed == (e.signature != null) }?.let { return it }
        return engine.make(e.form, e.kept, e.signature)?.takeIf { it.pdf != null && it.problem == null }?.also { pdfs[id] = it }
    }
    suspend fun sign(id: String, signature: Signature): Boolean {
        val e = entry(id) ?: return false
        val made = engine.make(e.form, e.kept, signature)?.takeIf { it.pdf != null && it.problem == null } ?: return false
        finish(id, made, signature)
        return true
    }

    private fun edit(id: String, change: (SavedForm) -> SavedForm) {
        forms = forms.map { if (it.id == id) change(it) else it }
        write()
    }
    private fun write() {
        if (demo) return
        val all = JSONArray(forms.filter { it.touched }.map { it.json() }).toString().encodeToByteArray()
        writer.execute { runCatching { val out = file.startWrite(); try { out.write(all); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out); throw e } } }
    }

    /** True once: the first time someone leaves a form they sent, saved or printed. */
    fun mayAskForReview(): Boolean = !demo && !prefs.getBoolean("asked", false).also { prefs.edit().putBoolean("asked", true).apply() }

    /** Opens the app on a made-up form, for the store's pictures. Never on a phone that holds someone's own. */
    fun pose(shot: String) {
        if (forms.isNotEmpty()) return
        demo = true
        viewModelScope.launch {
            suspend fun sample(form: String, signature: Signature? = null): String {
                var kept = engine.start(form)
                for ((row, value) in Pose.answers[form].orEmpty()) kept = engine.answer(form, kept, row, value)
                val id = add(form, kept)
                val who = engine.describe(form, kept).who
                edit(id) { it.copy(who = who, made = true, signature = signature) }
                return id
            }
            when (shot) {
                "saved" -> { sample("w9", Pose.signature); sample("nec"); sample("f2553"); tab = Tab.SAVED }
                "signed" -> pages += Page.Done(sample("w9", Pose.signature))
                "signing" -> { showsSigning = true; pages += Page.Done(sample("w9")) }
                "about" -> tab = Tab.ABOUT
                "forms" -> tab = Tab.FORMS
                else -> if (shot.endsWith("-open")) pages += Page.Form(sample(shot.removeSuffix("-open"))) else pages += Page.Done(sample(shot))
            }
        }
    }
}

/** Made-up answers for the store's pictures. */
object Pose {
    val ink: List<List<Float>> = listOf(
        (0..60).flatMap { i -> val t = i / 60.0; listOf((60 + 200 * t + 14 * Math.sin(t * 26)).toFloat(), (88 - 34 * Math.sin(t * 21) * (1 - 0.55 * t) - 10 * Math.cos(t * 9)).toFloat()) },
        listOf(74f, 112f, 140f, 106f, 210f, 104f, 286f, 98f),
    )
    val signature get() = Signature(ink, usDay())
    val answers: Map<String, List<Pair<String, Any>>> = mapOf(
        "w9" to listOf("kind" to "single", "name" to "Jordan Avery", "secondName" to "Avery Design Studio LLC", "number" to "000-12-3456", "address.street" to "100 Main Street", "address.suite" to "Suite 4", "address.city" to "Austin", "address.region" to "TX", "address.postal" to "78701"),
        "nec" to listOf("amount" to "12500", "owner" to "Jordan Avery", "name" to "Avery Design Studio LLC", "ein" to "00-1234567", "address.street" to "100 Main Street", "address.city" to "Austin", "address.region" to "TX", "address.postal" to "78701", "phone" to "512-555-0100", "person" to "Sam Rivera", "personAddress.street" to "9 Hill Road", "personAddress.city" to "Denver", "personAddress.region" to "CO", "personAddress.postal" to "80202", "number" to "000-65-4321"),
        "f2553" to listOf("from" to "2027", "startedOn" to "2025-06-10", "name" to "Avery Design Studio LLC", "ein" to "00-1234567", "street" to "100 Main Street", "city" to "Austin", "office" to "Texas", "postal" to "78701", "officer" to "Jordan Avery", "phone" to "512-555-0100", "owners.0.name" to "Jordan Avery", "owners.0.street" to "100 Main Street", "owners.0.place" to "Austin, TX 78701", "owners.0.share" to "100", "owners.0.since" to "2025-06-10"),
        "w8ben" to listOf("name" to "Ana Costa", "citizenship" to "Portugal", "address.street" to "12 Rua Nova", "address.city" to "Porto", "address.postal" to "4000-123", "address.country" to "Portugal", "homeNumber" to "000 000 000"),
        "ss4" to listOf("name" to "Costa Trading LLC", "state" to "Wyoming", "startedOn" to "2026-12-01", "party.name" to "Ana Costa", "phone" to "+351 21 555 0100", "mail.street" to "12 Rua Nova", "mail.city" to "Porto", "mail.country" to "Portugal"),
    )
}
