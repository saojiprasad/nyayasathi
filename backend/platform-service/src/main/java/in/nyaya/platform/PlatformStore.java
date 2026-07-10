package in.nyaya.platform;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.nyaya.common.api.ApiException;
import in.nyaya.common.security.CurrentActor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.slf4j.MDC;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
class PlatformStore {
    private final NamedParameterJdbcTemplate db;
    private final ObjectMapper json;

    PlatformStore(NamedParameterJdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    List<Map<String, Object>> list(String sql, Map<String, ?> params) {
        return db.queryForList(sql, params);
    }

    Optional<Map<String, Object>> one(String sql, Map<String, ?> params) {
        var rows = db.queryForList(sql, params);
        return rows.stream().findFirst();
    }

    Map<String, Object> required(String resource, String sql, Map<String, ?> params) {
        return one(sql, params).orElseThrow(() -> ApiException.notFound(resource));
    }

    int update(String sql, Map<String, ?> params) { return db.update(sql, params); }

    String json(Object value) {
        try { return json.writeValueAsString(value == null ? Map.of() : value); }
        catch (JsonProcessingException ex) { throw new IllegalArgumentException("Value cannot be encoded as JSON", ex); }
    }

    void requireOwned(Resource resource, UUID id, CurrentActor actor) {
        String table = switch (resource) {
            case CONVERSATION -> "conversations";
            case DOCUMENT -> "legal_documents";
            case CASE -> "case_records";
            case APPOINTMENT -> "appointments";
        };
        String owner = resource == Resource.APPOINTMENT ? "citizen_user_id" : "owner_user_id";
        var found = one("SELECT id FROM " + table + " WHERE id=:id AND tenant_id=:tenant AND " + owner + "=:user",
                Map.of("id", id, "tenant", actor.tenantId(), "user", actor.userId()));
        if (found.isEmpty()) throw ApiException.notFound(resource.label);
    }

    void audit(CurrentActor actor, String action, String entityType, UUID entityId, Map<String, ?> details) {
        var parameters = new java.util.HashMap<String,Object>();
        parameters.put("tenant", actor.tenantId());
        parameters.put("actor", actor.userId());
        parameters.put("action", action);
        parameters.put("type", entityType);
        parameters.put("id", entityId);
        parameters.put("trace", MDC.get("traceId"));
        parameters.put("details", json(details));
        update("""
                INSERT INTO audit_events(tenant_id,actor_user_id,action,entity_type,entity_id,trace_id,details)
                VALUES (:tenant,:actor,:action,:type,:id,:trace,CAST(:details AS jsonb))
                """, parameters);
    }

    enum Resource {
        CONVERSATION("Conversation"), DOCUMENT("Document"), CASE("Case"), APPOINTMENT("Appointment");
        final String label;
        Resource(String label) { this.label = label; }
    }
}
