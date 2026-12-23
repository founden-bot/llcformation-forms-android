package cc.llcformation.forms

import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pose = intent.getStringExtra("pose")
        // The store's pictures are taken in a language of their own.
        if (pose != null) Said.load(this, intent.getStringExtra("lang") ?: "en") else Said.load(this)
        model.speak()
        enableEdgeToEdge()
        // A tax number on the screen stays out of the list of recent apps.
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        if (savedInstanceState == null) pose?.let(model::pose)
        setContent { AppTheme { Reads(Said.rtl) { Root(model, this) } } }
    }

    /** Asks for a rating once, when someone leaves a form they sent, saved or printed. */
    fun askForReview() {
        if (model.mayAskForReview()) lifecycleScope.launch { runCatching { ReviewManagerFactory.create(this@MainActivity).let { it.launchReview(this@MainActivity, it.requestReview()) } } }
    }
}

@Composable
fun Root(model: AppModel, activity: Activity) {
    val held = rememberSaveableStateHolder()
    val page = model.pages.lastOrNull()
    BackHandler(page != null) { model.back() }
    BackHandler(page == null && model.tab != Tab.FORMS) { model.tab = Tab.FORMS }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.weight(1f)) {
            held.SaveableStateProvider(page?.toString() ?: model.tab.name) {
                when (page) {
                    is Page.Form -> model.entry(page.id)?.let { Reads(model.reads(it.form)) { FormPage(model, model.work(it)) } }
                    is Page.Done -> Reads(model.reads(model.entry(page.id)?.form)) { DonePage(model, page.id) { (activity as? MainActivity)?.askForReview() } }
                    null -> when (model.tab) {
                        Tab.FORMS -> HomePage(model)
                        Tab.SAVED -> SavedPage(model)
                        Tab.ABOUT -> AboutPage(model)
                    }
                }
            }
        }
        if (page == null) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
            listOf(Triple(Tab.FORMS, t("Forms"), Icons.Outlined.Description), Triple(Tab.SAVED, t("Saved"), Icons.Outlined.Folder), Triple(Tab.ABOUT, t("About"), Icons.Outlined.Info)).forEach { (tab, name, icon) ->
                NavigationBarItem(
                    selected = model.tab == tab, onClick = { model.tab = tab }, icon = { Icon(icon, null) }, label = { Text(name, maxLines = 1) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.onSurface, indicatorColor = MaterialTheme.colorScheme.secondaryContainer),
                )
            }
        }
    }
}
