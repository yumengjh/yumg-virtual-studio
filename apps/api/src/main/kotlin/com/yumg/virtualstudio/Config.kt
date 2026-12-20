package com.yumg.virtualstudio

import io.ktor.server.config.*

data class StudioConfig(
    val databaseUrl: String,
    val jwtSecret: String,
    val startingCredits: Int,
    val adminToken: String
) {
    companion object {
        fun from(config: ApplicationConfig) = StudioConfig(
            databaseUrl = config.property("virtualStudio.databaseUrl").getString(),
            jwtSecret = config.property("virtualStudio.jwtSecret").getString(),
            startingCredits = config.property("virtualStudio.startingCredits").getString().toInt(),
            adminToken = config.property("virtualStudio.adminToken").getString()
        )
    }
}
