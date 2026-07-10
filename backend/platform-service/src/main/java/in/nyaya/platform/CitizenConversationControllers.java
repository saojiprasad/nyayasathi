package in.nyaya.platform;

import in.nyaya.common.api.ApiException;
import in.nyaya.common.security.CurrentActor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static in.nyaya.platform.ApiSupport.params;

@RestController
@RequestMapping("/api/v1/citizens/me")
@Tag(name = "Citizen profile and privacy")
class CitizenController {
    private final PlatformStore store;
    CitizenController(PlatformStore store) { this.store = store; }

    @GetMapping
    Map<String, Object> profile(Authentication authentication) {
        var actor = CurrentActor.from(authentication);
        return store.required("Citizen profile", """
                SELECT u.id,u.email,u.display_name,u.preferred_language,p.date_of_birth,p.gender,p.occupation,
                       p.state_code,p.district,p.pin_code,p.address_line,p.accessibility_needs,p.profile_data
                  FROM users u LEFT JOIN citizen_profiles p ON p.user_id=u.id AND p.tenant_id=:tenant
                 WHERE u.id=:user AND u.tenant_id=:tenant AND u.deleted_at IS NULL
                """, params("user", actor.userId(), "tenant", actor.tenantId()));
    }

    @PutMapping
    @Transactional
    @Operation(summary = "Create or replace the authenticated citizen's profile")
    Map<String, Object> update(@Valid @RequestBody ProfileRequest body, Authentication authentication) {
        var actor = CurrentActor.from(authentication);
        store.update("""
                UPDATE users SET display_name=:name,preferred_language=:language,updated_at=now()
                 WHERE id=:user AND tenant_id=:tenant
                """, params("name", body.displayName(), "language", body.preferredLanguage(),
                "user", actor.userId(), "tenant", actor.tenantId()));
        store.update("""
                INSERT INTO citizen_profiles(user_id,tenant_id,date_of_birth,gender,occupation,state_code,district,
                                             pin_code,address_line,accessibility_needs,profile_data)
                VALUES (:user,:tenant,:dob,:gender,:occupation,:state,:district,:pin,:address,:accessibility,CAST(:data AS jsonb))
                ON CONFLICT(user_id) DO UPDATE SET date_of_birth=excluded.date_of_birth,gender=excluded.gender,
                    occupation=excluded.occupation,state_code=excluded.state_code,district=excluded.district,
                    pin_code=excluded.pin_code,address_line=excluded.address_line,
                    accessibility_needs=excluded.accessibility_needs,profile_data=excluded.profile_data,updated_at=now()
                """, params("user", actor.userId(), "tenant", actor.tenantId(), "dob", body.dateOfBirth(),
                "gender", body.gender(), "occupation", body.occupation(), "state", body.stateCode(),
                "district", body.district(), "pin", body.pinCode(), "address", body.addressLine(),
                "accessibility", body.accessibilityNeeds(), "data", store.json(body.additionalData())));
        store.audit(actor, "PROFILE_UPDATED", "citizen_profile", actor.userId(), Map.of());
        return profile(authentication);
    }

    @PostMapping("/consents")
    @ResponseStatus(HttpStatus.CREATED)
    void consent(@Valid @RequestBody ConsentRequest body, Authentication authentication) {
        var actor = CurrentActor.from(authentication);
        store.update("""
                INSERT INTO user_consents(user_id,tenant_id,consent,version,granted,withdrawn_at)
                VALUES (:user,:tenant,CAST(:consent AS consent_type),:version,:granted,
                        CASE WHEN :granted THEN NULL ELSE now() END)
                """, params("user", actor.userId(), "tenant", actor.tenantId(), "consent", body.type(),
                "version", body.version(), "granted", body.granted()));
        store.audit(actor, "CONSENT_RECORDED", "user", actor.userId(), Map.of("type", body.type(), "granted", body.granted()));
    }

    @GetMapping("/consents")
    List<Map<String, Object>> consents(Authentication authentication) {
        var actor = CurrentActor.from(authentication);
        return store.list("""
                SELECT DISTINCT ON (consent) consent::text,version,granted,recorded_at,withdrawn_at
                  FROM user_consents WHERE user_id=:user AND tenant_id=:tenant
                 ORDER BY consent,recorded_at DESC
                """, Map.of("user", actor.userId(), "tenant", actor.tenantId()));
    }

