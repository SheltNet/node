package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class ConfigApplyResponse(
    val applied: Boolean,
    val sha: String,
    val prevSha: String? = null,
)
