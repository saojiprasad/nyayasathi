-- Before enabling this, the application transaction interceptor must execute:
--   SET LOCAL app.tenant_id = '<authenticated tenant uuid>'
-- Background/admin connections should use a distinct, tightly controlled BYPASSRLS role.
DO $$
DECLARE table_name text;
BEGIN
  FOREACH table_name IN ARRAY ARRAY[
    'citizen_profiles','user_consents','data_erasure_requests','refresh_sessions','email_verification_tokens',
    'conversations','messages','ai_runs','ai_feedback','legal_documents','case_records','case_events',
    'manual_case_updates','lawyer_verification_documents','appointments',
    'payments','payouts','subscriptions','learning_progress','file_assets',
    'complaints','complaint_evidence','notifications'
  ] LOOP
    EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY',table_name);
    EXECUTE format('CREATE POLICY tenant_isolation ON %I USING (tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id = app_current_tenant_id())',table_name);
  END LOOP;
END $$;

ALTER TABLE lawyer_profiles ENABLE ROW LEVEL SECURITY;
CREATE POLICY lawyer_owner ON lawyer_profiles
  USING (tenant_id=app_current_tenant_id()) WITH CHECK (tenant_id=app_current_tenant_id());
CREATE POLICY verified_lawyer_directory ON lawyer_profiles FOR SELECT
  USING (verification_status='VERIFIED');

ALTER TABLE reviews ENABLE ROW LEVEL SECURITY;
CREATE POLICY review_owner ON reviews
  USING (tenant_id=app_current_tenant_id()) WITH CHECK (tenant_id=app_current_tenant_id());
CREATE POLICY visible_lawyer_reviews ON reviews FOR SELECT USING (visible);