    @PostMapping("/erasure-requests")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Map<String, Object> requestErasure(@Valid @RequestBody ErasureRequest body, Authentication authentication) {
        var actor = CurrentActor.from(authentication);
        if (store.one("""
                SELECT id FROM data_erasure_requests WHERE user_id=:user
                 AND status IN ('REQUESTED','IDENTITY_CHECK','PROCESSING')
                """, Map.of("user", actor.userId())).isPresent()) {
            throw ApiException.conflict("An erasure request is already in progress");
        }
        UUID id = UUID.randomUUID();
        store.update("""
                INSERT INTO data_erasure_requests(id,user_id,tenant_id,reason) VALUES (:id,:user,:tenant,:reason)
                """, params("id", id, "user", actor.userId(), "tenant", actor.tenantId(), "reason", body.reason()));
        store.audit(actor, "ERASURE_REQUESTED", "data_erasure_request", id, Map.of());
        return Map.of("id", id, "status", "REQUESTED");
    }

    @GetMapping("/erasure-requests")
    List<Map<String, Object>> erasureRequests(Authentication authentication) {
        var actor = CurrentActor.from(authentication);
        return store.list("""
                SELECT id,status::text,reason,requested_at,due_at,completed_at,rejection_reason,updated_at
                  FROM data_erasure_requests WHERE user_id=:user AND tenant_id=:tenant
                 ORDER BY requested_at DESC
                """, Map.of("user", actor.userId(), "tenant", actor.tenantId()));
    }

    record ProfileRequest(@NotBlank @Size(max=160) String displayName,
                          @NotBlank @Pattern(regexp="[a-z]{2}(-[A-Z]{2})?") String preferredLanguage,
                          LocalDate dateOfBirth, @Size(max=40) String gender, @Size(max=120) String occupation,
                          @Pattern(regexp="[A-Z]{2}") String stateCode, @Size(max=120) String district,
                          @Pattern(regexp="[0-9]{6}") String pinCode, @Size(max=2000) String addressLine,
                          @Size(max=1000) String accessibilityNeeds, Map<String,Object> additionalData) {}
    record ConsentRequest(@NotBlank @Pattern(regexp="TERMS|PRIVACY|AI_PROCESSING|MARKETING|SENSITIVE_DATA") String type,
                          @NotBlank @Size(max=40) String version, boolean granted) {}
    record ErasureRequest(@NotBlank @Size(max=1000) String reason) {}
}

@RestController
@RequestMapping("/api/v1/conversations")
@Tag(name = "AI legal conversations")
class ConversationController {
    private final PlatformStore store;
    private final AiLegalClient ai;
    ConversationController(PlatformStore store, AiLegalClient ai) { this.store = store; this.ai = ai; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@Valid @RequestBody NewConversation body, Authentication authentication) {
        var actor = CurrentActor.from(authentication);
        UUID id = UUID.randomUUID();
        store.update("""
                INSERT INTO conversations(id,tenant_id,owner_user_id,title,legal_domain,locale,sensitivity)
                VALUES (:id,:tenant,:user,:title,:domain,:locale,:sensitivity)
                """, params("id", id, "tenant", actor.tenantId(), "user", actor.userId(), "title", body.title(),
                "domain", body.legalDomain(), "locale", body.locale(),
                "sensitivity", body.sensitivity() == null ? "NORMAL" : body.sensitivity()));
        store.update("INSERT INTO conversation_participants(conversation_id,user_id) VALUES (:id,:user)",
                Map.of("id", id, "user", actor.userId()));
        store.audit(actor, "CONVERSATION_CREATED", "conversation", id, Map.of());
        return Map.of("id", id, "status", "ACTIVE");
    }

    @GetMapping
    List<Map<String, Object>> list(Authentication authentication) {
        var a = CurrentActor.from(authentication);
        return store.list("""
                SELECT id,title,legal_domain,locale,status::text,sensitivity,created_at,updated_at
                  FROM conversations WHERE tenant_id=:tenant AND owner_user_id=:user AND deleted_at IS NULL
                 ORDER BY updated_at DESC LIMIT 100
                """, Map.of("tenant", a.tenantId(), "user", a.userId()));
    }

