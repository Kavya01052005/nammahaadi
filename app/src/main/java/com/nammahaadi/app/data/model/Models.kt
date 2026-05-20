package com.nammahaadi.app.data.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

enum class PathStatus {
    DRY, MUDDY, FLOODED
}

@Parcelize
data class LatLngPoint(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0
) : Parcelable

@Parcelize
data class Path(
    val id: String = "",
    val name: String = "",
    val points: List<LatLngPoint> = emptyList(),
    val status: PathStatus = PathStatus.DRY,
    val reportedBy: String = "",
    val reportedByUid: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isVerified: Boolean = false
) : Parcelable {

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name,
        "points" to points.map { mapOf("latitude" to it.latitude, "longitude" to it.longitude) },
        "status" to status.name,
        "reportedBy" to reportedBy,
        "reportedByUid" to reportedByUid,
        "updatedAt" to updatedAt,
        "isVerified" to isVerified
    )

    companion object {
        fun fromMap(map: Map<String, Any>): Path {
            val pointsList = (map["points"] as? List<*>)?.mapNotNull { pt ->
                val ptMap = pt as? Map<*, *> ?: return@mapNotNull null
                val lat = (ptMap["latitude"] as? Double) ?: 0.0
                val lng = (ptMap["longitude"] as? Double) ?: 0.0
                LatLngPoint(lat, lng)
            } ?: emptyList()

            return Path(
                id = map["id"] as? String ?: "",
                name = map["name"] as? String ?: "Unnamed Path",
                points = pointsList,
                status = PathStatus.valueOf(map["status"] as? String ?: "DRY"),
                reportedBy = map["reportedBy"] as? String ?: "",
                reportedByUid = map["reportedByUid"] as? String ?: "",
                updatedAt = (map["updatedAt"] as? Long) ?: 0L,
                isVerified = map["isVerified"] as? Boolean ?: false
            )
        }
    }
}

data class UserStats(
    val uid: String = "",
    val displayName: String = "",
    val pathsReported: Int = 0,
    val pathsUpdated: Int = 0,
    val score: Int = 0
) {
    val totalContributions get() = pathsReported + pathsUpdated

    fun toMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "displayName" to displayName,
        "pathsReported" to pathsReported,
        "pathsUpdated" to pathsUpdated,
        "score" to score
    )

    companion object {
        fun fromMap(map: Map<String, Any>): UserStats = UserStats(
            uid = map["uid"] as? String ?: "",
            displayName = map["displayName"] as? String ?: "Anonymous",
            pathsReported = (map["pathsReported"] as? Long)?.toInt() ?: 0,
            pathsUpdated = (map["pathsUpdated"] as? Long)?.toInt() ?: 0,
            score = (map["score"] as? Long)?.toInt() ?: 0
        )
    }
}
