package in.nyaya.platform;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Duration;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

interface AiLegalClient {
    AiAnswer answer(AiQuestion question);

    record AiQuestion(String text, String language, String conversationId, String userId,
                      String state, String district, List<Map<String,Object>> history) {}
    record Citation(@JsonProperty("source_id") String sourceId, String title, String authority,
                    String provision, String url, String jurisdiction, String version,
                    @JsonProperty("last_reviewed_at") String lastReviewedAt, String excerpt,
                    @JsonProperty("retrieval_score") Double retrievalScore) {}
    record AiAnswer(String text, List<Citation> citations, String provider, String model,
                    boolean grounded, boolean fallback, Object confidence, Object escalation,
                    String disclaimer) {}
}

@Component
class HttpAiLegalClient implements AiLegalClient {
    private static final String DISCLAIMER =
            "This is legal information, not legal advice. Consult a licensed advocate for advice specific to your situation.";
    private final RestClient client;
    private final String model;
    private final boolean configured;

    HttpAiLegalClient(RestClient.Builder builder,
                      @Value("${app.ai.base-url:}") String baseUrl,
                      @Value("${app.ai.api-key:}") String apiKey,
                      @Value("${app.ai.model:legal-grounded}") String model,
                      @Value("${app.ai.timeout:PT25S}") Duration timeout) {
        this.model = model;
        this.configured = baseUrl != null && !baseUrl.isBlank() && apiKey != null && !apiKey.isBlank();
        var configuredBuilder = configured ? builder.baseUrl(baseUrl) : builder.baseUrl("http://127.0.0.1");
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);
        configuredBuilder.requestFactory(requestFactory);
        if (apiKey != null && !apiKey.isBlank()) {
            configuredBuilder.defaultHeader("X-Internal-Service-Token", apiKey);
        }
        this.client = configuredBuilder.build();
    }

    @Override
    public AiAnswer answer(AiQuestion question) {
        if (!configured) return fallback("The AI provider is not configured. Your message was saved; use the lawyer directory or continue with a manual legal workflow.");
        try {
            var request = new LinkedHashMap<String,Object>();
            request.put("request_id", UUID.randomUUID().toString());
            request.put("conversation_id", question.conversationId());
            request.put("user_id", question.userId());
            request.put("question", question.text());
            request.put("language", question.language());
            if (question.state() != null) request.put("state", question.state());
            if (question.district() != null) request.put("district", question.district());
            request.put("history", question.history() == null ? List.of() : question.history());
            request.put("consent_to_cross_session_memory", false);
            ProviderResponse response = client.post().uri("/v1/chat/responses")
                    .contentType(MediaType.APPLICATION_JSON).body(request).retrieve().body(ProviderResponse.class);
            if (response == null || response.answer() == null || response.answer().isBlank()) {
                return fallback("The AI provider returned no answer. Your message was saved for retry.");
            }
            var citations = response.citations() == null ? List.<Citation>of() : response.citations();
            return new AiAnswer(response.answer(),
                    citations, "ai-service", model, !citations.isEmpty(), false,
                    response.confidence(), response.escalation(), response.disclaimer());
        } catch (RestClientException ex) {
            return fallback("The AI service is temporarily unavailable. Your message was saved; please retry later or consult a lawyer.");
        }
    }

    private AiAnswer fallback(String text) {
        return new AiAnswer(text + "\n\n" + DISCLAIMER, List.of(), "local-fallback", model,
                false, true, null, null, DISCLAIMER);
    }

    private record ProviderResponse(String answer, List<Citation> citations, Object confidence,
                                    Object escalation, String disclaimer) {}
}
