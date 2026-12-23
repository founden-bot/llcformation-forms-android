package cc.llcformation.forms

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The pages of a made form as pictures. */
private object Pdf {
    private fun <T> open(context: Context, made: MadeForm, read: (PdfRenderer) -> T): T? =
        runCatching { ParcelFileDescriptor.open(Out.file(context, made), ParcelFileDescriptor.MODE_READ_ONLY).use { file -> PdfRenderer(file).use(read) } }.getOrNull()
    suspend fun count(context: Context, made: MadeForm): Int = withContext(Dispatchers.IO) { open(context, made) { it.pageCount } ?: 0 }
    suspend fun page(context: Context, made: MadeForm, index: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        open(context, made) { pdf ->
            pdf.openPage(index).use { page ->
                val wide = 1700
                Bitmap.createBitmap(wide, wide * page.height / page.width, Bitmap.Config.ARGB_8888).also { it.eraseColor(android.graphics.Color.WHITE); page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }.asImageBitmap()
            }
        }
    }
}

/** The finished form: how it looks, what to do with it, and what comes next. */
@Composable
fun DonePage(model: AppModel, id: String, praise: () -> Unit) {
    val entry = model.entry(id) ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val number = model.kind(entry.form)?.number.orEmpty()
    var made by remember { mutableStateOf<MadeForm?>(null) }
    var failed by remember { mutableStateOf(false) }
    var signing by remember { mutableStateOf(model.showsSigning) }
    var reading by remember { mutableStateOf(false) }
    var used by remember { mutableStateOf(false) }
    LaunchedEffect(entry.signature) { val now = model.made(id); failed = now == null; made = now }
    DisposableEffect(Unit) { onDispose { if (used && Page.Done(id) !in model.pages) praise() } }
    val picture by produceState<ImageBitmap?>(null, made) { made?.let { value = Pdf.page(context, it, 0) } }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { to ->
        val pdf = made
        if (to != null && pdf != null) { used = true; scope.launch(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(to)?.use { it.write(Out.bytes(pdf)) } } } }
    }
    val form = made

    if (signing) { SignPage(if (model.showsSigning) Pose.ink else emptyList(), { signing = false }) { signature -> signing = false; scope.launch { if (!model.sign(id, signature)) failed = true } }; return }
    if (reading && form != null) { ReadPage(form, t("Form {form}", "form" to number)) { reading = false }; return }

    Screen(t("Your {form}", "form" to number), onBack = model::back, scroll = scroll) {
        if (failed) Text(t("The form could not be made. Go back, check the answers and try again."), style = MaterialTheme.typography.bodyLarge)
        else if (form == null) Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else {
            Box(Modifier.fillMaxWidth().aspectRatio(8.5f / 11f).clip(RoundedCornerShape(12.dp)).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).clickable(onClickLabel = t("Read the whole form")) { reading = true }, contentAlignment = Alignment.Center) {
                picture?.let { Image(it, if (Said.lang == "en") "The filled-in form" else t("Your {form}", "form" to number), Modifier.fillMaxSize()) } ?: CircularProgressIndicator()
            }
            Card {
                if (entry.form == "w9" && entry.signature == null) {
                    ActionRow(t("Sign it here"), Icons.Outlined.Draw, strong = true, on = form.blank.isEmpty()) { signing = true }
                    if (form.blank.isNotEmpty()) Text(t("To sign it here, first fill in {list}.", "list" to Said.list(form.blank)), style = MaterialTheme.typography.bodySmall, color = quiet, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp))
                    Line()
                }
                ActionRow(t("Send the PDF"), Icons.Outlined.Share, strong = true) { used = true; Out.share(context, form) }
                Line()
                ActionRow(t("Save it to this phone"), Icons.Outlined.SaveAlt) { save.launch(form.file) }
                Line()
                ActionRow(t("Print it"), Icons.Outlined.Print) { used = true; Out.print(context, form) }
                Line()
                ActionRow(t("Change an answer"), Icons.Outlined.Edit) { model.pages.removeAll { it == Page.Done(id) || it == Page.Form(id) }; model.pages += Page.Form(id) }
            }
            Group(t("What to do now")) {
                SelectionContainer {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        form.steps.forEachIndexed { i, step ->
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("${i + 1}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = quiet)
                                Text(step, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            if (entry.form == "nec") Card { ActionRow(t("Make one for the next person"), Icons.Outlined.PersonAdd, strong = true) { model.again(id) } }
            if (form.next.isNotEmpty()) Group(t("Next")) { form.next.forEachIndexed { i, step -> if (i > 0) Line(); NextRow(model, step, "${entry.form}-done") } }
        }
    }
}

/** Every page of the form, at the width of the screen or twice as wide. */
@Composable
private fun ReadPage(made: MadeForm, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var large by remember { mutableStateOf(false) }
    val pages by produceState(0) { value = Pdf.count(context, made) }
    BackHandler(onBack = onBack)
    Screen(title, onBack = onBack, actions = { IconButton(onClick = { large = !large }) { Icon(if (large) Icons.Outlined.ZoomOut else Icons.Outlined.ZoomIn, t(if (large) "Smaller" else "Larger")) } }) {
        BoxWithConstraints {
            val wide = maxWidth * if (large) 2f else 1f
            Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(pages) { i ->
                    val picture by produceState<ImageBitmap?>(null) { value = Pdf.page(context, made, i) }
                    Box(Modifier.width(wide).aspectRatio(8.5f / 11f).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                        picture?.let { Image(it, "Page ${i + 1}", Modifier.fillMaxSize()) } ?: CircularProgressIndicator()
                    }
                }
            }
        }
    }
}

private val CERTIFY = listOf(
    "The number shown on this form is my correct taxpayer identification number (or I am waiting for a number to be issued to me); and",
    "I am not subject to backup withholding because (a) I am exempt from backup withholding, or (b) I have not been notified by the Internal Revenue Service (IRS) that I am subject to backup withholding as a result of a failure to report all interest or dividends, or (c) the IRS has notified me that I am no longer subject to backup withholding; and",
    "I am a U.S. citizen or other U.S. person (defined below); and",
    "The FATCA code(s) entered on this form (if any) indicating that I am exempt from FATCA reporting is correct.",
)

/** Part II of the W-9 in the IRS's own words, and a finger to sign it with. */
@Composable
private fun SignPage(first: List<List<Float>>, onBack: () -> Unit, onSign: (Signature) -> Unit) {
    val density = LocalDensity.current.density
    val strokes = remember { first.map { s -> s.chunked(2) { (x, y) -> Offset(x * density, y * density) } }.toMutableStateList() }
    // Something is written: the length of the lines, since how many points a stroke has depends on the phone.
    val drawn = strokes.sumOf { s -> s.zipWithNext { a, b -> (b - a).getDistance().toDouble() }.sum() } > 40 * density
    BackHandler(onBack = onBack)
    Screen(t("Sign your W-9"), onBack = onBack, bottom = {
        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SignaturePad(strokes)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("Date: {day}", "day" to usDay()), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = quiet)
                TextButton(onClick = { strokes.clear() }, enabled = strokes.isNotEmpty()) { Text(t("Clear")) }
            }
            BigButton(t("Sign the form"), on = drawn) { onSign(Signature(strokes.map { s -> s.flatMap { listOf(it.x, it.y) } }, usDay())) }
        }
    }) {
        Text(t("Under penalties of perjury, I certify that:"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        CERTIFY.forEachIndexed { i, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(t(line), style = MaterialTheme.typography.bodyMedium)
                    // What is signed is the form's own English: it stands under the IRS's translation of it.
                    if (t(line) != line) Text(line, style = MaterialTheme.typography.bodySmall, color = quiet)
                }
            }
        }
        Text(t("Has the IRS told you that you are subject to backup withholding? Then print the form, cross out item 2 and sign it with a pen."), style = MaterialTheme.typography.bodySmall, color = quiet)
    }
}