    @GetMapping("/{id}")
    Map<String, Object> get(@PathVariable UUID id, Authentication authentication) {
        var a = CurrentActor.from(authentication);
        var conversation = store.required("Conversation", """
                SELECT id,title,legal_domain,locale,status::text,sensitivity,created_at,updated_at
                  FROM conversations WHERE id=:id AND tenant_id=:tenant AND owner_user_id=:user AND deleted_at IS NULL
                """, Map.of("id", id, "tenant", a.tenantId(), "user", a.userId()));
        conversation.put("messages", store.list("""
                SELECT id,role::text,content,sequence_no,metadata,created_at FROM messages
                 WHERE conversation_id=:id AND tenant_id=:tenant AND deleted_at IS NULL ORDER BY sequence_no
                """, Map.of("id", id, "tenant", a.tenantId())));
        return conversation;
    }

    @PostMapping("/{id}/messages")
    @Operation(summary = "Save a citizen message and request a grounded Indian-law answer")
    Map<String, Object> message(@PathVariable UUID id, @Valid @RequestBody NewMessage body,
                                Authentication authentication) {
        var a = CurrentActor.from(authentication);
        boolean aiConsent = store.one("""
                SELECT granted FROM user_consents
                 WHERE user_id=:user AND tenant_id=:tenant AND consent='AI_PROCESSING'
                 ORDER BY recorded_at DESC LIMIT 1
                """, Map.of("user", a.userId(), "tenant", a.tenantId()))
                .map(row -> Boolean.TRUE.equals(row.get("granted"))).orElse(false);
        if (!aiConsent) {
            throw ApiException.forbidden("AI processing consent must be granted before sending a message");
        }
        var conversation = store.required("Conversation", """
                UPDATE conversations
                   SET next_message_sequence=next_message_sequence+2,updated_at=now()
                 WHERE id=:id AND tenant_id=:tenant AND owner_user_id=:user AND status='ACTIVE'
                 RETURNING id,legal_domain,locale,next_message_sequence-2 AS sequence
                """, Map.of("id", id, "tenant", a.tenantId(), "user", a.userId()));
        long sequence = ((Number) conversation.get("sequence")).longValue();
        var location = store.one("""
                SELECT state_code,district FROM citizen_profiles
                 WHERE user_id=:user AND tenant_id=:tenant
                """, Map.of("user", a.userId(), "tenant", a.tenantId())).orElse(Map.of());
        var history = store.list("""
                SELECT lower(role::text) AS role,content FROM (
                    SELECT role,content,sequence_no FROM messages
                     WHERE conversation_id=:id AND tenant_id=:tenant AND deleted_at IS NULL
                     ORDER BY sequence_no DESC LIMIT 12
                ) recent ORDER BY sequence_no
                """, Map.of("id", id, "tenant", a.tenantId()));
        UUID userMessage = UUID.randomUUID();
        store.update("""
                INSERT INTO messages(id,conversation_id,tenant_id,author_user_id,role,content,sequence_no)
                VALUES (:mid,:conversation,:tenant,:user,'USER',:content,:sequence)
                """, Map.of("mid", userMessage, "conversation", id, "tenant", a.tenantId(), "user", a.userId(),
                "content", body.content(), "sequence", sequence));
        long started = System.nanoTime();
        var answer = ai.answer(new AiLegalClient.AiQuestion(body.content(),
                (String) conversation.get("locale"), id.toString(), a.userId().toString(),
                (String) location.get("state_code"), (String) location.get("district"), history));
        UUID assistantMessage = UUID.randomUUID();
        store.update("""
                INSERT INTO messages(id,conversation_id,tenant_id,role,content,sequence_no,metadata)
                VALUES (:mid,:conversation,:tenant,'ASSISTANT',:content,:sequence,
                        CAST(:metadata AS jsonb))
                """, Map.of("mid", assistantMessage, "conversation", id, "tenant", a.tenantId(),
                "content", answer.text(), "sequence", sequence + 1,
                "metadata", store.json(params("grounded", answer.grounded(), "fallback", answer.fallback(),
                        "confidence", answer.confidence(), "escalation", answer.escalation(),
                        "disclaimer", answer.disclaimer()))));
        UUID run = UUID.randomUUID();
        store.update("""
                INSERT INTO ai_runs(id,conversation_id,request_message_id,response_message_id,tenant_id,provider,model,
                                    status,latency_ms,grounded,completed_at)
                VALUES (:id,:conversation,:request,:response,:tenant,:provider,:model,
                        CAST(:status AS ai_run_status),:latency,:grounded,now())
                """, Map.of("id", run, "conversation", id, "request", userMessage, "response", assistantMessage,
                "tenant", a.tenantId(), "provider", answer.provider(), "model", answer.model(),
                "status", answer.fallback() ? "FALLBACK" : "SUCCEEDED",
                "latency", (int) ((System.nanoTime() - started) / 1_000_000), "grounded", answer.grounded()));
        for (int i = 0; i < answer.citations().size(); i++) {
            var c = answer.citations().get(i);
            store.update("""
                    INSERT INTO legal_citations(ai_run_id,external_source_id,source_title,source_uri,authority,
                                                provision,jurisdiction,source_version,last_reviewed_at,
                                                excerpt,retrieval_score,ordinal)
                    VALUES (:run,:sourceId,:title,:url,:authority,:provision,:jurisdiction,:version,
                            CAST(:reviewed AS timestamptz),:excerpt,:score,:ordinal)
                    """, params("run", run, "sourceId", c.sourceId(), "title", c.title(), "url", c.url(),
                    "authority", c.authority(), "provision", c.provision(), "jurisdiction", c.jurisdiction(),
                    "version", c.version(), "reviewed", c.lastReviewedAt(), "excerpt", c.excerpt(),
                    "score", c.retrievalScore(), "ordinal", i + 1));
        }
        store.update("UPDATE conversations SET updated_at=now() WHERE id=:id", Map.of("id", id));
        store.audit(a, "AI_ANSWER_CREATED", "conversation", id, Map.of("aiRunId", run, "fallback", answer.fallback()));
        return params("userMessageId", userMessage, "assistantMessageId", assistantMessage, "aiRunId", run,
                "answer", answer.text(), "citations", answer.citations(), "grounded", answer.grounded(),
                "fallback", answer.fallback(), "confidence", answer.confidence(),
                "escalation", answer.escalation(), "disclaimer", answer.disclaimer());
    }

