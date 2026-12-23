package cc.llcformation.forms

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun FormPage(model: AppModel, work: FormWork) {
    val number = model.kind(work.form)?.number.orEmpty()
    val scroll = rememberScrollState()
    val focus = LocalFocusManager.current
    var picking by remember { mutableStateOf<String?>(null) }
    val screen = work.screen
    val open = screen?.sections?.flatMap { it.rows }?.firstOrNull { it.t == "pick" && it.id == picking }
    if (open != null) { OptionList(open, { picking = null }) { work.answer(open.id, it); picking = null }; return }

    Screen(t("Form {form}", "form" to number), onBack = model::back, scroll = scroll) {
        screen?.sections?.forEach { section -> key(section.id) {
            val rows: @Composable () -> Unit = {
                section.rows.forEachIndexed { i, row ->
                    key(row.id) {
                        if (i > 0 && row.t != "choice") Line()
                        FormRow(row, section, work) { focus.clearFocus(); picking = row.id }
                    }
                }
            }
            if (section.folded) Card {
                var shown by rememberSaveable(section.id) { mutableStateOf(false) }
                Cell(onClick = { shown = !shown }) {
                    Text(section.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Icon(if (shown) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, if (shown) t("Close") else null, tint = quiet)
                }
                if (shown) { Line(); rows() }
            } else if (section.rows.isNotEmpty()) Group(section.title, section.note) { rows() }
        } }
        if (!screen?.next.isNullOrEmpty()) Card { screen?.next?.forEachIndexed { i, step -> if (i > 0) Line(); NextRow(model, step, work.form) } }
        if (screen?.can == true) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(if (work.making && Said.lang == "en") "Filling in the form" else t("Make my {form}", "form" to number), busy = work.making) { focus.clearFocus(); work.make() }
            val problem = work.problem
            if (problem != null) Text(problem, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            else if (screen.blank.isNotEmpty()) Text(t("Still empty: {list}. You can write these on the printed form.", "list" to Said.list(screen.blank)), style = MaterialTheme.typography.bodyMedium, color = quiet)
            Text(t("Nothing you type leaves your phone."), style = MaterialTheme.typography.bodyMedium, color = quiet)
        }
    }
}

@Composable
private fun FormRow(row: Row, section: Section, work: FormWork, pick: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    fun set(value: Any) { focus.clearFocus(); work.answer(row.id, value) }
    when (row.t) {
        "text" -> TextLine(row, work)
        "choice" -> Column(Modifier.selectableGroup()) {
            if (section.title != row.label) Text(row.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp))
            row.options.forEach { OptionRow(it, it.id == row.value) { set(it.id) } }
        }
        "pick" -> Cell(onClick = pick) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(row.label, style = MaterialTheme.typography.bodyMedium, color = quiet)
                val chosen = row.options.firstOrNull { it.id == row.value }?.name
                Text(chosen ?: t("Choose"), style = MaterialTheme.typography.bodyLarge, color = if (chosen == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                if (row.hint != null) Text(row.hint, style = MaterialTheme.typography.bodySmall, color = quiet)
            }
            Icon(Icons.Outlined.UnfoldMore, null, tint = quiet)
        }
        "tick" -> androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().toggleable(row.on, role = Role.Switch) { set(it) }.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(row.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(row.on, onCheckedChange = null)
        }
        "day" -> DayLine(row) { set(it) }
        "note" -> Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (row.label.isNotEmpty()) Text(row.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (!row.text.isNullOrEmpty()) Text(row.text, style = MaterialTheme.typography.bodyMedium, color = if (row.label.isEmpty()) MaterialTheme.colorScheme.onSurface else quiet)
        }
        "button" -> ActionRow(row.label, if (row.remove) Icons.Outlined.Delete else Icons.Outlined.Add) { set(true) }
        "send" -> ActionRow(row.label, Icons.Outlined.Share) { Out.message(context, row.message.orEmpty()) }
    }
}

