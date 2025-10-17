package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class StatsQueryResponse(val stat: List<StatIn> = emptyList())
