package in.nyaya.identity;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.slf4j.MDC;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class AuthRepository {
    private final JdbcClient db;
    AuthRepository(JdbcClient db) { this.db = db; }

    Optional<UserRow> findByEmail(String email) {
        return db.sql("""
                SELECT id, tenant_id, email, password_hash, display_name, status::text,
                       totp_secret, totp_enabled, locked_until
                  FROM users WHERE email=:email AND deleted_at IS NULL
                """).param("email", email).query(AuthRepository::user).optional();
    }

    Optional<UserRow> findById(UUID id) {
        return db.sql("""
                SELECT id, tenant_id, email, password_hash, display_name, status::text,
                       totp_secret, totp_enabled, locked_until
                  FROM users WHERE id=:id AND deleted_at IS NULL
                """).param("id", id).query(AuthRepository::user).optional();
    }

    List<String> roles(UUID userId) {
        return db.sql("SELECT role::text FROM user_roles WHERE user_id=:id")
                .param("id", userId).query(String.class).list();
    }

    List<String> permissions(UUID userId) {
        return db.sql("""
                SELECT DISTINCT rp.permission_code
                  FROM user_roles ur JOIN role_permissions rp ON rp.role=ur.role
                 WHERE ur.user_id=:id ORDER BY rp.permission_code
                """).param("id", userId).query(String.class).list();
    }

    boolean createUser(UUID id, String email, String passwordHash, String displayName, String language) {
        int created = db.sql("""
                INSERT INTO users(id, tenant_id, email, password_hash, display_name, preferred_language,status)
                VALUES (:id, :id, :email, :password, :name, :language,'PENDING')
                ON CONFLICT(email) DO NOTHING
                """).param("id", id).param("email", email).param("password", passwordHash)
                .param("name", displayName).param("language", language).update();
        if (created == 0) return false;
        db.sql("INSERT INTO user_roles(user_id, role) VALUES (:id, 'CITIZEN')")
                .param("id", id).update();
        return true;
    }

    void createEmailVerification(UUID userId, UUID tenantId, String email, String tokenHash,
                                 String tokenCiphertext, Instant expiresAt) {
        purgeExpiredEmailVerificationSecrets();
        UUID verificationId = UUID.randomUUID();
        db.sql("""
                INSERT INTO email_verification_tokens(id,user_id,tenant_id,token_hash,expires_at)
                VALUES (:id,:user,:tenant,:hash,:expires)
                """).param("id", verificationId).param("user", userId).param("tenant", tenantId).param("hash", tokenHash)
                .param("expires", expiresAt).update();
        db.sql("""
                INSERT INTO notifications(tenant_id,user_id,channel,template_key,payload)
                VALUES (:tenant,:user,'EMAIL','verify-email',
                        jsonb_build_object('recipient',:email,'verification_id',:verificationId,
                                           'verification_token_ciphertext',:token))
                """).param("tenant", tenantId).param("user", userId).param("email", email)
                .param("verificationId", verificationId.toString()).param("token", tokenCiphertext).update();
    }

    boolean canIssueEmailVerification(UUID userId, Instant threshold) {
        return db.sql("""
                SELECT NOT EXISTS (
                    SELECT 1 FROM email_verification_tokens
                     WHERE user_id=:user AND created_at>:threshold
                )
                """).param("user", userId).param("threshold", threshold).query(Boolean.class).single();
    }

    void replaceEmailVerification(UUID userId, UUID tenantId, String email, String tokenHash,
                                  String tokenCiphertext, Instant expiresAt) {
        db.sql("""
                UPDATE email_verification_tokens SET used_at=COALESCE(used_at,now())
                 WHERE user_id=:user AND used_at IS NULL
                """).param("user", userId).update();
        db.sql("""
                UPDATE notifications SET payload=payload-'verification_token_ciphertext'
                 WHERE user_id=:user AND template_key='verify-email'
                """).param("user", userId).update();
        createEmailVerification(userId, tenantId, email, tokenHash, tokenCiphertext, expiresAt);
    }

    Optional<String> latestVerificationCiphertext(String email) {
        return db.sql("""
                SELECT n.payload->>'verification_token_ciphertext'
                  FROM notifications n JOIN users u ON u.id=n.user_id
                  JOIN email_verification_tokens t
                    ON t.id=(n.payload->>'verification_id')::uuid
                 WHERE u.email=:email AND u.status='PENDING' AND n.template_key='verify-email'
                   AND jsonb_exists(n.payload,'verification_token_ciphertext')
                   AND t.used_at IS NULL AND t.expires_at>now()
                 ORDER BY n.created_at DESC LIMIT 1
                """).param("email", email).query(String.class).optional();
    }

    private void purgeExpiredEmailVerificationSecrets() {
        db.sql("""
                UPDATE email_verification_tokens SET used_at=COALESCE(used_at,now())
                 WHERE used_at IS NULL AND expires_at<=now()
                """).update();
        db.sql("""
                UPDATE notifications SET payload=payload-'verification_token_ciphertext'
                 WHERE template_key='verify-email' AND created_at<now()-interval '24 hours'
                """).update();
    }

    Optional<EmailVerificationRow> lockEmailVerification(String tokenHash) {
        return db.sql("""
                SELECT id,user_id,tenant_id,expires_at,used_at
                  FROM email_verification_tokens WHERE token_hash=:hash FOR UPDATE
                """).param("hash", tokenHash).query((rs, n) -> new EmailVerificationRow(
                        rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
                        rs.getObject("tenant_id", UUID.class), rs.getTimestamp("expires_at").toInstant(),
                        rs.getTimestamp("used_at") == null ? null : rs.getTimestamp("used_at").toInstant())).optional();
    }

    void consumeEmailVerification(UUID tokenId, UUID userId) {
        db.sql("UPDATE email_verification_tokens SET used_at=now() WHERE id=:id AND used_at IS NULL")
                .param("id", tokenId).update();
        db.sql("""
                UPDATE email_verification_tokens SET used_at=COALESCE(used_at,now())
                 WHERE user_id=:user AND used_at IS NULL
                """).param("user", userId).update();
        db.sql("""
                UPDATE users SET status='ACTIVE',email_verified_at=now(),updated_at=now()
                 WHERE id=:user AND status='PENDING'
                """).param("user", userId).update();
        db.sql("""
                UPDATE notifications SET payload=payload-'verification_token_ciphertext'
                 WHERE user_id=:user AND template_key='verify-email'
                """).param("user", userId).update();
    }

    void successfulLogin(UUID id) {
        db.sql("UPDATE users SET last_login_at=now(), failed_login_count=0, locked_until=NULL, updated_at=now() WHERE id=:id")
                .param("id", id).update();
    }

    void failedLogin(UUID id) {
        db.sql("""
                UPDATE users
                   SET failed_login_count=failed_login_count+1,
                       locked_until=CASE WHEN failed_login_count+1 >= 5 THEN now()+interval '15 minutes' ELSE locked_until END,
                       updated_at=now()
                 WHERE id=:id
                """).param("id", id).update();
    }

    void saveTotpSecret(UUID id, String secret) {
        db.sql("UPDATE users SET totp_secret=:secret, totp_enabled=false, updated_at=now() WHERE id=:id")
                .param("secret", secret).param("id", id).update();
    }

    void enableTotp(UUID id) {
        db.sql("UPDATE users SET totp_enabled=true, updated_at=now() WHERE id=:id AND totp_secret IS NOT NULL")
                .param("id", id).update();
    }

    void createSession(UUID id, UserRow user, String tokenHash, Instant expiresAt, String userAgent, String ip) {
        db.sql("""
                INSERT INTO refresh_sessions(id,user_id,tenant_id,token_hash,expires_at,user_agent,ip_address)
                VALUES (:id,:userId,:tenant,:hash,:expires,:ua,NULLIF(:ip,'')::inet)
                """).param("id", id).param("userId", user.id()).param("tenant", user.tenantId())
                .param("hash", tokenHash).param("expires", expiresAt).param("ua", userAgent).param("ip", ip == null ? "" : ip).update();
    }

    Optional<SessionRow> findSession(String tokenHash) {
        return db.sql("""
                SELECT id,user_id,tenant_id,expires_at,revoked_at
                  FROM refresh_sessions WHERE token_hash=:hash
                """).param("hash", tokenHash).query((rs, n) -> new SessionRow(
                        rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
                        rs.getObject("tenant_id", UUID.class), rs.getTimestamp("expires_at").toInstant(),
                        rs.getTimestamp("revoked_at") == null ? null : rs.getTimestamp("revoked_at").toInstant())).optional();
    }

    int rotateSession(UUID oldId, UUID newId) {
        return db.sql("""
                UPDATE refresh_sessions SET revoked_at=now(), replaced_by=:newId, last_used_at=now()
                 WHERE id=:id AND revoked_at IS NULL AND expires_at>now()
                """).param("newId", newId).param("id", oldId).update();
    }

    void revokeSession(UUID sessionId, UUID userId) {
        db.sql("UPDATE refresh_sessions SET revoked_at=COALESCE(revoked_at,now()) WHERE id=:id AND user_id=:user")
                .param("id", sessionId).param("user", userId).update();
    }

    void revokeByToken(String hash) {
        db.sql("UPDATE refresh_sessions SET revoked_at=COALESCE(revoked_at,now()) WHERE token_hash=:hash")
                .param("hash", hash).update();
    }

    List<SessionView> sessions(UUID userId) {
        return db.sql("""
                SELECT id,user_agent,host(ip_address) ip_address,created_at,last_used_at,expires_at,revoked_at
                  FROM refresh_sessions WHERE user_id=:id ORDER BY created_at DESC LIMIT 100
                """).param("id", userId).query((rs, n) -> new SessionView(
                        rs.getObject("id", UUID.class), rs.getString("user_agent"), rs.getString("ip_address"),
                        rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("last_used_at").toInstant(),
                        rs.getTimestamp("expires_at").toInstant(), rs.getTimestamp("revoked_at") != null)).list();
    }

    void audit(UUID tenant, UUID user, String action, String outcome, String ip, String userAgent) {
        db.sql("""
                INSERT INTO audit_events(tenant_id,actor_user_id,action,outcome,ip_address,user_agent,trace_id)
                VALUES (:tenant,:user,:action,:outcome,NULLIF(:ip,'')::inet,:ua,:trace)
                """).param("tenant", tenant).param("user", user).param("action", action).param("outcome", outcome)
                .param("ip", ip == null ? "" : ip).param("ua", userAgent).param("trace", MDC.get("traceId")).update();
    }

    private static UserRow user(ResultSet rs, int row) throws SQLException {
        var lock = rs.getTimestamp("locked_until");
        return new UserRow(rs.getObject("id", UUID.class), rs.getObject("tenant_id", UUID.class),
                rs.getString("email"), rs.getString("password_hash"), rs.getString("display_name"),
                rs.getString("status"), rs.getString("totp_secret"), rs.getBoolean("totp_enabled"),
                lock == null ? null : lock.toInstant());
    }

    record UserRow(UUID id, UUID tenantId, String email, String passwordHash, String displayName,
                   String status, String totpSecret, boolean totpEnabled, Instant lockedUntil) {}
    record SessionRow(UUID id, UUID userId, UUID tenantId, Instant expiresAt, Instant revokedAt) {}
    record EmailVerificationRow(UUID id, UUID userId, UUID tenantId, Instant expiresAt, Instant usedAt) {}
    record SessionView(UUID id, String userAgent, String ipAddress, Instant createdAt,
                       Instant lastUsedAt, Instant expiresAt, boolean revoked) {}
}
