package in.nyaya.platform;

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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static in.nyaya.platform.ApiSupport.params;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Legal documents")
class LegalDocumentController {
    private final PlatformStore store;
    LegalDocumentController(PlatformStore store) { this.store = store; }

    @GetMapping("/templates")
    List<Map<String, Object>> templates() {
        return store.list("""
                SELECT id,template_key,name,legal_domain,locale,jurisdiction,description,schema_json,version
                  FROM legal_templates WHERE active ORDER BY legal_domain,name
                """, Map.of());
    }

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Map<String, Object> create(@Valid @RequestBody NewDocument body, Authentication authentication) {
        var a = CurrentActor.from(authentication);
        UUID document = UUID.randomUUID();
        UUID version = UUID.randomUUID();
        store.update("""
                INSERT INTO legal_documents(id,tenant_id,owner_user_id,template_id,title,jurisdiction)
                VALUES (:id,:tenant,:user,:template,:title,:jurisdiction)
                """, params("id", document, "tenant", a.tenantId(), "user", a.userId(),
                "template", body.templateId(), "title", body.title(), "jurisdiction", body.jurisdiction()));
        store.update("""
                INSERT INTO document_versions(id,document_id,version,content,form_data,change_note,created_by)
                VALUES (:id,:document,1,:content,CAST(:data AS jsonb),'Initial version',:user)
                """, Map.of("id", version, "document", document, "content", body.content(),
                "data", store.json(body.formData()), "user", a.userId()));
        store.audit(a, "DOCUMENT_CREATED", "legal_document", document, Map.of());
        return Map.of("id", document, "currentVersion", 1, "status", "DRAFT");
    }

    @GetMapping("/documents/{id}")
    Map<String, Object> document(@PathVariable UUID id, Authentication authentication) {
        var a = CurrentActor.from(authentication);
        var document = store.required("Document", """
                SELECT id,template_id,title,status::text,jurisdiction,current_version,created_at,updated_at
                  FROM legal_documents WHERE id=:id AND tenant_id=:tenant AND owner_user_id=:user AND deleted_at IS NULL
                """, Map.of("id", id, "tenant", a.tenantId(), "user", a.userId()));
        document.put("versions", store.list("""
                SELECT id,version,content,form_data,change_note,checksum_sha256,created_at
                  FROM document_versions WHERE document_id=:id ORDER BY version DESC
                """, Map.of("id", id)));
        return document;
    }

    @PostMapping("/documents/{id}/versions")
    @Transactional
    Map<String, Object> version(@PathVariable UUID id, @Valid @RequestBody NewVersion body,
                                Authentication authentication) {
        var a = CurrentActor.from(authentication);
        var document = store.required("Document", """
                SELECT current_version FROM legal_documents
                 WHERE id=:id AND tenant_id=:tenant AND owner_user_id=:user AND deleted_at IS NULL FOR UPDATE
                """, Map.of("id", id, "tenant", a.tenantId(), "user", a.userId()));
        int next = ((Number) document.get("current_version")).intValue() + 1;
        UUID version = UUID.randomUUID();
        store.update("""
                INSERT INTO document_versions(id,document_id,version,content,form_data,change_note,created_by)
                VALUES (:vid,:document,:version,:content,CAST(:data AS jsonb),:note,:user)
                """, params("vid", version, "document", id, "version", next, "content", body.content(),
                "data", store.json(body.formData()), "note", body.changeNote(), "user", a.userId()));
        store.update("UPDATE legal_documents SET current_version=:version,updated_at=now() WHERE id=:id",
                Map.of("version", next, "id", id));
        store.audit(a, "DOCUMENT_VERSION_CREATED", "legal_document", id, Map.of("version", next));
        return Map.of("id", version, "version", next);
    }

    record NewDocument(UUID templateId, @NotBlank @Size(max=300) String title,
                       @NotBlank @Size(max=20) String jurisdiction,
                       @NotBlank @Size(max=1000000) String content, Map<String,Object> formData) {}
    record NewVersion(@NotBlank @Size(max=1000000) String content, Map<String,Object> formData,
                      @Size(max=500) String changeNote) {}
}

@RestController
@RequestMapping("/api/v1/cases")
@Tag(name = "Case tracking")
class CaseController {
    private final PlatformStore store;
    CaseController(PlatformStore store) { this.store = store; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@Valid @RequestBody NewCase body, Authentication authentication) {
        var a = CurrentActor.from(authentication);
        UUID id = UUID.randomUUID();
        store.update("""
                INSERT INTO case_records(id,tenant_id,owner_user_id,cnr_number,case_number,case_type,court_name,
                                         state_code,district,filing_date,status,source)
                VALUES (:id,:tenant,:user,:cnr,:number,:type,:court,:state,:district,:filingDate,
                        CAST(:status AS case_status),'MANUAL')
                """, params("id", id, "tenant", a.tenantId(), "user", a.userId(), "cnr", body.cnrNumber(),
                "number", body.caseNumber(), "type", body.caseType(), "court", body.courtName(),
                "state", body.stateCode(), "district", body.district(), "filingDate", body.filingDate(),
                "status", body.status() == null ? "DRAFT" : body.status()));
        store.audit(a, "CASE_CREATED", "case_record", id, Map.of("source", "MANUAL"));
        return Map.of("id", id, "status", body.status() == null ? "DRAFT" : body.status());
    }

