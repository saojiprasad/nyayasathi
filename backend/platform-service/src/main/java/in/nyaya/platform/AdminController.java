package in.nyaya.platform;

import in.nyaya.common.api.ApiException;
import in.nyaya.common.security.CurrentActor;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static in.nyaya.platform.ApiSupport.params;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('ADMIN','MODERATOR','CONTENT_EDITOR')")
@Tag(name = "Administration")
@Validated
class AdminController {
    private final PlatformStore store;
    AdminController(PlatformStore store) { this.store = store; }

    @GetMapping("/moderation/reports")
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    List<Map<String, Object>> reports(
            @RequestParam(defaultValue="OPEN") @Pattern(regexp="OPEN|REVIEWING|ACTIONED|DISMISSED") String status) {
        return store.list("""
                SELECT id,tenant_id,reporter_user_id,subject_type,subject_id,reason,details,status::text,
                       assigned_to,resolution,created_at,updated_at
                  FROM moderation_reports WHERE status=CAST(:status AS moderation_status)
                 ORDER BY created_at LIMIT 200
                """, Map.of("status", status));
    }

    @PatchMapping("/moderation/reports/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    Map<String, Object> moderate(@PathVariable UUID id, @Valid @RequestBody Moderate body,
                                 Authentication authentication) {
        var a = CurrentActor.from(authentication);
        store.update("""
                UPDATE moderation_reports SET status=CAST(:status AS moderation_status),
                       resolution=:resolution,assigned_to=:actor,updated_at=now() WHERE id=:id
                """, params("status", body.status(), "resolution", body.resolution(), "actor", a.userId(), "id", id));
        store.audit(a, "MODERATION_REPORT_UPDATED", "moderation_report", id, Map.of("status", body.status()));
        return Map.of("id", id, "status", body.status());
    }

