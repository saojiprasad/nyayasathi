package in.nyaya.identity;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class TotpServiceTest {
    @Test
    void generatedSecretHasStandardEntropyAndRejectsBadCodes() {
        var service = new TotpService();
        String secret = service.newSecret();
        assertThat(secret).matches("[A-Z2-7]{32}");
        assertThat(service.verify(secret, "abcdef", Instant.parse("2026-01-01T00:00:00Z"))).isFalse();
        assertThat(service.verify(secret, "0000000", Instant.parse("2026-01-01T00:00:00Z"))).isFalse();
    }

    @Test
    void verifiesRfc6238SecretWithSixDigitTruncation() {
        var service = new TotpService();
        assertThat(service.verify("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", "287082", Instant.ofEpochSecond(59)))
                .isTrue();
    }

    @Test
    void totpSecretsAreAuthenticatedAndEncryptedAtRest() {
        var cipher = new TotpSecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
        String encrypted = cipher.encrypt("JBSWY3DPEHPK3PXP");
        assertThat(encrypted).startsWith("v1.").doesNotContain("JBSWY3DPEHPK3PXP");
        assertThat(cipher.decrypt(encrypted)).isEqualTo("JBSWY3DPEHPK3PXP");
        char[] tamperedChars = encrypted.toCharArray();
        tamperedChars[10] = tamperedChars[10] == 'A' ? 'B' : 'A';
        String tampered = new String(tamperedChars);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> cipher.decrypt(tampered))
                .isInstanceOf(IllegalStateException.class);
    }
}