    @GetMapping
    List<Map<String, Object>> list(Authentication authentication) {
        var a = CurrentActor.from(authentication);
        return store.list("""
                SELECT id,cnr_number,case_number,case_type,court_name,state_code,district,status::text,
                       next_hearing_at,source::text,last_synced_at,sync_error,updated_at
                  FROM case_records WHERE tenant_id=:tenant AND owner_user_id=:user AND deleted_at IS NULL
                 ORDER BY updated_at DESC LIMIT 200
                """, Map.of("tenant", a.tenantId(), "user", a.userId()));
    }

    @GetMapping("/{id}")
    Map<String, Object> get(@PathVariable UUID id, Authentication authentication) {
        var a = CurrentActor.from(authentication);
        var result = store.required("Case", """
                SELECT id,cnr_number,case_number,case_type,court_name,court_complex,state_code,district,
                       filing_date,registration_date,status::text,next_hearing_at,source::text,last_synced_at,sync_error
                  FROM case_records WHERE id=:id AND tenant_id=:tenant AND owner_user_id=:user AND deleted_at IS NULL
                """, Map.of("id", id, "tenant", a.tenantId(), "user", a.userId()));
        result.put("events", store.list("""
                SELECT id,event_type,event_at,title,description,court_room,judge_name,source::text,created_at
                  FROM case_events WHERE case_id=:id AND tenant_id=:tenant ORDER BY event_at DESC
                """, Map.of("id", id, "tenant", a.tenantId())));
        return result;
    }

    @PostMapping("/{id}/hearings")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Map<String, Object> hearing(@PathVariable UUID id, @Valid @RequestBody Hearing body,
                                Authentication authentication) {
        var a = CurrentActor.from(authentication);
        store.requireOwned(PlatformStore.Resource.CASE, id, a);
        UUID event = UUID.randomUUID();
        store.update("""
                INSERT INTO case_events(id,case_id,tenant_id,event_type,event_at,title,description,court_room,
                                        judge_name,source,created_by)
                VALUES (:event,:case,:tenant,'HEARING',:at,:title,:description,:room,:judge,'MANUAL',:user)
                """, params("event", event, "case", id, "tenant", a.tenantId(), "at", body.at(),
                "title", body.title(), "description", body.description(), "room", body.courtRoom(),
                "judge", body.judgeName(), "user", a.userId()));
        store.update("""
                UPDATE case_records SET next_hearing_at=:at,updated_at=now()
                 WHERE id=:id AND (next_hearing_at IS NULL OR :at >= now())
                """, Map.of("at", body.at(), "id", id));
        store.audit(a, "CASE_HEARING_ADDED", "case_record", id, Map.of("eventId", event));
        return Map.of("id", event);
    }

    @PostMapping("/{id}/manual-updates")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    @Operation(summary = "Record a citizen-supplied fallback when court integration is unavailable")
    Map<String, Object> manual(@PathVariable UUID id, @Valid @RequestBody ManualUpdate body,
                               Authentication authentication) {
        var a = CurrentActor.from(authentication);
        store.requireOwned(PlatformStore.Resource.CASE, id, a);
        UUID update = UUID.randomUUID();
        store.update("""
                INSERT INTO manual_case_updates(id,case_id,tenant_id,submitted_by,field_changes,reason)
                VALUES (:id,:case,:tenant,:user,CAST(:changes AS jsonb),:reason)
                """, Map.of("id", update, "case", id, "tenant", a.tenantId(), "user", a.userId(),
                "changes", store.json(body.fieldChanges()), "reason", body.reason()));
        store.update("UPDATE case_records SET source='MANUAL',sync_error=NULL,updated_at=now() WHERE id=:id",
                Map.of("id", id));
        store.audit(a, "CASE_MANUAL_FALLBACK", "case_record", id, Map.of("updateId", update));
        return Map.of("id", update, "source", "MANUAL", "reviewRequired", true);
    }

    record NewCase(@Pattern(regexp="[A-Z0-9]{16}") String cnrNumber, @Size(max=100) String caseNumber,
                   @Size(max=100) String caseType, @NotBlank @Size(max=240) String courtName,
                   @Pattern(regexp="[A-Z]{2}") String stateCode, @Size(max=120) String district,
                   LocalDate filingDate, @Pattern(regexp="DRAFT|ACTIVE|STAYED|DISPOSED|CLOSED|UNKNOWN") String status) {}
    record Hearing(@NotNull Instant at, @NotBlank @Size(max=300) String title, @Size(max=5000) String description,
                   @Size(max=80) String courtRoom, @Size(max=240) String judgeName) {}
    record ManualUpdate(@NotNull Map<String,Object> fieldChanges, @NotBlank @Size(max=500) String reason) {}
}
