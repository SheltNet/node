package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class ConfigRollbackResponse(
    val ok: Boolean,
    val restoredSha: String?,
)
