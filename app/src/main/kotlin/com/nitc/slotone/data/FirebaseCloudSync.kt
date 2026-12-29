package com.nitc.slotone.data

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.NotificationChangeType
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ScheduleNotification
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.UserSettings
import kotlinx.coroutines.tasks.await

/**
 * Reconnects SlotOne Android directly to the AI Studio Firebase project (`lively-rune-t4flp`)
 * and its named Cloud Firestore database (`ai-studio-d5039ba3-7002-4a26-8193-f65a49d3fd05`),
 * matching every single query filter (`whereEqualTo("ownerId", uid)`) and strict field/timestamp
 * validation rule in the deployed `firestore.rules`.
 */
object FirebaseCloudSync {

    private const val TAG = "SlotOneFirebase"

    const val PROJECT_ID = "lively-rune-t4flp"
    const val APP_ID = "1:991698264853:android:d59095922356d26b493f1c"
    const val API_KEY = "AIzaSyDQOBYgsY4JdyQN6ZiBxOfNt-aDa1yesZM"
    const val STORAGE_BUCKET = "lively-rune-t4flp.firebasestorage.app"
    const val GCM_SENDER_ID = "991698264853"
    const val FIRESTORE_DATABASE_ID = "ai-studio-d5039ba3-7002-4a26-8193-f65a49d3fd05"
    const val OAUTH_WEB_CLIENT_ID = "991698264853-2md8dct95h9f2u107r8iffhgsn3n1tjq.apps.googleusercontent.com"
    const val DEBUG_SHA1 = "CE:5E:ED:80:DF:69:97:25:94:CE:FB:F0:3F:B2:BA:77:64:D5:15:7A"

    @Volatile
    private var initializedApp: FirebaseApp? = null

    fun ensureInitialized(context: Context): FirebaseApp {
        initializedApp?.let { return it }
        synchronized(this) {
            initializedApp?.let { return it }
            val existing = FirebaseApp.getApps(context).firstOrNull()
            if (existing != null) {
                initializedApp = existing
                return existing
            }
            val options = FirebaseOptions.Builder()
                .setProjectId(PROJECT_ID)
                .setApplicationId(APP_ID)
                .setApiKey(API_KEY)
                .setStorageBucket(STORAGE_BUCKET)
                .setGcmSenderId(GCM_SENDER_ID)
                .build()
            val app = FirebaseApp.initializeApp(context.applicationContext, options)
            initializedApp = app
            return app
        }
    }

    fun auth(context: Context): FirebaseAuth = FirebaseAuth.getInstance(ensureInitialized(context))

    fun firestore(context: Context): FirebaseFirestore =
        FirebaseFirestore.getInstance(ensureInitialized(context), FIRESTORE_DATABASE_ID)

