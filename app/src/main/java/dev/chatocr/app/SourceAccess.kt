package dev.chatocr.app

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Track grants acquired here. Older archives may still rely on pre-existing grants. */
internal object SourceAccess {
    private const val READ = Intent.FLAG_GRANT_READ_URI_PERMISSION

    @Synchronized fun retain(context: Context, id: String, uri: String) {
        val source = Uri.parse(uri)
        if (source.scheme != "content") return
        val grants = context.getSharedPreferences("source-access", Context.MODE_PRIVATE)
        val resolver = context.contentResolver
        if (uri !in grants.all.values && resolver.persistedUriPermissions.any { it.uri == source && it.isReadPermission }) return
        try {
            resolver.takePersistableUriPermission(source, READ)
            grants.edit().putString(id, uri).apply()
        } catch (_: SecurityException) {
            // Some pickers grant access only for the current task.
        }
    }

    @Synchronized fun release(context: Context, id: String) {
        val grants = context.getSharedPreferences("source-access", Context.MODE_PRIVATE)
        val uri = grants.getString(id, null) ?: return
        grants.edit().remove(id).apply()
        if (uri !in grants.all.values) {
            try { context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), READ) }
            catch (_: SecurityException) { /* Already revoked in system settings. */ }
        }
    }
}