    @PostMapping("/knowledge/sources")
    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_EDITOR')")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> knowledge(@Valid @RequestBody KnowledgeSource body, Authentication authentication) {
        var a = CurrentActor.from(authentication);
        UUID id = UUID.randomUUID();
        store.update("""
                INSERT INTO knowledge_sources(id,title,source_uri,publisher,jurisdiction,legal_domain,status,
                                              version_label,effective_from,effective_to,last_reviewed_at,
                                              supersedes_source_id,metadata,created_by)
                VALUES (:id,:title,:uri,:publisher,:jurisdiction,:domain,'DRAFT',:version,:from,:to,
                        :reviewed,:supersedes,CAST(:metadata AS jsonb),:user)
                """, params("id", id, "title", body.title(), "uri", body.sourceUri(), "publisher", body.publisher(),
                "jurisdiction", body.jurisdiction(), "domain", body.legalDomain(), "from", body.effectiveFrom(),
                "to", body.effectiveTo(), "version", body.versionLabel(), "reviewed", body.lastReviewedAt(),
                "supersedes", body.supersedesSourceId(), "metadata", store.json(body.metadata()), "user", a.userId()));
        store.audit(a, "KNOWLEDGE_SOURCE_CREATED", "knowledge_source", id, Map.of());
        return Map.of("id", id, "status", "DRAFT");
    }

    @PostMapping("/knowledge/sources/{id}/chunks")
    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_EDITOR')")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Map<String, Object> knowledgeChunk(@PathVariable UUID id, @Valid @RequestBody KnowledgeChunk body,
                                       Authentication authentication) {
        var a = CurrentActor.from(authentication);
        var source = store.required("Knowledge source",
                "SELECT id,status::text FROM knowledge_sources WHERE id=:id", Map.of("id", id));
        if ("ARCHIVED".equals(source.get("status"))) {
            throw ApiException.conflict("Archived sources cannot be edited; create a superseding source");
        }
        store.update("""
                INSERT INTO knowledge_chunks(id,source_id,ordinal,provision,content,token_count,
                                             embedding_model,metadata)
                VALUES (:chunk,:source,:ordinal,:provision,:content,:tokens,:model,CAST(:metadata AS jsonb))
                ON CONFLICT(source_id,ordinal) DO UPDATE SET provision=excluded.provision,
                    content=excluded.content,token_count=excluded.token_count,
                    embedding_model=excluded.embedding_model,metadata=excluded.metadata
                """, params("chunk", UUID.randomUUID(), "source", id, "ordinal", body.ordinal(),
                "provision", body.provision(), "content", body.content(), "tokens", body.tokenCount(),
                "model", body.embeddingModel(), "metadata", store.json(body.metadata())));
        store.update("""
                UPDATE knowledge_sources SET status='PROCESSING',approved_by=NULL,last_reviewed_at=NULL,
                       content_hash=NULL,updated_at=now() WHERE id=:id
                """, Map.of("id", id));
        var chunk = store.required("Knowledge chunk", """
                SELECT id,source_id,ordinal,provision,token_count,embedding_model,created_at
                  FROM knowledge_chunks WHERE source_id=:source AND ordinal=:ordinal
                """, Map.of("source", id, "ordinal", body.ordinal()));
        store.audit(a, "KNOWLEDGE_CHUNK_UPSERTED", "knowledge_source", id, Map.of("ordinal", body.ordinal()));
        return chunk;
    }

    @PatchMapping("/knowledge/sources/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    Map<String, Object> knowledgeStatus(@PathVariable UUID id, @Valid @RequestBody KnowledgeStatus body,
                                        Authentication authentication) {
        var a = CurrentActor.from(authentication);
        int changed = store.update("""
                UPDATE knowledge_sources SET status=CAST(:status AS knowledge_status),
                       approved_by=CASE WHEN :status='ACTIVE' THEN :actor ELSE approved_by END,updated_at=now()
                       ,last_reviewed_at=CASE WHEN :status='ACTIVE' THEN now() ELSE last_reviewed_at END
                       ,retired_at=CASE WHEN :status='ARCHIVED' THEN now()
                                        WHEN :status='ACTIVE' THEN NULL ELSE retired_at END
                       ,content_hash=CASE WHEN :status='ACTIVE' THEN (
                           SELECT encode(digest(string_agg(
                               c.ordinal::text||':'||coalesce(c.provision,'')||':'||c.content,
                               E'\n' ORDER BY c.ordinal
                           ),'sha256'),'hex')
                           FROM knowledge_chunks c WHERE c.source_id=knowledge_sources.id
                         ) ELSE content_hash END
                 WHERE id=:id AND (:status<>'ACTIVE' OR EXISTS (
                       SELECT 1 FROM knowledge_chunks c WHERE c.source_id=knowledge_sources.id
                 ))
                """, Map.of("status", body.status(), "actor", a.userId(), "id", id));
        if (changed == 0) {
            throw ApiException.conflict("Source must exist and contain at least one chunk before activation");
        }
        var result = store.required("Knowledge source", """
                SELECT id,status::text,content_hash,last_reviewed_at,approved_by
                  FROM knowledge_sources WHERE id=:id
                """, Map.of("id", id));
        store.audit(a, "KNOWLEDGE_STATUS_UPDATED", "knowledge_source", id,
                params("status", body.status(), "contentHash", result.get("content_hash")));
        return result;
    }

    @PatchMapping("/lawyers/{id}/verification")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    Map<String, Object> verifyLawyer(@PathVariable UUID id, @Valid @RequestBody LawyerDecision body,
                                     Authentication authentication) {
        var a = CurrentActor.from(authentication);
        int updatedProfile = store.update("""
                UPDATE lawyer_profiles SET verification_status=CAST(:status AS verification_status),
                       verified_at=CASE WHEN :status='VERIFIED' THEN now() ELSE NULL END,
                       verified_by=:reviewer,accepting_clients=CASE WHEN :status='VERIFIED' THEN true ELSE false END,
                       updated_at=now() WHERE user_id=:id
                """, Map.of("status", body.status(), "reviewer", a.userId(), "id", id));
        if (updatedProfile == 0) throw ApiException.notFound("Lawyer application");
        store.update("""
                UPDATE lawyer_verification_documents SET status=CAST(:status AS verification_status),
                       reviewer_notes=:notes,reviewed_by=:reviewer,reviewed_at=now() WHERE lawyer_user_id=:id
                """, params("status", body.status(), "notes", body.notes(), "reviewer", a.userId(), "id", id));
        if ("VERIFIED".equals(body.status())) {
            store.update("INSERT INTO user_roles(user_id,role) VALUES (:id,'LAWYER') ON CONFLICT DO NOTHING",
                    Map.of("id", id));
        } else {
            store.update("DELETE FROM user_roles WHERE user_id=:id AND role='LAWYER'", Map.of("id", id));
            store.update("""
                    UPDATE refresh_sessions SET revoked_at=COALESCE(revoked_at,now())
                     WHERE user_id=:id AND revoked_at IS NULL
                    """, Map.of("id", id));
        }
        store.audit(a, "LAWYER_VERIFICATION_DECIDED", "lawyer_profile", id, Map.of("status", body.status()));
        return Map.of("id", id, "status", body.status());
    }

    @GetMapping("/audit")
    @PreAuthorize("hasRole('ADMIN')")
    List<Map<String, Object>> audit(@RequestParam(required=false) UUID tenantId,
                                    @RequestParam(defaultValue="100") @Min(1) @Max(500) int limit) {
        int safeLimit = limit;
        return store.list("""
                SELECT id,occurred_at,tenant_id,actor_user_id,action,entity_type,entity_id,trace_id,outcome,details
                  FROM audit_events WHERE (CAST(:tenant AS uuid) IS NULL OR tenant_id=CAST(:tenant AS uuid))
                 ORDER BY occurred_at DESC LIMIT :limit
                """, params("tenant", tenantId, "limit", safeLimit));
    }

    @GetMapping("/privacy/erasure-requests")
    @PreAuthorize("hasRole('ADMIN')")
    List<Map<String, Object>> erasureRequests() {
        return store.list("""
                SELECT id,user_id,tenant_id,status::text,reason,requested_at,due_at,completed_at,rejection_reason
                  FROM data_erasure_requests WHERE status NOT IN ('COMPLETED','CANCELLED')
                 ORDER BY due_at
                """, Map.of());
    }

    @PatchMapping("/privacy/erasure-requests/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    Map<String, Object> updateErasure(@PathVariable UUID id, @Valid @RequestBody ErasureDecision body,
                                      Authentication authentication) {
        var a = CurrentActor.from(authentication);
        store.update("""
                UPDATE data_erasure_requests
                   SET status=CAST(:status AS erasure_status),rejection_reason=:reason,
                       completed_at=CASE WHEN :status='COMPLETED' THEN now() ELSE completed_at END,
                       updated_at=now()
                 WHERE id=:id
                """, params("status", body.status(), "reason", body.rejectionReason(), "id", id));
        store.audit(a, "ERASURE_STATUS_UPDATED", "data_erasure_request", id, Map.of("status", body.status()));
        return Map.of("id", id, "status", body.status());
    }

    record Moderate(@NotBlank @Pattern(regexp="OPEN|REVIEWING|ACTIONED|DISMISSED") String status,
                    @Size(max=5000) String resolution) {}
    record KnowledgeSource(@NotBlank @Size(max=300) String title,
                           @NotBlank @Size(max=2000) String sourceUri,
                           @NotBlank @Size(max=240) String publisher,
                           @NotBlank @Size(max=80) String jurisdiction,
                           @Size(max=100) String legalDomain,
                           @NotBlank @Size(max=120) String versionLabel,
                           LocalDate effectiveFrom, LocalDate effectiveTo,
                           java.time.Instant lastReviewedAt, UUID supersedesSourceId,
                           Map<String,Object> metadata) {
        @AssertTrue(message="sourceUri must be an absolute HTTPS URL")
        boolean hasSecureSourceUri() {
            try {
                if (sourceUri == null) return false;
                var uri = java.net.URI.create(sourceUri);
                return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
            } catch (RuntimeException ex) {
                return false;
            }
        }
    }
    record KnowledgeStatus(@NotBlank @Pattern(regexp="DRAFT|PROCESSING|ACTIVE|FAILED|ARCHIVED") String status) {}
    record KnowledgeChunk(@Min(0) int ordinal, @Size(max=300) String provision,
                          @NotBlank @Size(max=200000) String content, @Min(0) Integer tokenCount,
                          @Size(max=120) String embeddingModel, Map<String,Object> metadata) {}
    record LawyerDecision(@NotBlank @Pattern(regexp="VERIFIED|REJECTED|SUSPENDED") String status,
                          @Size(max=5000) String notes) {}
    record ErasureDecision(
            @NotBlank @Pattern(regexp="IDENTITY_CHECK|PROCESSING|COMPLETED|REJECTED|CANCELLED") String status,
            @Size(max=5000) String rejectionReason) {}
}
