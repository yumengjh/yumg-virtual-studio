package com.yumg.virtualstudio

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

private suspend fun ApplicationCall.requireUser(services: ServiceContainer, label: String): UserRecord? {
    val raw = request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")
    val user = raw?.let(services.auth::verify)
    if (user == null) {
        respond(HttpStatusCode.Unauthorized, ErrorResponse("unauthorized", "Bearer token required"))
        return null
    }
    return user
}

fun Application.configureRoutes(services: ServiceContainer) {
    routing {
        get("/health") { call.respond(HealthResponse("ok", "virtual-studio-api", "0.1.0")) }
        route("/api/v1") {
            post("/auth/register") { call.respond(HttpStatusCode.Created, services.auth.register(call.receive())) }
            post("/auth/login") { call.respond(services.auth.login(call.receive<LoginRequest>())) }
            get("/scenes") { call.respond(services.scenes.list().map { SceneTemplate(it.id,it.slug,it.name,it.description,it.costPerMinute,it.enabled) }) }
            post("/sessions") {
                val user = call.requireUser(services, "create-session") ?: return@post
                call.respond(HttpStatusCode.Created, services.studio.createSession(user.id, call.receive()))
            }
            get("/sessions/{id}") {
                val user = call.requireUser(services, "get-session") ?: return@get
                call.respond(services.studio.get(user.id, call.parameters["id"]!!))
            }
            post("/sessions/{id}/transition") {
                val user = call.requireUser(services, "transition-session") ?: return@post
                val req = call.receive<ActionRequest>()
                call.respond(services.studio.transition(user.id, call.parameters["id"]!!, SessionState.valueOf(req.action.uppercase())))
            }
            get("/me") {
                val user = call.requireUser(services, "me") ?: return@get
                call.respond(UserResponse(user.id,user.email,user.displayName,services.users.account(user.id).available))
            }
        }
        route("/admin") {
            get("/health") {
                if (call.request.headers[HttpHeaders.Authorization] != "Bearer ${services.config.adminToken}") {
                    call.respond(HttpStatusCode.Unauthorized)
                    return@get
                }
                call.respond(HealthResponse("ok","admin","0.1.0"))
            }
        }
    }
}
