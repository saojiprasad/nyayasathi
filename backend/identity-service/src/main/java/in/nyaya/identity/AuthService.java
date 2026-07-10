package in.nyaya.identity;

import in.nyaya.common.api.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
class AuthService {
    private static final String REGISTRATION_MESSAGE =
            "If the address can be registered, a verification message will be sent.";
    private final AuthRepository repository;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final TotpService totp;
    private final TotpSecretCipher totpSecrets;
    private final Clock clock = Clock.systemUTC();
    private final SecureRandom random = new SecureRandom();
    private final String issuer;
    private final String audience;
    private final Duration accessTtl;
    private final Duration refreshTtl;
    private final String dummyPasswordHash;
    private final String devVerificationKey;

    AuthService(AuthRepository repository, PasswordEncoder passwords, JwtEncoder encoder, TotpService totp,
                TotpSecretCipher totpSecrets,
                @Value("${security.jwt.issuer}") String issuer,
                @Value("${security.jwt.audience}") String audience,
                @Value("${security.jwt.access-ttl}") Duration accessTtl,
                @Value("${security.jwt.refresh-ttl}") Duration refreshTtl,
                @Value("${app.auth.dev-verification-key:}") String devVerificationKey) {
        this.repository = repository;
        this.passwords = passwords;
        this.encoder = encoder;
        this.totp = totp;
        this.totpSecrets = totpSecrets;
        this.issuer = issuer;
        this.audience = audience;
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
        this.devVerificationKey = devVerificationKey;
        this.dummyPasswordHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    RegistrationAccepted register(String email, String password, String name, String language, ClientInfo client) {
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        String passwordHash = passwords.encode(password);
        if (repository.findByEmail(normalized).isPresent()) {
            return new RegistrationAccepted(REGISTRATION_MESSAGE);
        }
        UUID id = UUID.randomUUID();
        if (!repository.createUser(id, normalized, passwordHash, name.strip(), language)) {
            return new RegistrationAccepted(REGISTRATION_MESSAGE);
        }
        String verificationToken = newOpaqueToken();
        repository.createEmailVerification(id, id, normalized, sha256(verificationToken),
                totpSecrets.encrypt(verificationToken), clock.instant().plus(Duration.ofHours(24)));
        repository.audit(id, id, "AUTH_REGISTER", "SUCCESS", client.ip(), client.userAgent());
        return new RegistrationAccepted(REGISTRATION_MESSAGE);
    }

    @Transactional
    RegistrationAccepted resendVerification(String email, String password, ClientInfo client) {
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        var candidate = repository.findByEmail(normalized);
        String storedHash = candidate.map(AuthRepository.UserRow::passwordHash).orElse(dummyPasswordHash);
        boolean passwordValid = passwords.matches(password, storedHash);
        if (candidate.isPresent() && passwordValid && "PENDING".equals(candidate.get().status())
                && repository.canIssueEmailVerification(candidate.get().id(), clock.instant().minusSeconds(60))) {
            var user = candidate.get();
            String token = newOpaqueToken();
            repository.replaceEmailVerification(user.id(), user.tenantId(), user.email(), sha256(token),
                    totpSecrets.encrypt(token), clock.instant().plus(Duration.ofHours(24)));
            repository.audit(user.tenantId(), user.id(), "AUTH_EMAIL_VERIFICATION_RESENT", "SUCCESS",
                    client.ip(), client.userAgent());
        }
        return new RegistrationAccepted(REGISTRATION_MESSAGE);
    }

    DevVerificationToken devVerificationToken(String email, String suppliedKey) {
        if (devVerificationKey == null || devVerificationKey.isBlank() || suppliedKey == null
                || !MessageDigest.isEqual(devVerificationKey.getBytes(StandardCharsets.UTF_8),
                suppliedKey.getBytes(StandardCharsets.UTF_8))) {
            throw ApiException.notFound("Development verification endpoint");
        }
        String ciphertext = repository.latestVerificationCiphertext(email.strip().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> ApiException.notFound("Pending verification"));
        return new DevVerificationToken(totpSecrets.decrypt(ciphertext));
    }

    @Transactional
    void verifyEmail(String token, ClientInfo client) {
        var row = repository.lockEmailVerification(sha256(token))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "invalid-verification",
                        "Verification token is invalid or expired"));
        if (row.usedAt() != null || row.expiresAt().isBefore(clock.instant())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "invalid-verification",
                    "Verification token is invalid or expired");
        }
        repository.consumeEmailVerification(row.id(), row.userId());
        repository.audit(row.tenantId(), row.userId(), "AUTH_EMAIL_VERIFIED", "SUCCESS",
                client.ip(), client.userAgent());
    }

    @Transactional(noRollbackFor = ApiException.class)
    Tokens login(String email, String password, String totpCode, ClientInfo client) {
        var candidate = repository.findByEmail(email.strip().toLowerCase(Locale.ROOT));
        String storedHash = candidate.map(AuthRepository.UserRow::passwordHash).orElse(dummyPasswordHash);
        if (!passwords.matches(password, storedHash) || candidate.isEmpty()) {
            candidate.ifPresent(user -> {
                repository.failedLogin(user.id());
                repository.audit(user.tenantId(), user.id(), "AUTH_LOGIN", "FAILED", client.ip(), client.userAgent());
            });
            throw unauthorized("Email or password is incorrect");
        }
        var user = candidate.get();
        if ("PENDING".equals(user.status())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "email-verification-required",
                    "Email verification is required");
        }
        if (!"ACTIVE".equals(user.status())) throw unauthorized("Email or password is incorrect");
        if (user.lockedUntil() != null && user.lockedUntil().isAfter(clock.instant())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "account-locked", "Account is temporarily locked");
        }
        if (user.totpEnabled() && (totpCode == null
                || !totp.verify(totpSecrets.decrypt(user.totpSecret()), totpCode, clock.instant()))) {
            repository.audit(user.tenantId(), user.id(), "AUTH_MFA", "FAILED", client.ip(), client.userAgent());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "mfa-required", "A valid authenticator code is required");
        }
        repository.successfulLogin(user.id());
        repository.audit(user.tenantId(), user.id(), "AUTH_LOGIN", "SUCCESS", client.ip(), client.userAgent());
        return issue(user, repository.roles(user.id()), client, null);
    }

    @Transactional
    Tokens refresh(String refreshToken, ClientInfo client) {
        String hash = sha256(refreshToken);
        var old = repository.findSession(hash).orElseThrow(() -> unauthorized("Refresh token is invalid"));
        if (old.revokedAt() != null || old.expiresAt().isBefore(clock.instant())) throw unauthorized("Refresh token is expired or revoked");
        var user = repository.findById(old.userId()).orElseThrow(() -> unauthorized("Account no longer exists"));
        if (!"ACTIVE".equals(user.status())) throw unauthorized("Account is not active");
        UUID replacementId = UUID.randomUUID();
        var tokens = issue(user, repository.roles(user.id()), client, replacementId);
        if (repository.rotateSession(old.id(), replacementId) != 1) {
            throw unauthorized("Refresh token was already used");
        }
        repository.audit(user.tenantId(), user.id(), "AUTH_REFRESH", "SUCCESS", client.ip(), client.userAgent());
        return tokens;
    }

    @Transactional
    void logout(String refreshToken, UUID actor, ClientInfo client) {
        repository.revokeByToken(sha256(refreshToken));
        repository.findById(actor).ifPresent(user ->
                repository.audit(user.tenantId(), actor, "AUTH_LOGOUT", "SUCCESS", client.ip(), client.userAgent()));
    }

    List<AuthRepository.SessionView> sessions(UUID actor) { return repository.sessions(actor); }
    void revokeSession(UUID actor, UUID sessionId) { repository.revokeSession(sessionId, actor); }

    @Transactional
    TotpSetup beginTotp(UUID actor) {
        var user = repository.findById(actor).orElseThrow(() -> ApiException.notFound("Account"));
        String secret = totp.newSecret();
        repository.saveTotpSecret(actor, totpSecrets.encrypt(secret));
        String label = url(user.email());
        String uri = "otpauth://totp/Nyaya:" + label + "?secret=" + secret + "&issuer=Nyaya&algorithm=SHA1&digits=6&period=30";
        return new TotpSetup(secret, uri);
    }

    @Transactional
    void confirmTotp(UUID actor, String code) {
        var user = repository.findById(actor).orElseThrow(() -> ApiException.notFound("Account"));
        if (user.totpSecret() == null || !totp.verify(totpSecrets.decrypt(user.totpSecret()), code, clock.instant())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "invalid-totp", "Authenticator code is invalid");
        }
        repository.enableTotp(actor);
        repository.audit(user.tenantId(), actor, "AUTH_MFA_ENABLED", "SUCCESS", null, null);
    }

    private Tokens issue(AuthRepository.UserRow user, List<String> roles, ClientInfo client, UUID forcedSessionId) {
        Instant now = clock.instant();
        List<String> permissions = repository.permissions(user.id());
        var claims = JwtClaimsSet.builder().issuer(issuer).subject(user.id().toString())
                .audience(List.of(audience)).issuedAt(now).expiresAt(now.plus(accessTtl))
                .id(UUID.randomUUID().toString()).claim("tenant_id", user.tenantId().toString())
                .claim("roles", roles).claim("permissions", permissions)
                .claim("name", user.displayName()).build();
        String access = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(), claims)).getTokenValue();
        String refresh = newOpaqueToken();
        UUID sessionId = forcedSessionId == null ? UUID.randomUUID() : forcedSessionId;
        repository.createSession(sessionId, user, sha256(refresh), now.plus(refreshTtl), client.userAgent(), client.ip());
        return new Tokens(access, refresh, "Bearer", accessTtl.toSeconds(), user.id(), user.tenantId(),
                roles, permissions, user.totpEnabled());
    }

    private static String sha256(String value) {
        if (value == null || value.isBlank()) throw unauthorized("Refresh token is required");
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }

    private String newOpaqueToken() {
        byte[] bytes = new byte[48];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String url(String value) {
        return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
    private static ApiException unauthorized(String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, "invalid-credentials", message);
    }

    record Tokens(String accessToken, String refreshToken, String tokenType, long expiresIn,
                  UUID userId, UUID tenantId, List<String> roles, List<String> permissions, boolean mfaEnabled) {}
    record RegistrationAccepted(String message) {}
    record DevVerificationToken(String token) {}
    record ClientInfo(String ip, String userAgent) {}
    record TotpSetup(String secret, String provisioningUri) {}
}

