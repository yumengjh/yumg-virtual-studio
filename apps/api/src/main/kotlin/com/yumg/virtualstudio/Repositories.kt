package com.yumg.virtualstudio

import java.sql.Connection
import java.sql.ResultSet

class UserRepository(private val db: Database) {
    fun findByEmail(email: String): UserRecord? = db.read { c -> c.prepareStatement("SELECT * FROM users WHERE email = ?").use { s -> s.setString(1, email.lowercase()); s.executeQuery().use { it.nextOrNull()?.toUser() } } }
    fun find(id: String): UserRecord? = db.read { c -> c.prepareStatement("SELECT * FROM users WHERE id = ?").use { s -> s.setString(1, id); s.executeQuery().use { it.nextOrNull()?.toUser() } } }
    fun create(user: UserRecord, startingCredits: Int) = db.transaction { c ->
        c.prepareStatement("INSERT INTO users(id,email,password_hash,display_name,role,created_at) VALUES(?,?,?,?,?,?)").use { s ->
            s.setString(1, user.id); s.setString(2, user.email.lowercase()); s.setString(3, user.passwordHash); s.setString(4, user.displayName); s.setString(5, user.role); s.setString(6, user.createdAt); s.executeUpdate()
        }
        c.prepareStatement("INSERT INTO credit_accounts(user_id,available,held,lifetime_granted,lifetime_spent,updated_at) VALUES(?,?,?,?,?,?)").use { s ->
            s.setString(1, user.id); s.setInt(2, startingCredits); s.setInt(3, 0); s.setInt(4, startingCredits); s.setInt(5, 0); s.setString(6, user.createdAt); s.executeUpdate()
        }
        c.prepareStatement("INSERT INTO credit_ledger(id,user_id,kind,amount,idempotency_key,metadata_json,created_at) VALUES(?,?,?,?,?,?,?)").use { s ->
            s.setString(1, "grant-${user.id}"); s.setString(2, user.id); s.setString(3, LedgerKind.GRANT.name); s.setInt(4, startingCredits); s.setString(5, "signup:${user.id}"); s.setString(6, "{}"); s.setString(7, user.createdAt); s.executeUpdate()
        }
    }
    fun account(userId: String): Account = db.read { c -> c.prepareStatement("SELECT available,held,lifetime_granted,lifetime_spent FROM credit_accounts WHERE user_id=?").use { s -> s.setString(1, userId); s.executeQuery().use { r -> if (!r.next()) Account(0,0,0,0) else Account(r.getInt(1),r.getInt(2),r.getInt(3),r.getInt(4)) } } }
}

class SceneRepository(private val db: Database) {
    fun list(): List<SceneRecord> = db.read { c -> c.prepareStatement("SELECT * FROM scene_templates WHERE enabled=1 ORDER BY slug").use { s -> s.executeQuery().use { r -> buildList { while (r.next()) add(r.toScene()) } } } }
    fun find(slug: String): SceneRecord? = db.read { c -> c.prepareStatement("SELECT * FROM scene_templates WHERE slug=?").use { s -> s.setString(1, slug); s.executeQuery().use { it.nextOrNull()?.toScene() } } }
}

