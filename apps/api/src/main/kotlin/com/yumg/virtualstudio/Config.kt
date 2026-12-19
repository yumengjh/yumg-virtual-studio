package com.yumg.virtualstudio

import com.typesafe.config.Config

data class StudioConfig(
    val databaseUrl: String,
    val jwtSecret: String,
    val startingCredits: Int,
    val adminToken: String
) {
    companion object {
        fun from(config: Config) = StudioConfig(
            databaseUrl = config.getString("virtualStudio.databaseUrl"),
            jwtSecret = config.getString("virtualStudio.jwtSecret"),
            startingCredits = config.getInt("virtualStudio.startingCredits"),
            adminToken = config.getString("virtualStudio.adminToken")
        )
    }
}
