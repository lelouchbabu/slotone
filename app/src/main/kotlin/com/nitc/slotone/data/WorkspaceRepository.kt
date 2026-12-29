package com.nitc.slotone.data

import android.content.Context
import com.nitc.slotone.model.WorkspaceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Offline-first atomic local JSON repository (starts completely clean with 0 sample data).
 */
class WorkspaceRepository(context: Context) {

    private val storageFile = File(context.filesDir, "slotone_workspace_v3.json")
    private val tempFile = File(context.filesDir, "slotone_workspace_v3.json.tmp")

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun load(): WorkspaceSnapshot = withContext(Dispatchers.IO) {
        if (!storageFile.exists()) {
            val empty = WorkspaceSnapshot()
            saveInternal(empty)
            return@withContext empty
        }
        runCatching {
            val raw = storageFile.readText()
            json.decodeFromString<WorkspaceSnapshot>(raw)
        }.getOrElse {
            val empty = WorkspaceSnapshot()
            saveInternal(empty)
            empty
        }
    }

    suspend fun save(snapshot: WorkspaceSnapshot) = withContext(Dispatchers.IO) {
        saveInternal(snapshot)
    }

    private fun saveInternal(snapshot: WorkspaceSnapshot) {
        runCatching {
            val encoded = json.encodeToString(snapshot)
            tempFile.writeText(encoded)
            if (storageFile.exists()) {
                storageFile.delete()
            }
            tempFile.renameTo(storageFile)
        }
    }
}
