package cc.llcformation.forms

import org.json.JSONArray
import org.json.JSONObject

/** One line of a form's screen, as the engine describes it (assets/engine.js). */
data class Option(val id: String, val name: String, val note: String?)
data class Row(
    val t: String, val id: String, val label: String, val value: String, val hint: String?, val placeholder: String?, val keys: String?,
    val tall: Boolean, val options: List<Option>, val on: Boolean, val text: String?, val remove: Boolean, val message: String?,
)
data class Section(val id: String, val title: String, val note: String?, val rows: List<Row>, val folded: Boolean)
/** Where a finished or refused form leads: a page of llcformation.cc, or another form in the app. */
data class NextStep(val text: String, val label: String, val path: String?, val form: String?)
data class FormScreen(val sections: List<Section>, val can: Boolean, val blank: List<String>, val who: String, val next: List<NextStep>)
data class MadeForm(val file: String, val pdf: String?, val problem: String?, val blank: List<String>, val steps: List<String>, val next: List<NextStep>, val signed: Boolean)
/** `own`: its questions are in the phone's language, not in English. */
data class FormKind(val id: String, val number: String, val title: String, val revision: String, val own: Boolean)
data class FormGroup(val title: String, val forms: List<FormKind>)
/** What a finger drew, each stroke as x, y, x, y, and the day beside it. */
data class Signature(val strokes: List<List<Float>>, val date: String) {
    fun json() = JSONObject().put("ink", JSONObject().put("strokes", JSONArray(strokes.map { s -> JSONArray(s.map { it.toDouble() }) }))).put("date", date)
    companion object {
        fun of(o: JSONObject?): Signature? = o?.let { s -> Signature(s.getJSONObject("ink").getJSONArray("strokes").let { all -> List(all.length()) { i -> all.getJSONArray(i).let { p -> List(p.length()) { p.getDouble(it).toFloat() } } } }, s.getString("date")) }
    }
}

private fun <T> JSONArray?.each(read: (JSONObject) -> T): List<T> = if (this == null) emptyList() else List(length()) { read(getJSONObject(it)) }
private fun JSONArray?.words(): List<String> = if (this == null) emptyList() else List(length()) { getString(it) }
private fun JSONObject.word(name: String): String? = if (isNull(name)) null else getString(name)
private fun JSONObject.steps(name: String) = optJSONArray(name).each { NextStep(it.optString("text"), it.getString("label"), it.word("path"), it.word("form")) }

fun readGroups(json: String): List<FormGroup> = JSONArray(json).each { g ->
    FormGroup(g.getString("title"), g.getJSONArray("forms").each { FormKind(it.getString("id"), it.getString("number"), it.getString("title"), it.getString("revision"), it.optBoolean("own")) })
}
fun readScreen(json: String): FormScreen = JSONObject(json).let { o ->
    FormScreen(
        o.getJSONArray("sections").each { s ->
            Section(s.getString("id"), s.getString("title"), s.word("note"), s.getJSONArray("rows").each { r ->
                Row(
                    r.getString("t"), r.getString("id"), r.getString("label"), r.optString("value"), r.word("hint"), r.word("placeholder"), r.word("keys"), r.optBoolean("tall"),
                    r.optJSONArray("options").each { Option(it.getString("id"), it.getString("name"), it.word("note")) }, r.optBoolean("on"), r.word("text"), r.optBoolean("remove"), r.word("message"),
                )
            }, s.optBoolean("folded"))
        },
        o.getBoolean("can"), o.getJSONArray("blank").words(), o.getString("who"), o.steps("next"),
    )
}
fun readMade(json: String): MadeForm = JSONObject(json).let { MadeForm(it.getString("file"), it.word("pdf"), it.word("problem"), it.getJSONArray("blank").words(), it.getJSONArray("steps").words(), it.steps("next"), it.getBoolean("signed")) }
