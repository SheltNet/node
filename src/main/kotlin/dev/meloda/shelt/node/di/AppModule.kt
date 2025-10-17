package dev.meloda.shelt.node.di

import kotlinx.serialization.json.Json
import org.koin.core.logger.Level
import org.koin.dsl.module
import org.koin.logger.SLF4JLogger

val appModule = module {
    includes(serviceModule)

    single<Json> {
        Json { ignoreUnknownKeys = true }
    }

    single<SLF4JLogger> {
        SLF4JLogger(Level.INFO)
    }
}
