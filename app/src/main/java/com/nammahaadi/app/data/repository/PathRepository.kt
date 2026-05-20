package com.nammahaadi.app.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.nammahaadi.app.data.model.Path
import com.nammahaadi.app.data.model.PathStatus
import com.nammahaadi.app.data.model.UserStats
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class PathRepository {

    private val db = FirebaseFirestore.getInstance()
    private val pathsCollection = db.collection("paths")
    private val usersCollection = db.collection("user_stats")

    /** Save a newly drawn path to Firestore */
    suspend fun savePath(path: Path): Result<String> = runCatching {
        val docRef = if (path.id.isEmpty()) pathsCollection.document() else pathsCollection.document(path.id)
        val finalPath = if (path.id.isEmpty()) path.copy(id = docRef.id) else path
        docRef.set(finalPath.toMap()).await()
        finalPath.id
    }

    /** Update only the status of an existing path */
    suspend fun updatePathStatus(pathId: String, status: PathStatus, updatedByUid: String): Result<Unit> = runCatching {
        pathsCollection.document(pathId).update(
            mapOf(
                "status" to status.name,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        // Increment updater score
        incrementUserScore(updatedByUid, isNewPath = false)
    }

    /** Delete a path */
    suspend fun deletePath(pathId: String): Result<Unit> = runCatching {
        pathsCollection.document(pathId).delete().await()
    }

    /** Realtime listener for all paths */
    fun observePaths(): Flow<List<Path>> = callbackFlow {
        val listener = pathsCollection
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val paths = snapshot?.documents?.mapNotNull { doc ->
                    @Suppress("UNCHECKED_CAST")
                    (doc.data as? Map<String, Any>)?.let { Path.fromMap(it) }
                } ?: emptyList()
                trySend(paths)
            }
        awaitClose { listener.remove() }
    }

    /** Increment user stats when they report/update a path */
    suspend fun incrementUserScore(uid: String, displayName: String = "", isNewPath: Boolean): Result<Unit> = runCatching {
        val docRef = usersCollection.document(uid)
        val snapshot = docRef.get().await()
        if (snapshot.exists()) {
            val updates = mutableMapOf<String, Any>(
                "score" to ((snapshot.getLong("score") ?: 0L) + if (isNewPath) 10L else 5L)
            )
            if (isNewPath) updates["pathsReported"] = (snapshot.getLong("pathsReported") ?: 0L) + 1L
            else updates["pathsUpdated"] = (snapshot.getLong("pathsUpdated") ?: 0L) + 1L
            docRef.update(updates).await()
        } else {
            val stats = UserStats(
                uid = uid,
                displayName = displayName,
                pathsReported = if (isNewPath) 1 else 0,
                pathsUpdated = if (!isNewPath) 1 else 0,
                score = if (isNewPath) 10 else 5
            )
            docRef.set(stats.toMap()).await()
        }
    }

    /** Realtime leaderboard (top 20 users by score) */
    fun observeLeaderboard(): Flow<List<UserStats>> = callbackFlow {
        val listener = usersCollection
            .orderBy("score", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error); return@addSnapshotListener
                }
                val users = snapshot?.documents?.mapNotNull { doc ->
                    @Suppress("UNCHECKED_CAST")
                    (doc.data as? Map<String, Any>)?.let { UserStats.fromMap(it) }
                } ?: emptyList()
                trySend(users)
            }
        awaitClose { listener.remove() }
    }
}
