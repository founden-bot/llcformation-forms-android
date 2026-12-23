package cc.llcformation.forms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomePage(model: AppModel) = Screen("Tax forms") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    if (model.unfinished.isNotEmpty()) Group("Not finished") {
        model.unfinished.take(3).forEachIndexed { i, entry ->
            if (i > 0) Line()
            Cell(onClick = { model.pages += Page.Form(entry.id) }) { SavedRow(model, entry, Modifier.weight(1f)); Arrow() }
        }
    }
    model.groups.forEach { group ->
        Group(group.title) {
            group.forms.forEachIndexed { i, form ->
                if (i > 0) Line()
                Cell(onClick = { model.begin(form.id) }) {
                    Paper(form.number)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Form ${form.number}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(form.title, style = MaterialTheme.typography.bodyMedium, color = quiet)
                    }
                    Arrow()
                }
            }
            if (group.forms.any { it.id == "nec" }) {
                Line()
                ActionRow("Ask someone for their W-9", Icons.Outlined.Share) { scope.launch { Out.message(context, model.engine.request("W-9")) } }
            }
        }
    }
    if (model.groups.isNotEmpty()) Text(
        "These are the IRS's own forms, filled in on your phone. LLCformation.cc is not a government agency and is not affiliated with the IRS.",
        style = MaterialTheme.typography.bodySmall, color = quiet,
    )
}

@Composable
fun SavedRow(model: AppModel, entry: SavedForm, modifier: Modifier) {
    val number = model.kind(entry.form)?.number.orEmpty()
    val day = remember(entry.changed) { DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.US).format(Date(entry.changed)) }
    Paper(number)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(entry.who.ifEmpty { "Form $number" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${if (!entry.made) "Not finished" else if (entry.signature == null) "Ready" else "Signed"}, $day", style = MaterialTheme.typography.bodyMedium, color = quiet)
    }
}

@Composable
fun SavedPage(model: AppModel) {
    var removing by remember { mutableStateOf<SavedForm?>(null) }
    Screen("Saved") {
        if (model.saved.isEmpty()) Card {
            Words("No forms yet")
            Words("A form you fill in stays here until you delete it, so you can send it again or change a line.", quietly = true)
        } else Group(foot = "Kept on this phone only.") {
            model.saved.forEachIndexed { i, entry ->
                if (i > 0) Line()
                Cell(onClick = { model.pages += if (entry.made) Page.Done(entry.id) else Page.Form(entry.id) }) {
                    SavedRow(model, entry, Modifier.weight(1f))
                    IconButton(onClick = { removing = entry }) { Icon(Icons.Outlined.Delete, "Delete ${entry.who}", tint = quiet) }
                }
            }
        }
    }
    removing?.let { entry -> Sure("Delete this form?", "Delete", { removing = null }) { model.remove(listOf(entry.id)) } }
}

@Composable
fun Sure(question: String, yes: String, close: () -> Unit, act: () -> Unit) = AlertDialog(
    onDismissRequest = close, title = { Text(question) }, text = { Text("It cannot be brought back.") },
    confirmButton = { TextButton(onClick = { act(); close() }) { Text(yes) } }, dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
)

@Composable
fun AboutPage(model: AppModel) {
    val context = LocalContext.current
    var emptying by remember { mutableStateOf(false) }

    @Composable
    fun link(label: String, path: String) = Cell(onClick = { Out.open(context, path, "about") }) { Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); Arrow() }

    Screen("About") {
        Card { Words("Answer a few plain questions and get the IRS's own form, filled in and ready to sign. Free, with no account and no ads.") }
        Group("The forms in this app", foot = "Each is the current form from the IRS's website, last checked on December 23, 2026. What goes on which line follows the IRS's own instructions for it.") {
            SelectionContainer {
                Column {
                    model.groups.flatMap { it.forms }.forEachIndexed { i, form ->
                        if (i > 0) Line()
                        Cell {
                            Column(Modifier.weight(1f)) {
                                Text("Form ${form.number}", style = MaterialTheme.typography.bodyLarge)
                                Text("www.irs.gov/Form${form.number.replace("-", "")}", style = MaterialTheme.typography.bodySmall, color = quiet)
                            }
                            Text(form.revision, style = MaterialTheme.typography.bodyMedium, color = quiet)
                        }
                    }
                }
            }
        }
        Group("Your privacy") {
            Words("What you type and the forms you make stay on this phone, in the app's own encrypted storage. The app has no access to the internet, so it cannot send them anywhere, and they are left out of your backups.")
            Line()
            link("Privacy policy", "/legal/privacy")
            if (model.saved.isNotEmpty()) { Line(); ActionRow("Delete every saved form", Icons.Outlined.Delete) { emptying = true } }
        }
        Group("Good to know") { Words("LLCformation.cc is an independent website. It is not a government agency, is not affiliated with the IRS, and is not a law firm or an accountant. Nothing here is tax or legal advice. Check every line before you sign.") }
        Group("LLCformation.cc") {
            link("What a US LLC costs, state by state", "/")
            Line()
            link("More free forms and LLC documents", "/llc-documents")
            Line()
            link("Questions? Write to us", "/contact")
        }
    }
    if (emptying) Sure("Delete every saved form?", "Delete all", { emptying = false }) { model.remove(model.saved.map { it.id }) }
}
