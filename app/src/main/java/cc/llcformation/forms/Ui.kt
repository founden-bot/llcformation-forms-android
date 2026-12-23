package cc.llcformation.forms

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The brand teal is for buttons, switches and the selected tab only; every word stays in the neutral ink. */
private val Light = Color(0xFFF4F4F5).let { page ->
    lightColorScheme(
        primary = Color(0xFF0E7490), onPrimary = Color.White, primaryContainer = Color(0xFFE4E4E7), onPrimaryContainer = Color(0xFF18181B),
        secondary = Color(0xFF52525B), onSecondary = Color.White, secondaryContainer = Color(0xFFE4E4E7), onSecondaryContainer = Color(0xFF18181B),
        tertiary = Color(0xFF52525B), onTertiary = Color.White, tertiaryContainer = Color(0xFFE4E4E7), onTertiaryContainer = Color(0xFF18181B),
        background = page, onBackground = Color(0xFF18181B), surface = page, onSurface = Color(0xFF18181B),
        surfaceVariant = Color(0xFFE4E4E7), onSurfaceVariant = Color(0xFF5B5B64), surfaceTint = page,
        outline = Color(0xFFA1A1AA), outlineVariant = Color(0xFFE4E4E7), surfaceBright = Color.White, surfaceDim = Color(0xFFE4E4E7),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFEBEBED),
    )
}
private val Dark = Color(0xFF111113).let { page ->
    darkColorScheme(
        primary = Color(0xFF5CC4DD), onPrimary = Color(0xFF06262F), primaryContainer = Color(0xFF3F3F46), onPrimaryContainer = Color(0xFFFAFAFA),
        secondary = Color(0xFFA1A1AA), onSecondary = Color(0xFF18181B), secondaryContainer = Color(0xFF3F3F46), onSecondaryContainer = Color(0xFFFAFAFA),
        tertiary = Color(0xFFA1A1AA), onTertiary = Color(0xFF18181B), tertiaryContainer = Color(0xFF3F3F46), onTertiaryContainer = Color(0xFFFAFAFA),
        background = page, onBackground = Color(0xFFFAFAFA), surface = page, onSurface = Color(0xFFFAFAFA),
        surfaceVariant = Color(0xFF3F3F46), onSurfaceVariant = Color(0xFFB4B4BD), surfaceTint = page,
        outline = Color(0xFF71717A), outlineVariant = Color(0xFF2E2E33), surfaceBright = Color(0xFF4A4A52), surfaceDim = page,
        surfaceContainerLowest = Color(0xFF1C1C1F), surfaceContainerLow = Color(0xFF1C1C1F), surfaceContainer = Color(0xFF1C1C1F),
        surfaceContainerHigh = Color(0xFF242428), surfaceContainerHighest = Color(0xFF2E2E33),
    )
}

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)

/** The app's own ink for secondary words. */
val quiet: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

fun usDay(day: LocalDate = LocalDate.now()): String = day.format(DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US))
fun longDay(day: LocalDate): String = Said.day(day)

/** Lays its page out from right to left, or from left to right. */
@Composable
fun Reads(rtl: Boolean, content: @Composable () -> Unit) = CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr, content = content)

/** A page with its title on top and everything on it in one scrolling column, so a keyboard can reach every field. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(
    title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}, bottom: @Composable () -> Unit = {}, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit,
) {
    val sides = if (onBack == null) WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal) else WindowInsets.safeDrawing
    Scaffold(
        contentWindowInsets = sides,
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, t("Back")) } },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = bottom,
    ) { inside ->
        Column(
            Modifier.fillMaxSize().padding(inside).consumeWindowInsets(inside).imePadding().verticalScroll(scroll).padding(PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)),
            verticalArrangement = Arrangement.spacedBy(20.dp), content = content,
        )
    }
}

/** A titled card of rows, with a line of explanation above or under it. */
@Composable
fun Group(title: String? = null, note: String? = null, foot: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (!title.isNullOrEmpty()) Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, bottom = if (note == null) 8.dp else 2.dp).semantics { heading() })
        if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp))
        Card(content)
        if (foot != null) Text(foot, style = MaterialTheme.typography.bodySmall, color = quiet, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp))
    }
}

@Composable
fun Card(content: @Composable ColumnScope.() -> Unit) = Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(vertical = 4.dp), content = content)
}

@Composable
fun Line() = HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun Cell(onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
)

@Composable
fun Words(text: String, quietly: Boolean = false) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = if (quietly) quiet else MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp))

/** Something to do, with its icon: a row to tap. */
@Composable
fun ActionRow(label: String, icon: ImageVector, strong: Boolean = false, on: Boolean = true, onClick: () -> Unit) = Cell(onClick = if (on) onClick else null) {
    val ink = if (on) MaterialTheme.colorScheme.primary else quiet
    Icon(icon, null, tint = ink)
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal, color = if (on) MaterialTheme.colorScheme.onSurface else quiet)
}

@Composable
fun BigButton(label: String, busy: Boolean = false, on: Boolean = true, onClick: () -> Unit) = Button(onClick, Modifier.fillMaxWidth().height(54.dp), enabled = on && !busy, shape = RoundedCornerShape(16.dp)) {
    if (busy) CircularProgressIndicator(Modifier.padding(end = 10.dp).size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
    Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
}

@Composable
fun Arrow() = Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quiet)

/** A form as a small sheet of paper with its number on it. */
@Composable
fun Paper(number: String) = Column(
    Modifier.size(46.dp, 56.dp).background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(8.dp)).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp).clearAndSetSemantics {},
    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(number, fontSize = when { number.length > 7 -> 7.sp; number.length > 5 -> 8.sp; else -> 11.sp }, letterSpacing = 0.sp, lineHeight = 14.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
    repeat(3) { Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(1.dp))) }
}
