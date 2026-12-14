package dev.dynamicisland

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast

/** Transparent receiver for shared files: copies them onto the island shelf and disappears. */
class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uris = sharedUris(intent)
        Thread {
            val added = Shelf(this).add(uris)
            runOnUiThread {
                Toast.makeText(
                    this,
                    if (added > 0) "На полке: $added" else "Не удалось добавить файл",
                    Toast.LENGTH_SHORT,
                ).show()
                finish()
            }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun sharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        intent.clipData?.let { clip -> return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri } }
        intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { return listOf(it) }
        return intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
    }
}