@Service
class TotpService {
    private static final char[] ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();
    private final SecureRandom random = new SecureRandom();

    String newSecret() {
        byte[] bytes = new byte[20];
        random.nextBytes(bytes);
        return encodeBase32(bytes);
    }

    boolean verify(String base32Secret, String code, Instant now) {
        if (base32Secret == null || code == null || !code.matches("[0-9]{6}")) return false;
        long counter = now.getEpochSecond() / 30;
        for (long drift = -1; drift <= 1; drift++) {
            if (MessageDigest.isEqual(code.getBytes(StandardCharsets.US_ASCII),
                    generate(base32Secret, counter + drift).getBytes(StandardCharsets.US_ASCII))) return true;
        }
        return false;
    }

    private String generate(String secret, long counter) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(decodeBase32(secret), "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array());
            int offset = hash[hash.length - 1] & 0xf;
            int binary = ((hash[offset] & 0x7f) << 24) | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8) | (hash[offset + 3] & 0xff);
            return String.format(Locale.ROOT, "%06d", binary % 1_000_000);
        } catch (Exception ex) { throw new IllegalStateException("Unable to calculate TOTP", ex); }
    }

    private static String encodeBase32(byte[] data) {
        StringBuilder out = new StringBuilder();
        int buffer = 0, bits = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xff); bits += 8;
            while (bits >= 5) { out.append(ALPHABET[(buffer >> (bits -= 5)) & 31]); }
        }
        if (bits > 0) out.append(ALPHABET[(buffer << (5 - bits)) & 31]);
        return out.toString();
    }

    private static byte[] decodeBase32(String input) {
        var bytes = new ArrayList<Byte>();
        int buffer = 0, bits = 0;
        for (char c : input.toUpperCase(Locale.ROOT).toCharArray()) {
            int value = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(c);
            if (value < 0) continue;
            buffer = (buffer << 5) | value; bits += 5;
            if (bits >= 8) { bytes.add((byte) ((buffer >> (bits -= 8)) & 0xff)); }
        }
        byte[] result = new byte[bytes.size()];
        for (int i = 0; i < result.length; i++) result[i] = bytes.get(i);
        return result;
    }
}

