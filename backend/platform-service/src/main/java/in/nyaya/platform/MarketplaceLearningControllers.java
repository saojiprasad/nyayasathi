package in.nyaya.platform;

import in.nyaya.common.api.ApiException;
import in.nyaya.common.security.CurrentActor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static in.nyaya.platform.ApiSupport.params;

@RestController
@RequestMapping("/api/v1/lawyers")
@Tag(name = "Lawyer directory")
@Validated
class LawyerController {
    private final PlatformStore store;
    LawyerController(PlatformStore store) { this.store = store; }

    @GetMapping
    @Operation(summary = "Search verified, accepting Indian advocates")
    List<Map<String, Object>> search(@RequestParam(required = false) @Size(max=100) String specialization,
                                     @RequestParam(required = false) @DecimalMin("0.0") BigDecimal maxFee) {
        return store.list("""
                SELECT lp.user_id,u.display_name,lp.headline,lp.biography,lp.years_experience,
                       lp.consultation_fee,lp.currency,lp.languages,lp.jurisdictions,
                       COALESCE(avg(r.rating),0)::numeric(3,2) average_rating,count(r.id) review_count
                  FROM lawyer_profiles lp JOIN users u ON u.id=lp.user_id
                  LEFT JOIN reviews r ON r.lawyer_user_id=lp.user_id AND r.visible
                 WHERE lp.verification_status='VERIFIED' AND lp.accepting_clients
                   AND (CAST(:specialization AS text) IS NULL OR EXISTS (
                       SELECT 1 FROM lawyer_specializations s
                        WHERE s.lawyer_user_id=lp.user_id AND lower(s.specialization)=lower(CAST(:specialization AS text))))
                   AND (CAST(:maxFee AS numeric) IS NULL OR lp.consultation_fee <= CAST(:maxFee AS numeric))
                 GROUP BY lp.user_id,u.display_name
                 ORDER BY average_rating DESC,review_count DESC LIMIT 100
                """, params("specialization", specialization, "maxFee", maxFee));
    }

    @GetMapping("/{id}")
    Map<String, Object> get(@PathVariable UUID id) {
        var result = store.required("Lawyer", """
                SELECT lp.user_id,u.display_name,lp.headline,lp.biography,lp.years_experience,
                       lp.consultation_fee,lp.currency,lp.languages,lp.jurisdictions,lp.office_address
                  FROM lawyer_profiles lp JOIN users u ON u.id=lp.user_id
                 WHERE lp.user_id=:id AND lp.verification_status='VERIFIED'
                """, Map.of("id", id));
        result.put("specializations", store.list(
                "SELECT specialization FROM lawyer_specializations WHERE lawyer_user_id=:id ORDER BY specialization",
                Map.of("id", id)));
        result.put("reviews", store.list("""
                SELECT rating,comment,created_at FROM reviews
                 WHERE lawyer_user_id=:id AND visible ORDER BY created_at DESC LIMIT 50
                """, Map.of("id", id)));
        return result;
    }

    @PostMapping("/me/verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    Map<String, Object> apply(@Valid @RequestBody VerificationApplication body, Authentication authentication) {
        var a = CurrentActor.from(authentication);
        boolean alreadyVerified = store.one("""
                SELECT verification_status::text AS status FROM lawyer_profiles WHERE user_id=:user
                """, Map.of("user", a.userId()))
                .map(row -> "VERIFIED".equals(row.get("status"))).orElse(false);
        if (alreadyVerified) {
            throw ApiException.conflict("Verified profile changes require an administrator review workflow");
        }
        store.update("""
                INSERT INTO lawyer_profiles(user_id,tenant_id,bar_council,enrolment_number,enrolment_year,
                                            verification_status,headline,biography,years_experience,
                                            consultation_fee,languages,jurisdictions)
                VALUES (:user,:tenant,:bar,:enrolment,:year,'PENDING',:headline,:bio,:experience,:fee,
                        string_to_array(:languages, ',')::varchar[],string_to_array(:jurisdictions, ',')::text[])
                ON CONFLICT(user_id) DO UPDATE SET bar_council=excluded.bar_council,
                    enrolment_number=excluded.enrolment_number,enrolment_year=excluded.enrolment_year,
                    verification_status='PENDING',headline=excluded.headline,biography=excluded.biography,
                    years_experience=excluded.years_experience,consultation_fee=excluded.consultation_fee,
                    languages=excluded.languages,jurisdictions=excluded.jurisdictions,updated_at=now()
                """, params("user", a.userId(), "tenant", a.tenantId(), "bar", body.barCouncil(),
                "enrolment", body.enrolmentNumber(), "year", body.enrolmentYear(), "headline", body.headline(),
                "bio", body.biography(), "experience", body.yearsExperience(), "fee", body.consultationFee(),
                "languages", String.join(",", body.languages()), "jurisdictions", String.join(",", body.jurisdictions())));
        store.update("DELETE FROM user_roles WHERE user_id=:user AND role='LAWYER'", Map.of("user", a.userId()));
        store.update("""
                UPDATE refresh_sessions SET revoked_at=COALESCE(revoked_at,now())
                 WHERE user_id=:user AND revoked_at IS NULL
                """, Map.of("user", a.userId()));
        store.update("DELETE FROM lawyer_specializations WHERE lawyer_user_id=:user", Map.of("user", a.userId()));
        for (String specialization : body.specializations()) {
            store.update("""
                    INSERT INTO lawyer_specializations(lawyer_user_id,specialization) VALUES (:user,:specialization)
                    """, Map.of("user", a.userId(), "specialization", specialization));
        }
        for (VerificationDocument document : body.documents()) {
            store.update("""
                    INSERT INTO lawyer_verification_documents(id,lawyer_user_id,tenant_id,document_type,storage_key)
                    VALUES (:id,:user,:tenant,:type,:key)
                    """, Map.of("id", UUID.randomUUID(), "user", a.userId(), "tenant", a.tenantId(),
                    "type", document.type(), "key", document.storageKey()));
        }
        store.audit(a, "LAWYER_VERIFICATION_SUBMITTED", "lawyer_profile", a.userId(), Map.of());
        return Map.of("status", "PENDING");
    }