class CreditRepository(private val db: Database) {
    fun hold(userId: String, amount: Int, sessionId: String, key: String): Boolean = db.transaction { c ->
        if (ledgerExists(c, key)) return@transaction true
        val updated = c.prepareStatement("UPDATE credit_accounts SET available=available-?, held=held+?, updated_at=datetime('now') WHERE user_id=? AND available>=?").use { s -> s.setInt(1, amount); s.setInt(2, amount); s.setString(3, userId); s.setInt(4, amount); s.executeUpdate() }
        if (updated != 1) return@transaction false
        insertLedger(c, userId, sessionId, LedgerKind.HOLD, -amount, key)
        true
    }
    fun settle(userId: String, sessionId: String, held: Int, spent: Int, key: String): Boolean = db.transaction { c ->
        if (ledgerExists(c, key)) return@transaction true
        val release = held - spent
        c.prepareStatement("UPDATE credit_accounts SET available=available+?, held=held-?, lifetime_spent=lifetime_spent+?, updated_at=datetime('now') WHERE user_id=? AND held>=?").use { s -> s.setInt(1, release); s.setInt(2, held); s.setInt(3, spent); s.setString(4, userId); s.setInt(5, held); s.executeUpdate() }
        insertLedger(c, userId, sessionId, if (spent == 0) LedgerKind.RELEASE else LedgerKind.SPEND, -spent, key)
        true
    }
    private fun ledgerExists(c: Connection, key: String) = c.prepareStatement("SELECT 1 FROM credit_ledger WHERE idempotency_key=?").use { s -> s.setString(1, key); s.executeQuery().use { it.next() } }
    private fun insertLedger(c: Connection, userId: String, sessionId: String, kind: LedgerKind, amount: Int, key: String) = c.prepareStatement("INSERT INTO credit_ledger(id,user_id,session_id,kind,amount,idempotency_key,created_at) VALUES(?,?,?,?,?,?,datetime('now'))").use { s -> s.setString(1, "ledger-${java.util.UUID.randomUUID()}"); s.setString(2,userId); s.setString(3,sessionId); s.setString(4,kind.name); s.setInt(5,amount); s.setString(6,key); s.executeUpdate() }
}

class SessionRepository(private val db: Database) {
    fun create(userId: String, sceneId: String, provider: String, reserved: Int, key: String): SessionRecord? = db.transaction { c ->
        val id = "session-${java.util.UUID.randomUUID()}"
        c.prepareStatement("INSERT INTO studio_sessions(id,user_id,scene_id,provider,state,reserved_credits,idempotency_key,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?)").use { s -> s.setString(1,id);s.setString(2,userId);s.setString(3,sceneId);s.setString(4,provider);s.setString(5,SessionState.QUEUED.name);s.setInt(6,reserved);s.setString(7,key);s.setString(8,java.time.Instant.now().toString());s.setString(9,java.time.Instant.now().toString());s.executeUpdate() }
        null
    }
    fun find(id: String): SessionRecord? = db.read { c -> sessionQuery(c, "WHERE ss.id=?", listOf(id)).firstOrNull() }
    fun transition(id: String, next: SessionState): SessionRecord? = db.transaction { c ->
        val current = sessionQuery(c, "WHERE ss.id=?", listOf(id)).firstOrNull() ?: return@transaction null
        require(current.state.canTransitionTo(next)) { "Invalid transition ${current.state} -> $next" }
        c.prepareStatement("UPDATE studio_sessions SET state=?,updated_at=datetime('now'),closed_at=CASE WHEN ? IN ('CLOSED','FAILED') THEN datetime('now') ELSE closed_at END WHERE id=?").use { s -> s.setString(1,next.name);s.setString(2,next.name);s.setString(3,id);s.executeUpdate() }
        sessionQuery(c, "WHERE ss.id=?", listOf(id)).firstOrNull()
    }
    private fun sessionQuery(c: Connection, where: String, args: List<String>): List<SessionRecord> = c.prepareStatement("SELECT ss.*, st.slug, st.name, st.description, st.prompt_template, st.enabled, st.cost_per_minute FROM studio_sessions ss JOIN scene_templates st ON st.id=ss.scene_id $where").use { s -> args.forEachIndexed { i,v -> s.setString(i+1,v) }; s.executeQuery().use { r -> buildList { while(r.next()) add(r.toSession()) } } }
}

private fun ResultSet.nextOrNull(): ResultSet? = if (next()) this else null
private fun ResultSet.toUser() = UserRecord(getString("id"),getString("email"),getString("password_hash"),getString("display_name"),getString("role"),getString("created_at"))
private fun ResultSet.toScene() = SceneRecord(getString("id"),getString("slug"),getString("name"),getString("description"),getString("prompt_template"),getInt("enabled") == 1,getInt("cost_per_minute"))
private fun ResultSet.toSession() = SessionRecord(getString("id"),getString("user_id"),SceneRecord(getString("scene_id"),getString("slug"),getString("name"),getString("description"),getString("prompt_template"),getInt("enabled") == 1,getInt("cost_per_minute")),getString("provider"),getString("provider_session_id"),SessionState.valueOf(getString("state")),getInt("reserved_credits"),getInt("spent_credits"))
