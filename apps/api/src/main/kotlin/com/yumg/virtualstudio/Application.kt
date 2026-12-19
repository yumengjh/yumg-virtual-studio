package com.yumg.virtualstudio

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*

fun main() {
    embeddedServer(Netty, port = System.getenv("PORT")?.toIntOrNull() ?: 8080, module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    val config = StudioConfig.from(environment.config)
    val database = Database.create(config)
    val services = ServiceContainer(database, config)
    configureSerialization()
    configureErrors()
    configureRoutes(services)
}