    record VerificationApplication(@NotBlank @Size(max=160) String barCouncil,
                                   @NotBlank @Size(max=100) String enrolmentNumber,
                                   @Min(1900) @Max(2200) int enrolmentYear,
                                   @Size(max=240) String headline, @Size(max=10000) String biography,
                                   @Min(0) @Max(80) int yearsExperience,
                                   @DecimalMin("0.0") BigDecimal consultationFee,
                                   @NotNull @Size(min=1,max=10)
                                   List<@NotBlank @Pattern(regexp="[a-z]{2}(-[A-Z]{2})?") String> languages,
                                   @NotNull @Size(min=1,max=20)
                                   List<@NotBlank @Size(max=120) String> jurisdictions,
                                   @NotNull @Size(min=1,max=20) List<@NotBlank @Size(max=100) String> specializations,
                                   @NotNull @Size(min=1,max=10) List<@Valid VerificationDocument> documents) {}
    record VerificationDocument(@NotBlank @Size(max=80) String type,
                                @NotBlank @Size(max=500) String storageKey) {}
}

@RestController
@RequestMapping("/api/v1/appointments")
@Tag(name = "Appointments")
class AppointmentController {
    private final PlatformStore store;
    AppointmentController(PlatformStore store) { this.store = store; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@Valid @RequestBody NewAppointment body, Authentication authentication) {
        var a = CurrentActor.from(authentication);
        UUID id = UUID.randomUUID();
        store.update("""
                INSERT INTO appointments(id,tenant_id,citizen_user_id,lawyer_user_id,starts_at,ends_at,mode,agenda)
                SELECT :id,:tenant,:citizen,lp.user_id,:starts,:ends,:mode,:agenda
                  FROM lawyer_profiles lp WHERE lp.user_id=:lawyer
                   AND lp.verification_status='VERIFIED' AND lp.accepting_clients
                """, params("id", id, "tenant", a.tenantId(), "citizen", a.userId(), "lawyer", body.lawyerId(),
                "starts", body.startsAt(), "ends", body.endsAt(), "mode", body.mode(), "agenda", body.agenda()));
        if (store.one("SELECT id FROM appointments WHERE id=:id", Map.of("id", id)).isEmpty()) {
            throw ApiException.notFound("Available lawyer");
        }
        store.audit(a, "APPOINTMENT_REQUESTED", "appointment", id, Map.of());
        return Map.of("id", id, "status", "REQUESTED");
    }

    @GetMapping
    List<Map<String, Object>> list(Authentication authentication) {
        var a = CurrentActor.from(authentication);
        return store.list("""
                SELECT a.id,a.lawyer_user_id,u.display_name lawyer_name,a.starts_at,a.ends_at,
                       a.status::text,a.mode,a.agenda,a.created_at
                  FROM appointments a JOIN users u ON u.id=a.lawyer_user_id
                 WHERE a.tenant_id=:tenant AND a.citizen_user_id=:user ORDER BY a.starts_at DESC
                """, Map.of("tenant", a.tenantId(), "user", a.userId()));
    }

    @PostMapping("/{id}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> review(@PathVariable UUID id, @Valid @RequestBody NewReview body,
                               Authentication authentication) {
        var a = CurrentActor.from(authentication);
        store.requireOwned(PlatformStore.Resource.APPOINTMENT, id, a);
        UUID review = UUID.randomUUID();
        int count = store.update("""
                INSERT INTO reviews(id,tenant_id,appointment_id,citizen_user_id,lawyer_user_id,rating,comment)
                SELECT :id,a.tenant_id,a.id,a.citizen_user_id,a.lawyer_user_id,:rating,:comment
                  FROM appointments a WHERE a.id=:appointment AND a.status='COMPLETED'
                """, params("id", review, "appointment", id, "rating", body.rating(), "comment", body.comment()));
        if (count == 0) throw ApiException.conflict("Only completed appointments can be reviewed");
        store.audit(a, "LAWYER_REVIEWED", "review", review, Map.of());
        return Map.of("id", review);
    }

