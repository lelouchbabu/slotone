package com.nitc.slotone.data

import android.content.Context
import android.util.AtomicFile
import com.nitc.slotone.model.WorkspaceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class WorkspaceRepository(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "slotone_workspace_v3.json"))

    suspend fun load(): WorkspaceSnapshot = withContext(Dispatchers.IO) {
        synchronized(lock) {
            if (!file.baseFile.exists()) WorkspaceSnapshot()
            else json.decodeFromString<WorkspaceSnapshot>(file.readFully().decodeToString())
        }
    }

    suspend fun save(snapshot: WorkspaceSnapshot) = withContext(Dispatchers.IO) {
        val encoded = json.encodeToString(snapshot).encodeToByteArray()
        synchronized(lock) {
            val stream = file.startWrite()
            try {
                stream.write(encoded)
                file.finishWrite(stream)
            } catch (error: Throwable) {
                file.failWrite(stream)
                throw error
            }
        }
    }

    private companion object {
        val lock = Any()
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
