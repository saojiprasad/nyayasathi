-- PostgreSQL 15+ schema for the Nyaya AI Legal Assistant.
-- User-owned records include tenant_id and indexed ownership columns. See the
-- optional RLS script before enabling policies in a deployment.
CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TYPE account_status AS ENUM ('PENDING','ACTIVE','LOCKED','SUSPENDED','DELETED');
CREATE TYPE role_name AS ENUM ('CITIZEN','LAWYER','CONTENT_EDITOR','MODERATOR','ADMIN');
CREATE TYPE consent_type AS ENUM ('TERMS','PRIVACY','AI_PROCESSING','MARKETING','SENSITIVE_DATA');
CREATE TYPE erasure_status AS ENUM ('REQUESTED','IDENTITY_CHECK','PROCESSING','COMPLETED','REJECTED','CANCELLED');
CREATE TYPE conversation_status AS ENUM ('ACTIVE','ARCHIVED','ESCALATED','DELETED');
CREATE TYPE message_role AS ENUM ('USER','ASSISTANT','SYSTEM','TOOL');
CREATE TYPE ai_run_status AS ENUM ('QUEUED','RUNNING','SUCCEEDED','FAILED','SAFETY_BLOCKED','FALLBACK');
CREATE TYPE document_status AS ENUM ('DRAFT','READY','SIGNED','ARCHIVED','DELETED');
CREATE TYPE case_status AS ENUM ('DRAFT','ACTIVE','STAYED','DISPOSED','CLOSED','UNKNOWN');
CREATE TYPE event_source AS ENUM ('MANUAL','COURT_IMPORT','SYSTEM');
CREATE TYPE verification_status AS ENUM ('NOT_SUBMITTED','PENDING','VERIFIED','REJECTED','SUSPENDED');
CREATE TYPE appointment_status AS ENUM ('REQUESTED','CONFIRMED','COMPLETED','CANCELLED','NO_SHOW');
CREATE TYPE payment_status AS ENUM ('CREATED','REQUIRES_ACTION','AUTHORIZED','CAPTURED','FAILED','REFUNDED');
CREATE TYPE moderation_status AS ENUM ('OPEN','REVIEWING','ACTIONED','DISMISSED');
CREATE TYPE knowledge_status AS ENUM ('DRAFT','PROCESSING','ACTIVE','FAILED','ARCHIVED');
CREATE TYPE complaint_status AS ENUM ('DRAFT','SUBMITTED','ACKNOWLEDGED','IN_REVIEW','RESOLVED','REJECTED','WITHDRAWN');
CREATE TYPE payout_status AS ENUM ('PENDING','PROCESSING','PAID','FAILED','REVERSED','ON_HOLD');
CREATE TYPE subscription_status AS ENUM ('TRIALING','ACTIVE','PAST_DUE','PAUSED','CANCELLED','EXPIRED');

CREATE TABLE users (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id uuid NOT NULL,
 email varchar(320) NOT NULL UNIQUE CHECK(email=lower(email)), phone_e164 varchar(20),
 password_hash varchar(100) NOT NULL, display_name varchar(160) NOT NULL,
 preferred_language varchar(12) NOT NULL DEFAULT 'en-IN',
 status account_status NOT NULL DEFAULT 'ACTIVE', email_verified_at timestamptz, phone_verified_at timestamptz,
 totp_secret text, totp_enabled boolean NOT NULL DEFAULT false,
 failed_login_count integer NOT NULL DEFAULT 0 CHECK(failed_login_count>=0), locked_until timestamptz,
 last_login_at timestamptz, created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(), deleted_at timestamptz
);
CREATE INDEX ix_users_tenant ON users(tenant_id) WHERE deleted_at IS NULL;

