package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun handleStreamError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?,
        preferredLanguage: LanguageMode = LanguageMode.BILINGUAL
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("users").document(uid)
        return try {
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Hausa Creator" }.take(80)
            if (!existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (!email.isNullOrBlank()) put("email", email.take(120))
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(500))
                    put("preferredLanguage", preferredLanguage.name)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", safeName)
                    if (!email.isNullOrBlank()) put("email", email.take(120))
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(500))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(userId: String, mode: LanguageMode): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "preferredLanguage" to mode.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, userId, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeProjects(userId: String): Flow<List<CreativeProject>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CreativeProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveProject(
        title: String,
        category: ProjectCategory,
        prompt: String,
        outputSummary: String,
        provider: String,
        aspectRatio: String? = null,
        language: String? = null,
        localFileUri: String? = null
    ): Result<String> {
        var path = "users/unknown/projects"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("projects").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("title", title.trim().ifBlank { "Untitled Project" }.take(120))
                put("category", category.name)
                put("prompt", prompt.trim().take(4000))
                put("outputSummary", outputSummary.trim().take(12000))
                put("provider", provider.trim().ifBlank { "Gemini" }.take(60))
                if (!aspectRatio.isNullOrBlank()) put("aspectRatio", aspectRatio.take(20))
                if (!language.isNullOrBlank()) put("language", language.take(30))
                if (!localFileUri.isNullOrBlank()) put("localFileUri", localFileUri.take(600))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            require(projectId.isNotBlank()) { "Project ID required" }
            db.collection("users").document(uid).collection("projects").document(projectId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeChatThreads(userId: String): Flow<List<ChatThread>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/chatThreads"
        emitAll(
            db.collection("users").document(userId).collection("chatThreads")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeChatMessages(userId: String, threadId: String): Flow<List<ChatMessageDoc>> = flow {
        require(userId.isNotBlank() && threadId.isNotBlank()) { "User ID and thread ID required" }
        val path = "users/$userId/chatThreads/$threadId/messages"
        emitAll(
            db.collection("users").document(userId)
                .collection("chatThreads").document(threadId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createChatThread(title: String, languageMode: LanguageMode): Result<String> {
        var path = "users/unknown/chatThreads"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("chatThreads").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "New Hausa Chat" }.take(120),
                "languageMode" to languageMode.name,
                "lastMessagePreview" to "",
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendChatMessage(
        threadId: String,
        role: String,
        text: String,
        imageIncluded: Boolean,
        newTitleIfFirst: String? = null
    ): Result<String> {
        var path = "users/unknown/chatThreads/$threadId/messages"
        return try {
            val uid = requireUserId()
            require(threadId.isNotBlank()) { "Thread ID required" }
            val threadRef = db.collection("users").document(uid).collection("chatThreads").document(threadId)
            val msgRef = threadRef.collection("messages").document()
            path = msgRef.path
            val safeText = text.trim().ifBlank { "(empty)" }.take(20000)
            val msgPayload = mapOf(
                "userId" to uid,
                "role" to if (role == "MODEL") "MODEL" else "USER",
                "text" to safeText,
                "imageIncluded" to imageIncluded,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val preview = safeText.replace("\n", " ").take(280)
            val threadUpdates = buildMap<String, Any> {
                if (!newTitleIfFirst.isNullOrBlank()) {
                    put("title", newTitleIfFirst.trim().take(120))
                }
                put("lastMessagePreview", preview)
                put("messageCount", FieldValue.increment(1L))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(threadRef, threadUpdates)
            batch.commit().await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChatThread(userId: String, threadId: String): Result<Unit> {
        val path = "users/$userId/chatThreads/$threadId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            db.collection("users").document(uid).collection("chatThreads").document(threadId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeDownloads(userId: String): Flow<List<DownloadRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/downloads"
        emitAll(
            db.collection("users").document(userId).collection("downloads")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DownloadRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun logDownload(
        fileName: String,
        mediaType: DownloadMediaType,
        provider: String,
        localUri: String,
        sizeBytes: Long
    ): Result<Unit> {
        var path = "users/unknown/downloads"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("downloads").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "fileName" to fileName.trim().ifBlank { "export.dat" }.take(150),
                "mediaType" to mediaType.name,
                "provider" to provider.trim().ifBlank { "Studio" }.take(60),
                "localUri" to localUri.take(600),
                "sizeBytes" to maxOf(0L, sizeBytes),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDownloadRecord(userId: String, downloadId: String): Result<Unit> {
        val path = "users/$userId/downloads/$downloadId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            db.collection("users").document(uid).collection("downloads").document(downloadId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