@Composable
private fun SignaturePad(strokes: MutableList<List<Offset>>) = Box(
    Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)).semantics { contentDescription = t("Signature") }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                strokes.add(listOf(down.position))
                while (true) {
                    val finger = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!finger.pressed) break
                    finger.consume()
                    strokes[strokes.lastIndex] = strokes.last() + finger.position
                }
            }
        },
) {
    if (strokes.isEmpty()) Text(t("Sign with your finger"), Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5B5B64))
    Canvas(Modifier.fillMaxSize()) {
        val base = size.height - 40.dp.toPx()
        drawLine(Color(0xFFC4C4CC), Offset(24.dp.toPx(), base), Offset(size.width - 24.dp.toPx(), base), 1.dp.toPx())
        strokes.forEach { stroke ->
            val line = Path().apply {
                moveTo(stroke[0].x, stroke[0].y)
                if (stroke.size == 1) lineTo(stroke[0].x + 1f, stroke[0].y)
                for (i in 1 until stroke.size - 1) quadraticTo(stroke[i].x, stroke[i].y, (stroke[i].x + stroke[i + 1].x) / 2, (stroke[i].y + stroke[i + 1].y) / 2)
                lineTo(stroke.last().x, stroke.last().y)
            }
            drawPath(line, Color(0xFF0D1A59), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