CREATE TABLE roles (
 name role_name PRIMARY KEY, description varchar(500) NOT NULL, system_role boolean NOT NULL DEFAULT true,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE permissions (
 code varchar(100) PRIMARY KEY, description varchar(500) NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE role_permissions (
 role role_name NOT NULL REFERENCES roles(name) ON DELETE CASCADE,
 permission_code varchar(100) NOT NULL REFERENCES permissions(code) ON DELETE CASCADE,
 PRIMARY KEY(role,permission_code)
);
INSERT INTO roles(name,description) VALUES
 ('CITIZEN','Citizen self-service access'),('LAWYER','Verified lawyer workflow access'),
 ('CONTENT_EDITOR','Knowledge and learning content editor'),('MODERATOR','Trust and safety moderator'),
 ('ADMIN','Platform administrator');
INSERT INTO permissions(code,description) VALUES
 ('profile:self','Read and update own profile'),('conversation:self','Use own AI conversations'),
 ('document:self','Manage own legal documents'),('case:self','Manage own tracked cases'),
 ('lawyer:apply','Submit lawyer verification'),('appointment:self','Manage own appointments'),
 ('learning:self','Use learning catalogue and progress'),('moderation:manage','Manage moderation queue'),
 ('knowledge:manage','Manage knowledge sources'),('audit:read','Read audit records'),
 ('lawyer:verify','Decide lawyer verification'),('privacy:manage','Process privacy requests');
INSERT INTO role_permissions(role,permission_code) VALUES
 ('CITIZEN','profile:self'),('CITIZEN','conversation:self'),('CITIZEN','document:self'),
 ('CITIZEN','case:self'),('CITIZEN','lawyer:apply'),('CITIZEN','appointment:self'),
 ('CITIZEN','learning:self'),('LAWYER','profile:self'),('LAWYER','appointment:self'),
 ('CONTENT_EDITOR','knowledge:manage'),('MODERATOR','moderation:manage'),
 ('ADMIN','moderation:manage'),('ADMIN','knowledge:manage'),('ADMIN','audit:read'),
 ('ADMIN','lawyer:verify'),('ADMIN','privacy:manage');

CREATE TABLE user_roles (
 user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE, role role_name NOT NULL REFERENCES roles(name),
 granted_by uuid REFERENCES users(id), granted_at timestamptz NOT NULL DEFAULT now(), PRIMARY KEY(user_id,role)
);
CREATE TABLE refresh_sessions (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE, tenant_id uuid NOT NULL,
 token_hash char(64) NOT NULL UNIQUE, user_agent varchar(500), ip_address inet,
 created_at timestamptz NOT NULL DEFAULT now(), last_used_at timestamptz NOT NULL DEFAULT now(),
 expires_at timestamptz NOT NULL, revoked_at timestamptz, replaced_by uuid REFERENCES refresh_sessions(id),
 CHECK(expires_at>created_at)
);
CREATE INDEX ix_refresh_active ON refresh_sessions(user_id,expires_at) WHERE revoked_at IS NULL;
CREATE TABLE email_verification_tokens (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 tenant_id uuid NOT NULL, token_hash char(64) NOT NULL UNIQUE,
 expires_at timestamptz NOT NULL, used_at timestamptz, created_at timestamptz NOT NULL DEFAULT now(),
 CHECK(expires_at>created_at)
);
CREATE INDEX ix_email_verification_active ON email_verification_tokens(user_id,expires_at) WHERE used_at IS NULL;
CREATE TABLE mfa_recovery_codes (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 code_hash char(64) NOT NULL, used_at timestamptz, created_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE(user_id,code_hash)
);

CREATE TABLE citizen_profiles (
 user_id uuid PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE, tenant_id uuid NOT NULL,
 date_of_birth date, gender varchar(40), occupation varchar(120), state_code char(2), district varchar(120),
 pin_code char(6) CHECK(pin_code IS NULL OR pin_code~'^[0-9]{6}$'), address_line text,
 accessibility_needs text, emergency_contact jsonb NOT NULL DEFAULT '{}', profile_data jsonb NOT NULL DEFAULT '{}',
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_profiles_tenant ON citizen_profiles(tenant_id);
CREATE TABLE user_consents (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 tenant_id uuid NOT NULL, consent consent_type NOT NULL, version varchar(40) NOT NULL, granted boolean NOT NULL,
 lawful_basis varchar(80), ip_address inet, user_agent varchar(500), recorded_at timestamptz NOT NULL DEFAULT now(),
 withdrawn_at timestamptz
);
CREATE INDEX ix_consents_user ON user_consents(user_id,consent,recorded_at DESC);
CREATE TABLE data_erasure_requests (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), user_id uuid NOT NULL REFERENCES users(id), tenant_id uuid NOT NULL,
 status erasure_status NOT NULL DEFAULT 'REQUESTED', reason text, requested_at timestamptz NOT NULL DEFAULT now(),
 due_at timestamptz NOT NULL DEFAULT(now()+interval '30 days'), completed_at timestamptz,
 rejection_reason text, updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_erasure_queue ON data_erasure_requests(status,due_at);

CREATE TABLE prompt_versions (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), prompt_key varchar(100) NOT NULL, version integer NOT NULL CHECK(version>0),
 locale varchar(12) NOT NULL DEFAULT 'en-IN', system_prompt text NOT NULL, model_config jsonb NOT NULL DEFAULT '{}',
 safety_config jsonb NOT NULL DEFAULT '{}', active boolean NOT NULL DEFAULT false,
 created_by uuid REFERENCES users(id), created_at timestamptz NOT NULL DEFAULT now(), UNIQUE(prompt_key,version,locale)
);
CREATE UNIQUE INDEX uq_prompt_active ON prompt_versions(prompt_key,locale) WHERE active;
CREATE TABLE conversations (
 id uuid PRIMARY KEY, tenant_id uuid NOT NULL, owner_user_id uuid NOT NULL REFERENCES users(id),
 title varchar(240), legal_domain varchar(100), locale varchar(12) NOT NULL DEFAULT 'en-IN',
 status conversation_status NOT NULL DEFAULT 'ACTIVE', summary text,
 next_message_sequence bigint NOT NULL DEFAULT 1 CHECK(next_message_sequence>0),
 sensitivity varchar(30) NOT NULL DEFAULT 'NORMAL' CHECK(sensitivity IN('NORMAL','SENSITIVE','HIGHLY_SENSITIVE')),
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), deleted_at timestamptz
);
CREATE INDEX ix_conversations_owner ON conversations(tenant_id,owner_user_id,updated_at DESC) WHERE deleted_at IS NULL;
CREATE TABLE conversation_participants (
 conversation_id uuid NOT NULL REFERENCES conversations(id) ON DELETE CASCADE, user_id uuid NOT NULL REFERENCES users(id),
 participant_role varchar(30) NOT NULL DEFAULT 'OWNER', joined_at timestamptz NOT NULL DEFAULT now(),
 PRIMARY KEY(conversation_id,user_id)
);
CREATE TABLE messages (
 id uuid PRIMARY KEY, conversation_id uuid NOT NULL REFERENCES conversations(id) ON DELETE CASCADE, tenant_id uuid NOT NULL,
 author_user_id uuid REFERENCES users(id), role message_role NOT NULL, content text NOT NULL,
 content_format varchar(20) NOT NULL DEFAULT 'MARKDOWN', locale varchar(12) NOT NULL DEFAULT 'en-IN',
 sequence_no bigint NOT NULL, safety_labels jsonb NOT NULL DEFAULT '[]', metadata jsonb NOT NULL DEFAULT '{}',
 created_at timestamptz NOT NULL DEFAULT now(), deleted_at timestamptz, UNIQUE(conversation_id,sequence_no)
);
CREATE INDEX ix_messages_sequence ON messages(conversation_id,sequence_no) WHERE deleted_at IS NULL;
CREATE TABLE ai_runs (
 id uuid PRIMARY KEY, conversation_id uuid REFERENCES conversations(id) ON DELETE SET NULL,
 request_message_id uuid REFERENCES messages(id) ON DELETE SET NULL, response_message_id uuid REFERENCES messages(id) ON DELETE SET NULL,
 tenant_id uuid NOT NULL, prompt_version_id uuid REFERENCES prompt_versions(id), provider varchar(80) NOT NULL,
 model varchar(120) NOT NULL, status ai_run_status NOT NULL, latency_ms integer CHECK(latency_ms IS NULL OR latency_ms>=0),
 input_tokens integer, output_tokens integer, grounded boolean NOT NULL DEFAULT false,
 error_code varchar(80), trace_id varchar(100), created_at timestamptz NOT NULL DEFAULT now(), completed_at timestamptz
);
CREATE INDEX ix_ai_runs_tenant ON ai_runs(tenant_id,created_at DESC);
CREATE TABLE legal_citations (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), ai_run_id uuid NOT NULL REFERENCES ai_runs(id) ON DELETE CASCADE,
 external_source_id varchar(240), source_title text NOT NULL, source_uri text,
 authority varchar(240), provision varchar(300), jurisdiction varchar(100), source_version varchar(120),
 last_reviewed_at timestamptz, excerpt text, retrieval_score real CHECK(retrieval_score IS NULL OR
 retrieval_score BETWEEN 0 AND 1), verified_at timestamptz, ordinal integer NOT NULL CHECK(ordinal>0)
);
CREATE INDEX ix_legal_citations_run ON legal_citations(ai_run_id,ordinal);

