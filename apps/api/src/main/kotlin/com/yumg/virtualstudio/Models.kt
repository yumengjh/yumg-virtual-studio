package com.yumg.virtualstudio

import kotlinx.serialization.Serializable

@Serializable data class HealthResponse(val status: String, val service: String, val version: String)
@Serializable data class RegisterRequest(val email: String, val password: String, val displayName: String)
@Serializable data class LoginRequest(val email: String, val password: String)
@Serializable data class UserResponse(val id: String, val email: String, val displayName: String, val credits: Int)
@Serializable data class AuthResponse(val token: String, val user: UserResponse)
@Serializable data class SceneTemplate(val id: String, val slug: String, val name: String, val description: String, val costPerMinute: Int, val enabled: Boolean)
@Serializable data class CreateSessionRequest(val sceneSlug: String, val idempotencyKey: String, val estimatedMinutes: Int = 1)
@Serializable data class SessionResponse(val id: String, val scene: SceneTemplate, val state: SessionState, val reservedCredits: Int, val spentCredits: Int, val provider: String)
@Serializable data class ActionRequest(val action: String, val payload: Map<String, String> = emptyMap(), val idempotencyKey: String)
@Serializable data class ErrorResponse(val code: String, val message: String)

enum class SessionState {
    LOCAL_PREVIEW, QUEUED, CONNECTING, WAITING_FRAME, GENERATING, STOPPING, SETTLING, CLOSED, UNKNOWN, FAILED;

    fun canTransitionTo(next: SessionState): Boolean = when (this) {
        LOCAL_PREVIEW -> next == QUEUED || next == CLOSED
        QUEUED -> next == CONNECTING || next == FAILED || next == CLOSED
        CONNECTING -> next == WAITING_FRAME || next == FAILED || next == UNKNOWN
        WAITING_FRAME -> next == GENERATING || next == FAILED || next == UNKNOWN
        GENERATING -> next == STOPPING || next == UNKNOWN || next == FAILED
        STOPPING -> next == SETTLING || next == UNKNOWN
        SETTLING -> next == CLOSED || next == UNKNOWN
        UNKNOWN -> next == SETTLING || next == CLOSED
        CLOSED, FAILED -> false
    }
}

enum class LedgerKind { GRANT, HOLD, RELEASE, SPEND, REFUND }
data class Account(val available: Int, val held: Int, val lifetimeGranted: Int, val lifetimeSpent: Int)
data class UserRecord(val id: String, val email: String, val passwordHash: String, val displayName: String, val role: String, val createdAt: String)
data class SceneRecord(val id: String, val slug: String, val name: String, val description: String, val promptTemplate: String, val enabled: Boolean, val costPerMinute: Int)
data class SessionRecord(val id: String, val userId: String, val scene: SceneRecord, val provider: String, val providerSessionId: String?, val state: SessionState, val reservedCredits: Int, val spentCredits: Int)