/** One answer to type. */
@Composable
private fun TextLine(row: Row, work: FormWork) {
    val text = work.shown(row)
    val field = remember { FocusRequester() }
    Column(
        Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, indication = null) { field.requestFocus() }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        BasicTextField(
            text, { work.type(row.id, it) },
            Modifier.fillMaxWidth().focusRequester(field),
            // An answer in Latin letters keeps its own order ("12 Rua Nova") also where the questions read from the right.
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface, textDirection = TextDirection.ContentOrLtr, textAlign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Start), cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            singleLine = !row.tall, minLines = if (row.tall) 4 else 1,
            keyboardOptions = KeyboardOptions(
                capitalization = if (row.tall || row.keys == null) KeyboardCapitalization.Sentences else KeyboardCapitalization.Words, autoCorrectEnabled = row.tall,
                keyboardType = when (row.keys) { "number" -> KeyboardType.Number; "money" -> KeyboardType.Decimal; "phone" -> KeyboardType.Phone; else -> KeyboardType.Text },
                imeAction = if (row.tall) ImeAction.Default else ImeAction.Next,
            ),
            // The label is part of the field, so a screen reader names the field it stands on.
            decorationBox = { inner ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(row.label, style = MaterialTheme.typography.bodyMedium, color = quiet)
                    Box { if (text.isEmpty()) Text(row.placeholder.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline); inner() }
                }
            },
        )
        if (row.hint != null) Text(row.hint, style = MaterialTheme.typography.bodySmall, color = quiet)
    }
}

@Composable
private fun OptionRow(option: Option, on: Boolean, onPick: () -> Unit) = androidx.compose.foundation.layout.Row(
    Modifier.fillMaxWidth().selectable(on, role = Role.RadioButton, onClick = onPick).heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(on, onClick = null)
    Column(Modifier.weight(1f)) {
        Text(option.name, style = MaterialTheme.typography.bodyLarge)
        if (option.note != null) Text(option.note, style = MaterialTheme.typography.bodySmall, color = quiet)
    }
}

/** A long list of choices, such as the states, with a search field over it. */
@Composable
private fun OptionList(row: Row, onBack: () -> Unit, onPick: (String) -> Unit) {
    var words by rememberSaveable { mutableStateOf("") }
    BackHandler(onBack = onBack)
    Screen(row.label, onBack = onBack) {
        if (row.options.size > 12) OutlinedTextField(
            words, { words = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp), placeholder = { Text(t("Search")) }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        )
        val shown = row.options.filter { it.name.contains(words.trim(), ignoreCase = true) }
        if (shown.isEmpty()) Text(t("Nothing by that name"), style = MaterialTheme.typography.bodyMedium, color = quiet)
        else Card { Column(Modifier.selectableGroup()) { shown.forEach { OptionRow(it, it.id == row.value) { onPick(it.id) } } } }
    }
}

/** A day, empty until someone picks it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayLine(row: Row, set: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val day = remember(row.value) { runCatching { LocalDate.parse(row.value) }.getOrNull() }
    Cell(onClick = { open = true }) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.label, style = MaterialTheme.typography.bodyMedium, color = quiet)
            Text(day?.let(::longDay) ?: t("Choose"), style = MaterialTheme.typography.bodyLarge, color = if (day == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            if (row.hint != null) Text(row.hint, style = MaterialTheme.typography.bodySmall, color = quiet)
        }
        Icon(Icons.Outlined.CalendarMonth, null, tint = quiet)
    }
    if (open) {
        val first = day ?: if (row.id == "born") LocalDate.of(1990, 1, 1) else LocalDate.now()
        val state = rememberDatePickerState(initialSelectedDateMillis = first.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { set(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }; open = false }) { Text(t("Done")) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(t("Cancel")) } },
        ) { DatePicker(state) }
    }
}

/** Where a form leads: a page of ours in the browser, or another form in the app. */
@Composable
fun NextRow(model: AppModel, step: NextStep, from: String) {
    val context = LocalContext.current
    if (step.text.isNotEmpty()) Text(step.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
    ActionRow(step.label, if (step.path != null) Icons.Outlined.Language else Icons.Outlined.Description, strong = true) {
        if (step.path != null) Out.open(context, step.path, from) else step.form?.let(model::begin)
    }
}