CREATE TABLE ai_feedback (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), ai_run_id uuid NOT NULL REFERENCES ai_runs(id) ON DELETE CASCADE,
 response_message_id uuid REFERENCES messages(id) ON DELETE SET NULL, tenant_id uuid NOT NULL,
 user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 vote smallint NOT NULL CHECK(vote IN(-1,1)),
 reason_code varchar(40) CHECK(reason_code IS NULL OR reason_code IN(
   'HELPFUL','ACCURATE','UNCLEAR','INCORRECT','OUTDATED','MISSING_CITATION','UNSAFE','OTHER')),
 comment varchar(2000), created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(), UNIQUE(ai_run_id,user_id)
);
CREATE INDEX ix_ai_feedback_tenant ON ai_feedback(tenant_id,created_at DESC);
CREATE INDEX ix_ai_feedback_run ON ai_feedback(ai_run_id);

CREATE TABLE legal_categories (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), slug varchar(120) NOT NULL UNIQUE,
 name varchar(200) NOT NULL, description text, parent_id uuid REFERENCES legal_categories(id),
 locale varchar(12) NOT NULL DEFAULT 'en-IN', sort_order integer NOT NULL DEFAULT 0,
 active boolean NOT NULL DEFAULT true, created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_legal_categories_parent ON legal_categories(parent_id,sort_order) WHERE active;

