package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(
    val ok: Boolean,
    val nodeId: String,
)