@Service
class TotpSecretCipher {
    private final byte[] key;
    private final SecureRandom random = new SecureRandom();

    TotpSecretCipher(@Value("${security.mfa.encryption-key}") String encodedKey) {
        try {
            this.key = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("FIELD_ENCRYPTION_KEY must be valid Base64", ex);
        }
        if (key.length != 32) throw new IllegalStateException("FIELD_ENCRYPTION_KEY must decode to exactly 32 bytes");
    }

    String encrypt(String plaintext) {
        try {
            byte[] nonce = new byte[12];
            random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] packed = ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array();
            return "v1." + Base64.getUrlEncoder().withoutPadding().encodeToString(packed);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to encrypt authenticator secret", ex);
        }
    }

    String decrypt(String stored) {
        try {
            if (stored == null || !stored.startsWith("v1.")) throw new IllegalArgumentException("Unsupported secret version");
            byte[] packed = Base64.getUrlDecoder().decode(stored.substring(3));
            if (packed.length < 29) throw new IllegalArgumentException("Encrypted secret is truncated");
            byte[] nonce = java.util.Arrays.copyOfRange(packed, 0, 12);
            byte[] encrypted = java.util.Arrays.copyOfRange(packed, 12, packed.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to decrypt authenticator secret", ex);
        }
    }
}