CREATE TABLE faqs (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), category_id uuid REFERENCES legal_categories(id),
 slug varchar(160) NOT NULL, locale varchar(12) NOT NULL DEFAULT 'en-IN',
 question varchar(500) NOT NULL, answer_markdown text NOT NULL, legal_source_uri text,
 published boolean NOT NULL DEFAULT false, sort_order integer NOT NULL DEFAULT 0,
 created_by uuid REFERENCES users(id), approved_by uuid REFERENCES users(id),
 published_at timestamptz, created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(), UNIQUE(slug,locale)
);
CREATE INDEX ix_faq_catalog ON faqs(locale,category_id,sort_order) WHERE published;

CREATE TABLE legal_templates (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), template_key varchar(100) NOT NULL, name varchar(240) NOT NULL,
 legal_domain varchar(100) NOT NULL, locale varchar(12) NOT NULL DEFAULT 'en-IN',
 jurisdiction varchar(80) NOT NULL DEFAULT 'IN', description text, schema_json jsonb NOT NULL DEFAULT '{}',
 body_template text NOT NULL, version integer NOT NULL DEFAULT 1 CHECK(version>0), active boolean NOT NULL DEFAULT true,
 created_by uuid REFERENCES users(id), created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(), UNIQUE(template_key,version,locale)
);
CREATE INDEX ix_templates_active ON legal_templates(legal_domain,locale) WHERE active;
CREATE TABLE legal_documents (
 id uuid PRIMARY KEY, tenant_id uuid NOT NULL, owner_user_id uuid NOT NULL REFERENCES users(id),
 template_id uuid REFERENCES legal_templates(id), title varchar(300) NOT NULL,
 status document_status NOT NULL DEFAULT 'DRAFT', jurisdiction varchar(80) NOT NULL DEFAULT 'IN',
 current_version integer NOT NULL DEFAULT 1 CHECK(current_version>0),
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), deleted_at timestamptz
);
CREATE INDEX ix_documents_owner ON legal_documents(tenant_id,owner_user_id,updated_at DESC) WHERE deleted_at IS NULL;
CREATE TABLE document_versions (
 id uuid PRIMARY KEY, document_id uuid NOT NULL REFERENCES legal_documents(id) ON DELETE CASCADE,
 version integer NOT NULL CHECK(version>0), content text NOT NULL, form_data jsonb NOT NULL DEFAULT '{}',
 change_note varchar(500), checksum_sha256 char(64), created_by uuid NOT NULL REFERENCES users(id),
 created_at timestamptz NOT NULL DEFAULT now(), UNIQUE(document_id,version)
);

