package com.nitc.slotone.data

import com.nitc.slotone.model.FriendCourse
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectColorId
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.Base64
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Ultra-compact, offline-capable QR payload encoder/decoder for sharing NITC Slot 1 timetables.
 * Format: `slotone://friend/v1?d=<base64url-deflated-json>`
 * Typical payload for 6 courses is ~160 chars, keeping the QR code sparse and instant to scan.
 */
object FriendQrCodec {

    val SHARE_KEY = Regex("[a-f0-9]{32}")
    private const val PREFIX = "slotone://friend/v1?d="

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    @Serializable
    private data class CompactCourse(
        val n: String,
        val s: List<String>,
        val c: Int = 0,
    )

    @Serializable
    private data class CompactFriendPayload(
        val i: String,
        val u: String,
        val t: String = "",
        val k: List<CompactCourse>,
        val live: String? = null,
    )

    fun encodeMySchedule(
        myId: String,
        displayName: String,
        note: String,
        subjects: List<Subject>,
        shareKey: String? = null,
    ): String {
        val safeId = myId.ifBlank { "usr_${UUID.randomUUID().toString().take(8)}" }.take(32)
        val safeName = displayName.trim().ifBlank { "NITC Friend" }.take(40)
        val compact = CompactFriendPayload(
            i = safeId,
            live = shareKey,
            u = safeName,
            t = note.trim().take(40),
            k = subjects.take(12).map { sub ->
                CompactCourse(
                    n = sub.name.trim().take(48),
                    s = sub.slots.filter { NitcSlots.SLOT_MAP.containsKey(it) }.take(8),
                    c = sub.color.ordinal,
                )
            },
        )
        val rawBytes = json.encodeToString(compact).toByteArray(Charsets.UTF_8)
        val compressed = deflate(rawBytes)
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
        return PREFIX + b64
    }

    fun decodeFriendPayload(rawInput: String): Result<FriendProfile> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty QR code."))
        }
        return runCatching {
            val encodedPart = when {
                trimmed.startsWith(PREFIX, ignoreCase = true) -> trimmed.substring(PREFIX.length)
                trimmed.contains("?d=") -> trimmed.substringAfter("?d=").substringBefore("&")
                else -> throw IllegalArgumentException("Not a valid SlotOne friend QR code.")
            }
            require(encodedPart.length <= 4096) { "Share code is too long." }
            val compressed = Base64.getUrlDecoder().decode(encodedPart)
            val jsonBytes = inflate(compressed)
            val payload = json.decodeFromString<CompactFriendPayload>(String(jsonBytes, Charsets.UTF_8))

            require(payload.live == null || SHARE_KEY.matches(payload.live)) { "Invalid sharing key." }
            val cleanName = payload.u.trim().ifBlank { "Friend" }.take(50)
            val courses = payload.k.mapNotNull { c ->
                val validSlots = c.s.filter { NitcSlots.SLOT_MAP.containsKey(it) }.distinct()
                if (c.n.isBlank() || validSlots.isEmpty()) return@mapNotNull null
                val color = SubjectColorId.entries.getOrElse(c.c) { SubjectColorId.COBALT }
                FriendCourse(
                    name = c.n.trim().take(80),
                    slots = validSlots,
                    color = color,
                )
            }
            val nowIso = Instant.now().toString()
            FriendProfile(
                id = payload.i.trim().ifBlank { "fr_${UUID.randomUUID().toString().take(8)}" }.take(40),
                name = cleanName,
                shareKey = payload.live,
                note = payload.t.trim().take(60),
                courses = courses,
                addedAt = nowIso,
                updatedAt = nowIso,
            )
        }
    }

    fun toSubjects(friend: FriendProfile): List<Subject> =
        friend.schedule?.subjects() ?: friend.courses.mapIndexed { idx, c ->
            Subject(
                id = "fr_${friend.id}_$idx",
                name = c.name,
                slots = c.slots,
                color = c.color,
                targetAttendance = 80,
            )
        }

    private fun deflate(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream(input.size)
        val buffer = ByteArray(512)
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            if (count > 0) out.write(buffer, 0, count) else break
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun inflate(input: ByteArray): ByteArray {
        val inflater = Inflater(true)
        inflater.setInput(input)
        val out = ByteArrayOutputStream(input.size * 2)
        val buffer = ByteArray(512)
        var total = 0
        while (!inflater.finished() && total < 32_768) {
            val count = inflater.inflate(buffer)
            if (count > 0) {
                out.write(buffer, 0, count)
                total += count
            } else {
                break
            }
        }
        inflater.end()
        return out.toByteArray()
    }
}
