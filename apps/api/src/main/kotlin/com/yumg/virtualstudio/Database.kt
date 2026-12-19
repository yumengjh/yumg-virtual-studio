package com.yumg.virtualstudio

import org.flywaydb.core.Flyway
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

class Database private constructor(private val url: String) {
    init {
        if (url.startsWith("jdbc:sqlite:")) {
            val path = url.removePrefix("jdbc:sqlite:").substringBefore('?')
            File(path).parentFile?.mkdirs()
        }
        Flyway.configure().dataSource(url, null, null).locations("classpath:db/migration").load().migrate()
    }

    fun <T> transaction(block: (Connection) -> T): T = DriverManager.getConnection(url).use { connection ->
        connection.autoCommit = false
        try {
            val result = block(connection)
            connection.commit()
            result
        } catch (error: Throwable) {
            connection.rollback()
            throw error
        }
    }

    fun <T> read(block: (Connection) -> T): T = DriverManager.getConnection(url).use(block)

    companion object { fun create(config: StudioConfig): Database = Database(config.databaseUrl) }
}
