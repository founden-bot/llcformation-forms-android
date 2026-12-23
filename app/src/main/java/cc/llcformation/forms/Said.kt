package cc.llcformation.forms

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The app's words in the phone's language: assets/words, written there by the site's scripts/build-forms-app.mjs from the same list the engine
 * reads. A language without a file, and a phrase without a translation, stay in English.
 */
object Said {
    var lang = "en"
        private set
    private var words: Map<String, String> = emptyMap()
    /** The page about what a US LLC costs, in that language. */
    var guide = "/"
        private set
    val rtl get() = lang == "ar" || lang == "ur"

    fun load(context: Context, tag: String = context.resources.configuration.locales[0].toLanguageTag()) {
        val short = if (Regex("^zh.*(Hant|TW|HK|MO)").containsMatchIn(tag)) "zh-Hant" else tag.substringBefore('-')
        val file = runCatching { JSONObject(context.assets.open("words/$short.json").use { it.readBytes().decodeToString() }) }.getOrNull()
        lang = if (file == null) "en" else short
        guide = file?.getString("guide") ?: "/"
        words = file?.getJSONObject("words")?.let { all -> all.keys().asSequence().associateWith { all.getString(it) } }.orEmpty()
    }
    fun of(english: String) = words[english] ?: english
    fun list(items: List<String>) = items.joinToString(when (lang) { "ja", "zh", "zh-Hant" -> "、"; "ar", "ur" -> "، "; else -> ", " })
    fun day(day: LocalDate, style: FormatStyle = FormatStyle.LONG): String =
        if (lang == "en" && style == FormatStyle.LONG) day.format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US))
        else day.format(DateTimeFormatter.ofLocalizedDate(style).withLocale(if (lang == "en") Locale.US else Locale.forLanguageTag(lang)))
}

/**
 * A phrase in the phone's language, by its English, with the names in braces filled in. A date that ends in a stop takes no second one, and a mark
 * in front of a form's number keeps "1099-NEC" from turning into "NEC-1099" between words that read from the right.
 */
fun t(english: String, vararg names: Pair<String, String>): String =
    names.fold(Said.of(english)) { said, (name, value) -> said.replace("{$name}", if (Said.rtl && name == "form") "\u200E$value" else value) }.let { if (names.isEmpty()) it else it.replace(Regex("""\.\.(?=\s|$)"""), ".") }
