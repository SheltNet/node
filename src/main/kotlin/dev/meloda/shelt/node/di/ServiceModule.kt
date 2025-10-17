package dev.meloda.shelt.node.di

import dev.meloda.shelt.node.model.OSType
import dev.meloda.shelt.node.service.ConfigService
import dev.meloda.shelt.node.service.UptimeService
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val serviceModule = module {
    single<UptimeService> {
        UptimeService(
            osType = OSType.LINUX,
            logger = get()
        )
    }
    singleOf(::ConfigService)
}
