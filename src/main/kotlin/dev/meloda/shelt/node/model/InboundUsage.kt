package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class InboundUsage(
    val tag: String,
    val uplink: Long,
    val downlink: Long,
)
