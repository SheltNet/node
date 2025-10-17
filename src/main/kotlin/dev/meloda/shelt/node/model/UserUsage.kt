package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class UserUsage(
    val id: String,
    val uplink: Long,
    val downlink: Long,
)
