package cc.llcformation.forms

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Base64
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** Everything that leaves the app, and only when someone presses for it: a page of ours in the browser, a message, a PDF. */
object Out {
    /** An address on llcformation.cc, marked as opened from this app. */
    private fun page(path: String, place: String): Uri = Uri.parse("https://llcformation.cc$path").buildUpon()
        .appendQueryParameter("utm_source", "android_forms_app").appendQueryParameter("utm_medium", "app").appendQueryParameter("utm_campaign", place).build()

    fun open(context: Context, path: String, place: String) {
        val bar = CustomTabColorSchemeParams.Builder().setToolbarColor(context.getColor(R.color.page)).build()
        val to = page(path, place)
        try {
            CustomTabsIntent.Builder().setDefaultColorSchemeParams(bar).setShowTitle(true).build().launchUrl(context, to)
        } catch (_: ActivityNotFoundException) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, to).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    fun message(context: Context, words: String) = context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, words), null))

    fun bytes(made: MadeForm): ByteArray = Base64.decode(made.pdf.orEmpty(), Base64.DEFAULT)

    /** The PDF as a file of its own name, written once. The folder is emptied each time the app opens. */
    @Synchronized
    fun file(context: Context, made: MadeForm): File {
        val folder = File(context.cacheDir, "forms").apply { mkdirs() }
        val pdf = bytes(made)
        return File(folder, made.file).also { file ->
            if (!file.exists() || !file.readBytes().contentEquals(pdf)) File(folder, "new").apply { writeBytes(pdf); renameTo(file) }
        }
    }

    fun share(context: Context, made: MadeForm) {
        val uri = FileProvider.getUriForFile(context, "cc.llcformation.forms.files", file(context, made))
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(made.file, uri)
        context.startActivity(Intent.createChooser(send, null))
    }

    fun print(context: Context, made: MadeForm) {
        val pdf = bytes(made)
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(old: PrintAttributes?, now: PrintAttributes, stop: CancellationSignal?, done: LayoutResultCallback, extras: Bundle?) {
                if (stop?.isCanceled == true) done.onLayoutCancelled()
                else done.onLayoutFinished(PrintDocumentInfo.Builder(made.file).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), old != now)
            }
            override fun onWrite(pages: Array<out PageRange>?, to: ParcelFileDescriptor, stop: CancellationSignal?, done: WriteResultCallback) {
                runCatching { FileOutputStream(to.fileDescriptor).use { it.write(pdf) } }.fold({ done.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }, { done.onWriteFailed(it.message) })
            }
        }
        (context.getSystemService(Context.PRINT_SERVICE) as PrintManager).print(made.file, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.NA_LETTER).setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME).build())
    }
}
