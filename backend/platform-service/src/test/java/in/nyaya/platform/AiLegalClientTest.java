package in.nyaya.platform;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class AiLegalClientTest {
    @Test
    void providesExplicitFallbackWhenNoProviderIsConfigured() {
        var client = new HttpAiLegalClient(RestClient.builder(), "", "", "test-model", Duration.ofSeconds(1));
        var answer = client.answer(new AiLegalClient.AiQuestion(
                "What should I preserve after receiving a notice?", "en-IN", "conversation", "user",
                "KA", "Bengaluru Urban", java.util.List.of()));
        assertThat(answer.fallback()).isTrue();
        assertThat(answer.grounded()).isFalse();
        assertThat(answer.text()).endsWith(
                "This is legal information, not legal advice. Consult a licensed advocate for advice specific to your situation.");
        assertThat(answer.citations()).isEmpty();
    }
}
