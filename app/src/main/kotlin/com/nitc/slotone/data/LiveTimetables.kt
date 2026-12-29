package com.nitc.slotone.data

import android.content.Context
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.SharedSchedule
import com.nitc.slotone.model.WorkspaceSnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

enum class LinkStatus(val label: String) {
    SNAPSHOT("Offline copy"), SIGN_IN("Sign in to sync"), CONNECTING("Connecting"),
    LIVE("Live"), CACHED("Saved copy"), STOPPED("Sharing stopped"), ERROR("Sync unavailable")
}

data class SharingState(
    val key: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
)

/** A random, revocable link exposes only the timetable projection, never the workspace. */
class LiveTimetables(
    context: Context,
    private val onSharing: (SharingState) -> Unit,
    private val onUpdate: (String, LinkStatus, SharedSchedule?, String?) -> Unit,
) {
    private val prefs = context.getSharedPreferences("timetable_shares", Context.MODE_PRIVATE)
    private val links = FirebaseCloudSync.firestore(context).collection("slotOneShares")
    private val listeners = mutableMapOf<String, ListenerRegistration>()
    private val json = Json { ignoreUnknownKeys = true }
    private var owner: String? = null
    private var lastSent: SharedSchedule? = null
    private var generation = 0
    private var sharing = SharingState()
        set(value) {
            field = value
            onSharing(value)
        }

    fun connect(uid: String?) {
        generation++
        listeners.values.forEach { it.remove() }
        listeners.clear()
        owner = uid
        lastSent = null
        sharing = SharingState(uid?.let { prefs.getString(it, null) })
    }

    fun follow(friends: List<FriendProfile>, refreshKey: String? = null) {
        if (refreshKey != null) listeners.remove(refreshKey)?.remove()
        if (owner == null) return
        val keys = friends.mapNotNull { it.shareKey }.filter { FriendQrCodec.SHARE_KEY.matches(it) }.toSet()
        (listeners.keys - keys).forEach { listeners.remove(it)?.remove() }
        val session = generation
        for (key in keys - listeners.keys) {
            listeners[key] = links.document(key).addSnapshotListener(MetadataChanges.INCLUDE) { doc, error ->
                if (session != generation || key !in listeners) return@addSnapshotListener
                val raw = doc?.get("schedule") as? String
                when {
                    error != null || doc == null -> onUpdate(key, LinkStatus.ERROR, null, null)
                    doc.metadata.isFromCache -> onUpdate(key, LinkStatus.CACHED, null, null)
                    raw.isNullOrEmpty() -> onUpdate(key, LinkStatus.STOPPED, null, null)
                    else -> {
                        val data = runCatching { json.decodeFromString<SharedSchedule>(raw).validated() }.getOrNull()
                        val updated = doc.getTimestamp("updatedAt")?.toDate()?.toInstant()?.toString()
                        onUpdate(key, if (data == null) LinkStatus.ERROR else LinkStatus.LIVE, data, updated)
                    }
                }
            }
        }
    }

    fun toggle(snapshot: WorkspaceSnapshot, after: () -> Unit) {
        val uid = owner ?: return
        if (sharing.busy) return
        val session = generation
        val starting = sharing.key == null
        val key = sharing.key ?: UUID.randomUUID().toString().replace("-", "")
        val data = if (starting) SharedSchedule.from(snapshot) else null
        val payload = data?.let { encode(it) ?: return } ?: ""
        val ref = links.document(key)
        sharing = sharing.copy(busy = true, error = null)
        // Transactions fail offline. Never display a live code or confirm revocation before server acknowledgement.
        ref.firestore.runTransaction { tx ->
            if (starting) {
                check(!tx.get(ref).exists())
                tx.set(ref, mapOf("ownerId" to uid, "schedule" to payload, "updatedAt" to FieldValue.serverTimestamp()))
            } else {
                tx.update(ref, "schedule", "", "updatedAt", FieldValue.serverTimestamp())
            }
            Unit
        }.addOnCompleteListener { task ->
            val nextKey = key.takeIf { starting }
            if (task.isSuccessful) prefs.edit().putString(uid, nextKey).apply()
            if (session != generation) return@addOnCompleteListener
            if (task.isSuccessful) {
                lastSent = data
                sharing = SharingState(nextKey)
                after()
            } else {
                sharing = sharing.copy(busy = false, error = if (starting)
                    "Couldn’t start sharing. Check your connection and Firebase access."
                else "Sharing is still on. Reconnect and try stopping again.")
            }
        }
    }

    private fun encode(data: SharedSchedule): String? = runCatching {
        json.encodeToString(data.validated()).also { require(it.toByteArray().size <= 250000) }
    }.getOrElse {
        sharing = sharing.copy(error = "This timetable can’t be shared. Check course slots and dates.")
        null
    }

    fun publish(snapshot: WorkspaceSnapshot) {
        val key = sharing.key ?: return
        if (sharing.busy) return
        val data = SharedSchedule.from(snapshot)
        if (data == lastSent) return
        val payload = encode(data) ?: return
        val session = generation
        lastSent = data
        links.document(key).update("schedule", payload, "updatedAt", FieldValue.serverTimestamp())
            .addOnCompleteListener { task ->
                if (session != generation || sharing.key != key || lastSent !== data) return@addOnCompleteListener
                if (!task.isSuccessful) lastSent = null
                sharing = sharing.copy(error = if (task.isSuccessful) null else "The latest changes couldn’t sync.")
            }
    }
}
