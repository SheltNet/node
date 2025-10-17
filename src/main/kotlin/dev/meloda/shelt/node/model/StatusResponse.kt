package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class StatusResponse(
    val nodeId: String,
    val xrayUp: Boolean,
    val xrayVersion: String?,
    val currentSha: String?,
    val appliedAt: String?,
    val prevSha: String?,
    val historyTail: List<String>,
)