    suspend fun signInWithGoogle(activity: Activity): Result<FirebaseUser> {
        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleOption = GetSignInWithGoogleOption.Builder(OAUTH_WEB_CLIENT_ID).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()

            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
                val authResult = auth(activity).signInWithCredential(firebaseCred).await()
                val user = authResult.user
                if (user != null) {
                    Result.success(user)
                } else {
                    Result.failure(IllegalStateException("Google sign-in returned no user."))
                }
            } else {
                Result.failure(IllegalStateException("Unexpected credential type returned by Google Sign-In."))
            }
        } catch (_: GetCredentialCancellationException) {
            Result.failure(SignInCancelledException())
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google CredentialManager sign-in failed", e)
            val msg = e.errorMessage?.toString().orEmpty()
            val friendly = if (msg.contains("10") || msg.contains("DEVELOPER_ERROR", true) || msg.contains("No credentials", true)) {
                "Google Sign-In configuration error. Ensure com.nitc.slotone + SHA-1 is registered in Firebase Console."
            } else {
                msg.ifBlank { "Google Sign-In failed (${e.type})." }
            }
            Result.failure(IllegalStateException(friendly, e))
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google sign-in error", e)
            Result.failure(e)
        }
    }

    fun signOut(context: Context) {
        auth(context).signOut()
    }

    data class WorkspaceCallbacks(
        val onSettings: (targetAttendance: Int, notificationsEnabled: Boolean, semesterName: String) -> Unit,
        val onSubjects: (List<Subject>) -> Unit,
        val onOverrides: (List<ScheduleOverride>) -> Unit,
        val onAttendance: (List<AttendanceRecord>) -> Unit,
        val onNotifications: (List<ScheduleNotification>) -> Unit,
        val onError: (String) -> Unit,
    )

    private fun readTimestampIso(doc: DocumentSnapshot, field: String): String {
        val raw = doc.get(field) ?: return ""
        return when (raw) {
            is com.google.firebase.Timestamp -> raw.toDate().toInstant().toString()
            is String -> raw
            else -> raw.toString()
        }
    }

    fun subscribeWorkspace(
        context: Context,
        uid: String,
        callbacks: WorkspaceCallbacks,
    ): () -> Unit {
        val db = firestore(context)
        val userDoc = db.collection("users").document(uid)
        val regs = mutableListOf<ListenerRegistration>()

        regs += userDoc.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "Settings listener error", err)
                callbacks.onError(err.message ?: "Settings sync error")
                return@addSnapshotListener
            }
            if (snap != null && snap.exists()) {
                val target = (snap.getLong("targetAttendance") ?: 80L).toInt().coerceIn(1, 100)
                val notifEnabled = snap.getBoolean("notificationsEnabled") ?: true
                val semName = snap.getString("semesterName") ?: "Winter Semester 2026–27 · NITC"
                callbacks.onSettings(target, notifEnabled, semName)
            }
        }

        // Deployed firestore.rules requires `whereEqualTo("ownerId", uid)` on every subcollection list query!
        regs += userDoc.collection("subjects")
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Subjects listener error", err)
                    callbacks.onError(err.message ?: "Subjects sync error")
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    @Suppress("UNCHECKED_CAST")
                    val slots = (doc.get("slots") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    @Suppress("UNCHECKED_CAST")
                    val effMap = (doc.get("slotEffectiveFrom") as? Map<*, *>)
                        ?.entries
                        ?.mapNotNull { (k, v) ->
                            val ks = k as? String
                            val vs = v as? String
                            if (ks != null && vs != null) ks to vs else null
                        }
                        ?.toMap()
                        ?: emptyMap()
                    Subject(
                        id = doc.id,
                        name = name,
                        instructor = doc.getString("instructor").orEmpty(),
                        slots = slots,
                        slotEffectiveFrom = effMap,
                        color = parseColor(doc.getString("color")),
                        targetAttendance = (doc.getLong("targetAttendance") ?: 80L).toInt().coerceIn(1, 100),
                        createdAt = readTimestampIso(doc, "createdAt"),
                    )
                } ?: emptyList()
                callbacks.onSubjects(list.sortedBy { it.createdAt })
            }

        regs += userDoc.collection("overrides")
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Overrides listener error", err)
                    callbacks.onError(err.message ?: "Overrides sync error")
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    val type = when (doc.getString("type")?.lowercase()) {
                        "cancel" -> OverrideType.CANCEL
                        "extra" -> OverrideType.EXTRA
                        else -> return@mapNotNull null
                    }
                    val subjectId = doc.getString("subjectId") ?: return@mapNotNull null
                    ScheduleOverride(
                        id = doc.id,
                        type = type,
                        subjectId = subjectId,
                        originalDate = doc.getString("originalDate").orEmpty(),
                        originalPeriodId = parsePeriod(doc.getString("originalPeriodId")),
                        originalSlotCode = doc.getString("originalSlotCode").orEmpty(),
                        newDate = doc.getString("newDate").orEmpty(),
                        newPeriodId = parsePeriod(doc.getString("newPeriodId")),
                        reason = doc.getString("reason").orEmpty(),
                        createdAt = readTimestampIso(doc, "createdAt"),
                    )
                } ?: emptyList()
                callbacks.onOverrides(list)
            }

        regs += userDoc.collection("attendance")
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Attendance listener error", err)
                    callbacks.onError(err.message ?: "Attendance sync error")
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    val subjectId = doc.getString("subjectId") ?: return@mapNotNull null
                    val date = doc.getString("date") ?: return@mapNotNull null
                    val periodId = parsePeriod(doc.getString("periodId")) ?: return@mapNotNull null
                    val status = parseAttendanceStatus(doc.getString("status")) ?: return@mapNotNull null
                    AttendanceRecord(
                        id = doc.id,
                        subjectId = subjectId,
                        date = date,
                        periodId = periodId,
                        slotCode = doc.getString("slotCode").orEmpty(),
                        status = status,
                        note = doc.getString("note").orEmpty(),
                        updatedAt = readTimestampIso(doc, "updatedAt"),
                    )
                } ?: emptyList()
                callbacks.onAttendance(list)
            }

        regs += userDoc.collection("notifications")
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Notifications listener error", err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    val changeType = when (doc.getString("changeType")?.lowercase()) {
                        "cancel" -> NotificationChangeType.CANCEL
                        "restore" -> NotificationChangeType.RESTORE
                        "extra" -> NotificationChangeType.EXTRA
                        "calendar" -> NotificationChangeType.CALENDAR
                        "info" -> NotificationChangeType.INFO
                        else -> return@mapNotNull null
                    }
                    ScheduleNotification(
                        id = doc.id,
                        title = doc.getString("title").orEmpty(),
                        body = doc.getString("body").orEmpty(),
                        changeType = changeType,
                        read = doc.getBoolean("read") ?: false,
                        createdAt = readTimestampIso(doc, "createdAt"),
                    )
                } ?: emptyList()
                callbacks.onNotifications(list.sortedByDescending { it.createdAt }.take(50))
            }

        return { regs.forEach { it.remove() } }
    }

    suspend fun saveSettings(context: Context, uid: String, settings: UserSettings) {
        // Exact keys required by isValidUserSettings: uid, targetAttendance, notificationsEnabled, theme, semesterName, updatedAt
        val data = mapOf(
            "uid" to uid,
            "targetAttendance" to settings.targetAttendance.coerceIn(1, 100),
            "notificationsEnabled" to settings.notificationsEnabled,
            "theme" to "light",
            "semesterName" to settings.semesterName.take(60),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        firestore(context).collection("users").document(uid).set(data).await()
    }

    suspend fun upsertSubject(context: Context, uid: String, subject: Subject, isNew: Boolean) {
        val docRef = firestore(context).collection("users").document(uid)
            .collection("subjects").document(subject.id)

        if (isNew) {
            val data = hashMapOf<String, Any>(
                "id" to subject.id.take(64),
                "ownerId" to uid,
                "code" to "",
                "name" to subject.name.take(80),
                "instructor" to subject.instructor.take(80),
                "room" to "",
                "slots" to subject.slots.take(8),
                "color" to subject.color.name.lowercase(),
                "targetAttendance" to subject.targetAttendance.coerceIn(1, 100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (subject.slotEffectiveFrom.isNotEmpty()) {
                data["slotEffectiveFrom"] = subject.slotEffectiveFrom
            }
            docRef.set(data).await()
        } else {
            val patch = hashMapOf<String, Any>(
                "code" to "",
                "name" to subject.name.take(80),
                "instructor" to subject.instructor.take(80),
                "room" to "",
                "slots" to subject.slots.take(8),
                "color" to subject.color.name.lowercase(),
                "targetAttendance" to subject.targetAttendance.coerceIn(1, 100),
                "updatedAt" to FieldValue.serverTimestamp(),
                "slotEffectiveFrom" to if (subject.slotEffectiveFrom.isNotEmpty()) {
                    subject.slotEffectiveFrom
                } else {
                    FieldValue.delete()
                },
            )
            docRef.update(patch).await()
        }
    }

    suspend fun deleteSubject(context: Context, uid: String, subjectId: String) {
        firestore(context).collection("users").document(uid)
            .collection("subjects").document(subjectId)
            .delete().await()
    }

    suspend fun createOverride(context: Context, uid: String, ov: ScheduleOverride) {
        val data = mapOf(
            "id" to ov.id.take(64),
            "ownerId" to uid,
            "type" to ov.type.name.lowercase(),
            "subjectId" to ov.subjectId.take(64),
            "originalDate" to ov.originalDate,
            "originalPeriodId" to (ov.originalPeriodId?.name ?: ""),
            "originalSlotCode" to ov.originalSlotCode.take(16),
            "newDate" to ov.newDate,
            "newPeriodId" to (ov.newPeriodId?.name ?: ""),
            "newRoom" to "",
            "reason" to ov.reason.take(160),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        firestore(context).collection("users").document(uid)
            .collection("overrides").document(ov.id)
            .set(data).await()
    }

    suspend fun deleteOverride(context: Context, uid: String, overrideId: String) {
        firestore(context).collection("users").document(uid)
            .collection("overrides").document(overrideId)
            .delete().await()
    }

    suspend fun upsertAttendance(context: Context, uid: String, record: AttendanceRecord) {
        val data = mapOf(
            "id" to record.id.take(96),
            "ownerId" to uid,
            "subjectId" to record.subjectId.take(64),
            "date" to record.date,
            "periodId" to record.periodId.name,
            "slotCode" to record.slotCode.ifBlank { "SLOT" }.take(16),
            "status" to when (record.status) {
                AttendanceStatus.PRESENT -> "present"
                AttendanceStatus.ABSENT -> "absent"
                AttendanceStatus.NOT_TAKEN -> "not_taken"
                AttendanceStatus.CANCELED -> "canceled"
            },
            "note" to record.note.take(160),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        firestore(context).collection("users").document(uid)
            .collection("attendance").document(record.id)
            .set(data).await()
    }

    suspend fun deleteAttendance(context: Context, uid: String, recordId: String) {
        firestore(context).collection("users").document(uid)
            .collection("attendance").document(recordId)
            .delete().await()
    }

    suspend fun createNotification(context: Context, uid: String, notif: ScheduleNotification) {
        val data = mapOf(
            "id" to notif.id.take(64),
            "ownerId" to uid,
            "title" to notif.title.ifBlank { "Update" }.take(100),
            "body" to notif.body.ifBlank { "Schedule updated" }.take(240),
            "changeType" to when (notif.changeType) {
                NotificationChangeType.CANCEL -> "cancel"
                NotificationChangeType.RESTORE -> "restore"
                NotificationChangeType.EXTRA -> "extra"
                NotificationChangeType.CALENDAR -> "info"
                NotificationChangeType.INFO -> "info"
            },
            "read" to notif.read,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        firestore(context).collection("users").document(uid)
            .collection("notifications").document(notif.id)
            .set(data).await()
    }

    suspend fun markNotificationRead(context: Context, uid: String, notifId: String) {
        // Deployed rule allows affectedKeys().hasOnly(['read'])
        firestore(context).collection("users").document(uid)
            .collection("notifications").document(notifId)
            .update("read", true).await()
    }

    private fun parseColor(raw: String?): SubjectColorId = when (raw?.lowercase()) {
        "cobalt" -> SubjectColorId.COBALT
        "orange" -> SubjectColorId.ORANGE
        "amber" -> SubjectColorId.AMBER
        "rose" -> SubjectColorId.ROSE
        "emerald" -> SubjectColorId.EMERALD
        "indigo" -> SubjectColorId.INDIGO
        "teal" -> SubjectColorId.TEAL
        "slate" -> SubjectColorId.SLATE
        else -> SubjectColorId.COBALT
    }

    private fun parsePeriod(raw: String?): PeriodId? =
        raw?.takeIf { it.isNotBlank() }?.let { runCatching { PeriodId.valueOf(it.uppercase()) }.getOrNull() }

    private fun parseAttendanceStatus(raw: String?): AttendanceStatus? = when (raw?.lowercase()) {
        "present" -> AttendanceStatus.PRESENT
        "absent" -> AttendanceStatus.ABSENT
        "not_taken" -> AttendanceStatus.NOT_TAKEN
        "canceled" -> AttendanceStatus.CANCELED
        else -> null
    }
}

class SignInCancelledException : Exception("Sign-in canceled")