CREATE TABLE case_records (
 id uuid PRIMARY KEY, tenant_id uuid NOT NULL, owner_user_id uuid NOT NULL REFERENCES users(id),
 cnr_number char(16) CHECK(cnr_number IS NULL OR cnr_number~'^[A-Z0-9]{16}$'), case_number varchar(100),
 case_type varchar(100), court_name varchar(240) NOT NULL, court_complex varchar(240), state_code char(2),
 district varchar(120), filing_number varchar(100), filing_date date, registration_date date,
 status case_status NOT NULL DEFAULT 'DRAFT', next_hearing_at timestamptz, source event_source NOT NULL DEFAULT 'MANUAL',
 last_synced_at timestamptz, sync_error text, created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(), deleted_at timestamptz
);
CREATE UNIQUE INDEX uq_case_cnr_tenant ON case_records(tenant_id,cnr_number) WHERE cnr_number IS NOT NULL AND deleted_at IS NULL;
CREATE INDEX ix_cases_owner ON case_records(tenant_id,owner_user_id,updated_at DESC) WHERE deleted_at IS NULL;
CREATE TABLE case_parties (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), case_id uuid NOT NULL REFERENCES case_records(id) ON DELETE CASCADE,
 party_type varchar(40) NOT NULL CHECK(party_type IN('PETITIONER','RESPONDENT','APPELLANT','ACCUSED','COMPLAINANT','OTHER')),
 name varchar(240) NOT NULL, advocate_name varchar(240), is_current_user boolean NOT NULL DEFAULT false
);
CREATE TABLE case_events (
 id uuid PRIMARY KEY, case_id uuid NOT NULL REFERENCES case_records(id) ON DELETE CASCADE, tenant_id uuid NOT NULL,
 event_type varchar(60) NOT NULL, event_at timestamptz NOT NULL, title varchar(300) NOT NULL, description text,
 court_room varchar(80), judge_name varchar(240), source event_source NOT NULL DEFAULT 'MANUAL',
 source_reference varchar(300), created_by uuid REFERENCES users(id), created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_case_events ON case_events(case_id,event_at DESC);
CREATE VIEW court_hearings AS
 SELECT id,case_id,tenant_id,event_at AS scheduled_at,title,description,court_room,judge_name,
        source,source_reference,created_by,created_at
   FROM case_events WHERE event_type='HEARING';
CREATE TABLE manual_case_updates (
 id uuid PRIMARY KEY, case_id uuid NOT NULL REFERENCES case_records(id) ON DELETE CASCADE, tenant_id uuid NOT NULL,
 submitted_by uuid NOT NULL REFERENCES users(id), field_changes jsonb NOT NULL, reason varchar(500) NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE lawyer_profiles (
 user_id uuid PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE, tenant_id uuid NOT NULL,
 bar_council varchar(160), enrolment_number varchar(100), enrolment_year smallint CHECK(enrolment_year BETWEEN 1900 AND 2200),
 verification_status verification_status NOT NULL DEFAULT 'NOT_SUBMITTED', headline varchar(240), biography text,
 years_experience smallint CHECK(years_experience BETWEEN 0 AND 80),
 consultation_fee numeric(12,2) CHECK(consultation_fee IS NULL OR consultation_fee>=0), currency char(3) NOT NULL DEFAULT 'INR',
 languages varchar(12)[] NOT NULL DEFAULT ARRAY['en-IN']::varchar[], jurisdictions text[] NOT NULL DEFAULT ARRAY[]::text[],
 office_address jsonb NOT NULL DEFAULT '{}', accepting_clients boolean NOT NULL DEFAULT false,
 verified_at timestamptz, verified_by uuid REFERENCES users(id),
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_lawyers_verified ON lawyer_profiles(verification_status,accepting_clients,consultation_fee);
CREATE TABLE lawyer_specializations (
 lawyer_user_id uuid NOT NULL REFERENCES lawyer_profiles(user_id) ON DELETE CASCADE,
 specialization varchar(100) NOT NULL, PRIMARY KEY(lawyer_user_id,specialization)
);
CREATE TABLE lawyer_verification_documents (
 id uuid PRIMARY KEY, lawyer_user_id uuid NOT NULL REFERENCES lawyer_profiles(user_id) ON DELETE CASCADE,
 tenant_id uuid NOT NULL, document_type varchar(80) NOT NULL, storage_key varchar(500) NOT NULL,
 checksum_sha256 char(64), status verification_status NOT NULL DEFAULT 'PENDING', reviewer_notes text,
 reviewed_by uuid REFERENCES users(id), reviewed_at timestamptz, created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE appointments (
 id uuid PRIMARY KEY, tenant_id uuid NOT NULL, citizen_user_id uuid NOT NULL REFERENCES users(id),
 lawyer_user_id uuid NOT NULL REFERENCES lawyer_profiles(user_id), starts_at timestamptz NOT NULL,
 ends_at timestamptz NOT NULL CHECK(ends_at>starts_at), status appointment_status NOT NULL DEFAULT 'REQUESTED',
 mode varchar(20) NOT NULL CHECK(mode IN('VIDEO','PHONE','IN_PERSON')), agenda text,
 meeting_reference varchar(500), cancellation_reason text, created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_appointments_citizen ON appointments(tenant_id,citizen_user_id,starts_at DESC);
CREATE INDEX ix_appointments_lawyer ON appointments(lawyer_user_id,starts_at DESC);
CREATE TABLE reviews (
 id uuid PRIMARY KEY, tenant_id uuid NOT NULL, appointment_id uuid NOT NULL UNIQUE REFERENCES appointments(id),
 citizen_user_id uuid NOT NULL REFERENCES users(id), lawyer_user_id uuid NOT NULL REFERENCES lawyer_profiles(user_id),
 rating smallint NOT NULL CHECK(rating BETWEEN 1 AND 5), comment text, visible boolean NOT NULL DEFAULT true,
 moderation_status moderation_status, created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_reviews_lawyer ON reviews(lawyer_user_id,visible,created_at DESC);
CREATE TABLE payments (
 id uuid PRIMARY KEY, tenant_id uuid NOT NULL, appointment_id uuid REFERENCES appointments(id),
 payer_user_id uuid NOT NULL REFERENCES users(id), payee_user_id uuid REFERENCES users(id),
 amount numeric(12,2) NOT NULL CHECK(amount>0), currency char(3) NOT NULL DEFAULT 'INR',
 status payment_status NOT NULL DEFAULT 'CREATED', provider varchar(80) NOT NULL, provider_reference varchar(240),
 idempotency_key varchar(120) NOT NULL, metadata jsonb NOT NULL DEFAULT '{}',
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE(tenant_id,idempotency_key)
);
CREATE INDEX ix_payments_owner ON payments(tenant_id,payer_user_id,created_at DESC);

CREATE TABLE payouts (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id uuid NOT NULL,
 payment_id uuid NOT NULL UNIQUE REFERENCES payments(id), payee_user_id uuid NOT NULL REFERENCES users(id),
 gross_amount numeric(12,2) NOT NULL CHECK(gross_amount>0),
 platform_fee numeric(12,2) NOT NULL DEFAULT 0 CHECK(platform_fee>=0),
 tax_withheld numeric(12,2) NOT NULL DEFAULT 0 CHECK(tax_withheld>=0),
 net_amount numeric(12,2) NOT NULL CHECK(net_amount>=0),
 currency char(3) NOT NULL DEFAULT 'INR', status payout_status NOT NULL DEFAULT 'PENDING',
 provider varchar(80) NOT NULL, provider_reference varchar(240), scheduled_at timestamptz,
 paid_at timestamptz, failure_reason text, created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(),
 CHECK(net_amount=gross_amount-platform_fee-tax_withheld)
);
CREATE INDEX ix_payout_queue ON payouts(status,scheduled_at) WHERE status IN('PENDING','PROCESSING','ON_HOLD');
CREATE INDEX ix_payout_payee ON payouts(tenant_id,payee_user_id,created_at DESC);

CREATE TABLE subscription_plans (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), code varchar(80) NOT NULL UNIQUE, name varchar(200) NOT NULL,
 description text, audience varchar(20) NOT NULL DEFAULT 'CITIZEN' CHECK(audience IN('CITIZEN','LAWYER','ALL')),
 price numeric(12,2) NOT NULL CHECK(price>=0), currency char(3) NOT NULL DEFAULT 'INR',
 billing_interval varchar(20) NOT NULL CHECK(billing_interval IN('MONTH','YEAR','ONE_TIME')),
 features jsonb NOT NULL DEFAULT '{}', active boolean NOT NULL DEFAULT true,
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE subscriptions (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id uuid NOT NULL,
 user_id uuid NOT NULL REFERENCES users(id), plan_id uuid NOT NULL REFERENCES subscription_plans(id),
 status subscription_status NOT NULL DEFAULT 'TRIALING', provider varchar(80),
 provider_customer_reference varchar(240), provider_subscription_reference varchar(240),
 starts_at timestamptz NOT NULL DEFAULT now(), trial_ends_at timestamptz,
 current_period_start timestamptz NOT NULL DEFAULT now(), current_period_end timestamptz NOT NULL,
 cancel_at_period_end boolean NOT NULL DEFAULT false, cancelled_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(),
 CHECK(current_period_end>current_period_start)
);
CREATE UNIQUE INDEX uq_subscription_provider ON subscriptions(provider,provider_subscription_reference)
 WHERE provider_subscription_reference IS NOT NULL;
CREATE UNIQUE INDEX uq_subscription_active_user ON subscriptions(tenant_id,user_id)
 WHERE status IN('TRIALING','ACTIVE','PAST_DUE','PAUSED');
CREATE INDEX ix_subscription_renewal ON subscriptions(status,current_period_end)
 WHERE status IN('TRIALING','ACTIVE','PAST_DUE');

CREATE TABLE learning_resources (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), slug varchar(160) NOT NULL UNIQUE, title varchar(300) NOT NULL,
 summary text, body_markdown text NOT NULL, legal_domain varchar(100), locale varchar(12) NOT NULL DEFAULT 'en-IN',
 level varchar(20) NOT NULL DEFAULT 'BASIC' CHECK(level IN('BASIC','INTERMEDIATE','ADVANCED')),
 published boolean NOT NULL DEFAULT false, published_at timestamptz, created_by uuid REFERENCES users(id),
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_learning_catalog ON learning_resources(locale,legal_domain) WHERE published;
CREATE TABLE learning_progress (
 user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 resource_id uuid NOT NULL REFERENCES learning_resources(id) ON DELETE CASCADE, tenant_id uuid NOT NULL,
 progress_percent smallint NOT NULL DEFAULT 0 CHECK(progress_percent BETWEEN 0 AND 100),
 completed_at timestamptz, updated_at timestamptz NOT NULL DEFAULT now(), PRIMARY KEY(user_id,resource_id)
);
CREATE TABLE moderation_reports (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id uuid, reporter_user_id uuid REFERENCES users(id),
 subject_type varchar(60) NOT NULL, subject_id uuid NOT NULL, reason varchar(100) NOT NULL, details text,
 status moderation_status NOT NULL DEFAULT 'OPEN', assigned_to uuid REFERENCES users(id), resolution text,
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_moderation_queue ON moderation_reports(status,created_at);
CREATE TABLE knowledge_sources (
 id uuid PRIMARY KEY, title varchar(300) NOT NULL, source_uri text NOT NULL, publisher varchar(240) NOT NULL,
 jurisdiction varchar(80) NOT NULL DEFAULT 'IN', legal_domain varchar(100), status knowledge_status NOT NULL DEFAULT 'DRAFT',
 version_label varchar(120) NOT NULL, effective_from date, effective_to date, last_reviewed_at timestamptz,
 retired_at timestamptz, supersedes_source_id uuid REFERENCES knowledge_sources(id),
 content_hash char(64), metadata jsonb NOT NULL DEFAULT '{}',
 created_by uuid REFERENCES users(id), approved_by uuid REFERENCES users(id),
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(),
 CHECK(status<>'ACTIVE' OR approved_by IS NOT NULL),
 CHECK(status<>'ACTIVE' OR last_reviewed_at IS NOT NULL),
 CHECK(status<>'ACTIVE' OR content_hash IS NOT NULL),
 CHECK(status<>'ACTIVE' OR retired_at IS NULL),
 CHECK(supersedes_source_id IS NULL OR supersedes_source_id<>id),
 CHECK(effective_to IS NULL OR effective_from IS NULL OR effective_to>=effective_from)
);
CREATE INDEX ix_knowledge_active ON knowledge_sources(jurisdiction,legal_domain,updated_at DESC) WHERE status='ACTIVE';
CREATE INDEX ix_knowledge_supersession ON knowledge_sources(supersedes_source_id) WHERE supersedes_source_id IS NOT NULL;
CREATE TABLE knowledge_chunks (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), source_id uuid NOT NULL REFERENCES knowledge_sources(id) ON DELETE CASCADE,
 ordinal integer NOT NULL CHECK(ordinal>=0), provision varchar(300), content text NOT NULL, token_count integer,
 embedding_model varchar(120), embedding real[], metadata jsonb NOT NULL DEFAULT '{}',
 search_vector tsvector GENERATED ALWAYS AS (
   to_tsvector('simple',coalesce(provision,'')||' '||content)
 ) STORED,
 created_at timestamptz NOT NULL DEFAULT now(), UNIQUE(source_id,ordinal)
);
CREATE INDEX ix_kb_chunks_source ON knowledge_chunks(source_id,ordinal);
CREATE INDEX ix_kb_chunks_fts ON knowledge_chunks USING gin(search_vector);

CREATE TABLE file_assets (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id uuid NOT NULL, owner_user_id uuid NOT NULL REFERENCES users(id),
 storage_key varchar(500) NOT NULL UNIQUE, original_name varchar(300) NOT NULL, content_type varchar(160) NOT NULL,
 size_bytes bigint NOT NULL CHECK(size_bytes BETWEEN 1 AND 52428800), checksum_sha256 char(64) NOT NULL,
 malware_scan_status varchar(30) NOT NULL DEFAULT 'PENDING' CHECK(malware_scan_status IN('PENDING','CLEAN','INFECTED','ERROR')),
 retention_until timestamptz, created_at timestamptz NOT NULL DEFAULT now(), deleted_at timestamptz,
 UNIQUE(id,tenant_id)
);

CREATE TABLE complaints (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id uuid NOT NULL,
 owner_user_id uuid NOT NULL REFERENCES users(id), category_id uuid REFERENCES legal_categories(id),
 title varchar(300) NOT NULL, description text NOT NULL, against_party jsonb NOT NULL DEFAULT '{}',
 authority_name varchar(300), authority_type varchar(80), reference_number varchar(160),
 status complaint_status NOT NULL DEFAULT 'DRAFT', incident_at timestamptz, submitted_at timestamptz,
 acknowledged_at timestamptz, resolved_at timestamptz, resolution text,
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(),
 deleted_at timestamptz, UNIQUE(id,tenant_id)
);
CREATE INDEX ix_complaints_owner ON complaints(tenant_id,owner_user_id,updated_at DESC) WHERE deleted_at IS NULL;
CREATE INDEX ix_complaints_queue ON complaints(status,submitted_at) WHERE status NOT IN('DRAFT','RESOLVED','WITHDRAWN');
CREATE INDEX ix_complaints_reference ON complaints(authority_type,reference_number) WHERE reference_number IS NOT NULL;

CREATE TABLE complaint_evidence (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), complaint_id uuid NOT NULL,
 tenant_id uuid NOT NULL, file_asset_id uuid NOT NULL,
 evidence_type varchar(80) NOT NULL, description varchar(1000), captured_at timestamptz,
 created_by uuid NOT NULL REFERENCES users(id), created_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE(complaint_id,file_asset_id),
 FOREIGN KEY(complaint_id,tenant_id) REFERENCES complaints(id,tenant_id) ON DELETE CASCADE,
 FOREIGN KEY(file_asset_id,tenant_id) REFERENCES file_assets(id,tenant_id)
);
CREATE INDEX ix_complaint_evidence ON complaint_evidence(complaint_id,created_at);

CREATE TABLE notifications (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id uuid NOT NULL,
 user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 channel varchar(20) NOT NULL CHECK(channel IN('IN_APP','EMAIL','SMS','PUSH')), template_key varchar(100) NOT NULL,
 payload jsonb NOT NULL, scheduled_at timestamptz NOT NULL DEFAULT now(), sent_at timestamptz, failed_at timestamptz,
 failure_reason text, read_at timestamptz, created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_notifications_delivery ON notifications(channel,scheduled_at) WHERE sent_at IS NULL AND failed_at IS NULL;
CREATE TABLE audit_events (
 id bigserial PRIMARY KEY, occurred_at timestamptz NOT NULL DEFAULT now(), tenant_id uuid, actor_user_id uuid,
 action varchar(120) NOT NULL, entity_type varchar(100), entity_id uuid, ip_address inet, user_agent varchar(500),
 trace_id varchar(100), outcome varchar(30) NOT NULL DEFAULT 'SUCCESS', details jsonb NOT NULL DEFAULT '{}'
);
CREATE INDEX ix_audit_tenant_time ON audit_events(tenant_id,occurred_at DESC);
CREATE INDEX ix_audit_actor_time ON audit_events(actor_user_id,occurred_at DESC);

CREATE FUNCTION reject_audit_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'audit_events is append-only'; END $$;
CREATE TRIGGER audit_events_append_only BEFORE UPDATE OR DELETE ON audit_events
FOR EACH ROW EXECUTE FUNCTION reject_audit_mutation();

CREATE FUNCTION app_current_tenant_id() RETURNS uuid LANGUAGE sql STABLE AS $$
 SELECT nullif(current_setting('app.tenant_id',true),'')::uuid
$$;
