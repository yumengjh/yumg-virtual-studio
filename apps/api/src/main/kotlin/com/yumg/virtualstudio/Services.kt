package com.yumg.virtualstudio

import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import java.util.UUID

class ServiceContainer(db: Database, val config: StudioConfig) {
    val users = UserRepository(db)
    val scenes = SceneRepository(db)
    val credits = CreditRepository(db)
    val sessions = SessionRepository(db)
    val auth = AuthService(users, config)
    val studio = StudioService(scenes, sessions, credits, FakeProvider())
}

class AuthService(private val users: UserRepository, private val config: StudioConfig) {
    fun register(request: RegisterRequest): AuthResponse {
        require(request.email.contains('@')) { "A valid email is required" }
        require(request.password.length >= 8) { "Password must be at least 8 characters" }
        require(users.findByEmail(request.email) == null) { "Email is already registered" }
        val user = UserRecord(UUID.randomUUID().toString(), request.email.lowercase(), hash(request.password), request.displayName.trim().ifBlank { "YUMG Creator" }, "USER", Instant.now().toString())
        users.create(user, config.startingCredits)
        return AuthResponse(token(user), user.toResponse(users.account(user.id)))
    }
    fun login(request: LoginRequest): AuthResponse {
        val user = users.findByEmail(request.email) ?: error("Invalid credentials")
        require(user.passwordHash == hash(request.password)) { "Invalid credentials" }
        return AuthResponse(token(user), user.toResponse(users.account(user.id)))
    }
    fun verify(token: String): UserRecord? = token.removePrefix("dev-").let { users.find(it) }
    private fun token(user: UserRecord) = "dev-${user.id}"
    private fun hash(value: String): String = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
    private fun UserRecord.toResponse(account: Account) = UserResponse(id, email, displayName, account.available)
}

interface VideoProvider {
    val name: String
    fun createSession(scene: SceneRecord): ProviderSession
    fun stopSession(providerSessionId: String): ProviderUsage
}
data class ProviderSession(val id: String, val clientToken: String)
data class ProviderUsage(val consumedMinutes: Int)

class FakeProvider : VideoProvider {
    override val name = "fake"
    override fun createSession(scene: SceneRecord) = ProviderSession("fake-${UUID.randomUUID()}", "tk-local-${UUID.randomUUID()}")
    override fun stopSession(providerSessionId: String) = ProviderUsage(1)
}

class StudioService(private val scenes: SceneRepository, private val sessions: SessionRepository, private val credits: CreditRepository, private val provider: VideoProvider) {
    fun createSession(userId: String, request: CreateSessionRequest): SessionResponse {
        val scene = scenes.find(request.sceneSlug) ?: error("Scene not found")
        require(scene.enabled) { "Scene is disabled" }
        val reserve = scene.costPerMinute * request.estimatedMinutes.coerceIn(1, 60)
        require(credits.hold(userId, reserve, request.idempotencyKey, "hold:${request.idempotencyKey}")) { "Insufficient credits" }
        val providerSession = provider.createSession(scene)
        val record = sessions.create(userId, scene.id, provider.name, reserve, request.idempotencyKey) ?: error("Could not create session")
        return record.toResponse()
    }
    fun transition(userId: String, sessionId: String, next: SessionState): SessionResponse {
        val current = sessions.find(sessionId) ?: error("Session not found")
        require(current.userId == userId) { "Forbidden" }
        val changed = sessions.transition(sessionId, next) ?: error("Session not found")
        if (next == SessionState.CLOSED || next == SessionState.FAILED) {
            val spent = if (next == SessionState.FAILED) 0 else changed.scene.costPerMinute
            credits.settle(userId, sessionId, changed.reservedCredits, spent, "settle:$sessionId")
        }
        return changed.toResponse()
    }
    fun get(userId: String, id: String): SessionResponse { val record = sessions.find(id) ?: error("Session not found"); require(record.userId == userId) { "Forbidden" }; return record.toResponse() }
    private fun SessionRecord.toResponse() = SessionResponse(id, SceneTemplate(scene.id, scene.slug, scene.name, scene.description, scene.costPerMinute, scene.enabled), state, reservedCredits, spentCredits, provider)
}