    @PostMapping("/{id}/feedback")
    @Transactional
    Map<String, Object> feedback(@PathVariable UUID id, @Valid @RequestBody Feedback body,
                                 Authentication authentication) {
        var a = CurrentActor.from(authentication);
        store.requireOwned(PlatformStore.Resource.CONVERSATION, id, a);
        UUID feedbackId = UUID.randomUUID();
        int changed = store.update("""
                INSERT INTO ai_feedback(id,ai_run_id,response_message_id,tenant_id,user_id,vote,
                                        reason_code,comment)
                SELECT :id,r.id,r.response_message_id,r.tenant_id,:user,
                       CASE WHEN :vote='UP' THEN 1 ELSE -1 END,:reason,:comment
                  FROM ai_runs r
                 WHERE r.id=:run AND r.conversation_id=:conversation AND r.tenant_id=:tenant
                ON CONFLICT(ai_run_id,user_id) DO UPDATE SET vote=excluded.vote,
                    reason_code=excluded.reason_code,comment=excluded.comment,updated_at=now()
                """, params("id", feedbackId, "user", a.userId(), "vote", body.vote(),
                "reason", body.reasonCode(), "comment", body.comment(), "run", body.aiRunId(),
                "conversation", id, "tenant", a.tenantId()));
        if (changed == 0) throw ApiException.notFound("AI response");
        store.audit(a, "AI_FEEDBACK_RECORDED", "ai_run", body.aiRunId(), Map.of("vote", body.vote()));
        return Map.of("aiRunId", body.aiRunId(), "vote", body.vote());
    }

    record NewConversation(@NotBlank @Size(max=240) String title, @Size(max=100) String legalDomain,
                           @NotBlank @Pattern(regexp="[a-z]{2}(-[A-Z]{2})?") String locale,
                           @Pattern(regexp="NORMAL|SENSITIVE|HIGHLY_SENSITIVE") String sensitivity) {}
    record NewMessage(@NotBlank @Size(max=20000) String content) {}
    record Feedback(@NotNull UUID aiRunId, @NotBlank @Pattern(regexp="UP|DOWN") String vote,
                    @Pattern(regexp="HELPFUL|ACCURATE|UNCLEAR|INCORRECT|OUTDATED|MISSING_CITATION|UNSAFE|OTHER")
                    String reasonCode, @Size(max=2000) String comment) {}
}
