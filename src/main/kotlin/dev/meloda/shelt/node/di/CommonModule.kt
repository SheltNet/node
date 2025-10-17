package dev.meloda.shelt.node.di

import kotlinx.serialization.json.Json
import org.koin.dsl.module

val commonModule = module {
    single<Json> {
        Json { ignoreUnknownKeys = true }
    }
}
