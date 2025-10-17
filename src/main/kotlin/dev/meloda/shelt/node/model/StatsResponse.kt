package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class StatsResponse(
    val nodeId: String,
    val ts: String,
    val inbound: InboundUsage,
    val users: List<UserUsage>,
)
