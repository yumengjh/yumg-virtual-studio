package com.yumg.virtualstudio

import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import kotlinx.serialization.json.Json

fun Application.configureSerialization() { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) } }
fun Application.configureErrors() { install(StatusPages) { exception<Throwable> { call, cause -> val status = when(cause) { is IllegalArgumentException -> HttpStatusCode.BadRequest; else -> HttpStatusCode.InternalServerError }; call.respond(status, ErrorResponse("request_failed", cause.message ?: "Request failed")) } } }