    record NewAppointment(@NotNull UUID lawyerId, @NotNull Instant startsAt, @NotNull Instant endsAt,
                          @NotBlank @Pattern(regexp="VIDEO|PHONE|IN_PERSON") String mode,
                          @Size(max=5000) String agenda) {
        @AssertTrue(message="endsAt must be after startsAt")
        boolean hasValidWindow() { return startsAt == null || endsAt == null || endsAt.isAfter(startsAt); }
    }
    record NewReview(@Min(1) @Max(5) int rating, @Size(max=5000) String comment) {}
}

@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payments")
class PaymentController {
    private final PlatformStore store;
    PaymentController(PlatformStore store) { this.store = store; }

    @PostMapping("/intents")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an internal payment intent; provider capture is intentionally not implemented")
    Map<String, Object> intent(@RequestHeader("Idempotency-Key") @Size(min=8,max=120) String key,
                               @Valid @RequestBody PaymentIntent body, Authentication authentication) {
        var a = CurrentActor.from(authentication);
        if (body.appointmentId() != null) {
            store.requireOwned(PlatformStore.Resource.APPOINTMENT, body.appointmentId(), a);
        }
        var existing = store.one("""
                SELECT id,status::text,amount,currency,provider_reference FROM payments
                 WHERE tenant_id=:tenant AND idempotency_key=:key
                """, Map.of("tenant", a.tenantId(), "key", key));
        if (existing.isPresent()) return existing.get();
        UUID id = UUID.randomUUID();
        store.update("""
                INSERT INTO payments(id,tenant_id,appointment_id,payer_user_id,amount,currency,status,provider,idempotency_key)
                VALUES (:id,:tenant,:appointment,:payer,:amount,:currency,'CREATED','placeholder',:key)
                """, params("id", id, "tenant", a.tenantId(), "appointment", body.appointmentId(),
                "payer", a.userId(), "amount", body.amount(), "currency", body.currency(), "key", key));
        store.audit(a, "PAYMENT_INTENT_CREATED", "payment", id, Map.of());
        return Map.of("id", id, "status", "CREATED", "provider", "placeholder",
                "message", "Configure an RBI-compliant payment provider before enabling collection.");
    }

    record PaymentIntent(UUID appointmentId, @NotNull @DecimalMin("1.00") BigDecimal amount,
                         @NotBlank @Pattern(regexp="[A-Z]{3}") String currency) {}
}

@RestController
@RequestMapping("/api/v1/learning")
@Tag(name = "Legal learning")
class LearningController {
    private final PlatformStore store;
    LearningController(PlatformStore store) { this.store = store; }

    @GetMapping("/categories")
    List<Map<String, Object>> categories() {
        return store.list("""
                SELECT id,slug,name,description,parent_id,locale,sort_order
                  FROM legal_categories WHERE active ORDER BY sort_order,name
                """, Map.of());
    }

    @GetMapping("/faqs")
    List<Map<String, Object>> faqs(@RequestParam(defaultValue="en-IN") String locale) {
        return store.list("""
                SELECT f.id,f.slug,f.question,f.answer_markdown,f.legal_source_uri,f.category_id
                  FROM faqs f WHERE f.published AND f.locale=:locale ORDER BY f.sort_order,f.question
                """, Map.of("locale", locale));
    }

    @GetMapping
    List<Map<String, Object>> catalog(@RequestParam(defaultValue="en-IN") String locale,
                                      @RequestParam(required=false) String domain) {
        return store.list("""
                SELECT id,slug,title,summary,legal_domain,locale,level,published_at
                  FROM learning_resources WHERE published AND locale=:locale
                   AND (CAST(:domain AS text) IS NULL OR legal_domain=CAST(:domain AS text))
                 ORDER BY published_at DESC
                """, params("locale", locale, "domain", domain));
    }

    @GetMapping("/{slug}")
    Map<String, Object> resource(@PathVariable String slug) {
        return store.required("Learning resource", """
                SELECT id,slug,title,summary,body_markdown,legal_domain,locale,level,published_at
                  FROM learning_resources WHERE slug=:slug AND published
                """, Map.of("slug", slug));
    }

    @PatchMapping("/{id}/progress")
    Map<String, Object> progress(@PathVariable UUID id, @Valid @RequestBody Progress body,
                                 Authentication authentication) {
        var a = CurrentActor.from(authentication);
        store.update("""
                INSERT INTO learning_progress(user_id,resource_id,tenant_id,progress_percent,completed_at)
                VALUES (:user,:resource,:tenant,:progress,CASE WHEN :progress=100 THEN now() ELSE NULL END)
                ON CONFLICT(user_id,resource_id) DO UPDATE SET progress_percent=excluded.progress_percent,
                    completed_at=excluded.completed_at,updated_at=now()
                """, Map.of("user", a.userId(), "resource", id, "tenant", a.tenantId(), "progress", body.percent()));
        return Map.of("resourceId", id, "percent", body.percent());
    }
    record Progress(@Min(0) @Max(100) int percent) {}
}
