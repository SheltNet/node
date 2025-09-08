package dev.meloda.shelt.node

data class RoutesMountConfig(
    val apiPrefix: String = "/api",
    val versions: List<String> = listOf("v1"),
)
