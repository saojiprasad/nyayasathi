-- Development-only Flyway location. Do not add database/dev to production locations.
-- No account or credential is seeded.
INSERT INTO legal_categories(id,slug,name,description,sort_order) VALUES
 ('01000000-0000-0000-0000-000000000001','consumer-law','Consumer law','Consumer transactions and redressal.',10),
 ('01000000-0000-0000-0000-000000000002','family-law','Family law','General family-law learning and workflows.',20),
 ('01000000-0000-0000-0000-000000000003','criminal-law','Criminal law','General criminal-process information.',30)
ON CONFLICT DO NOTHING;

INSERT INTO faqs(id,category_id,slug,question,answer_markdown,published,published_at)
VALUES ('02000000-0000-0000-0000-000000000001','01000000-0000-0000-0000-000000000001',
        'is-ai-answer-legal-advice','Is an AI answer legal advice?',
        'No. It is general legal information. Consult a licensed advocate for advice specific to your situation.',
        true,now())
ON CONFLICT DO NOTHING;

INSERT INTO subscription_plans(id,code,name,description,audience,price,billing_interval,features)
VALUES
 ('03000000-0000-0000-0000-000000000001','CITIZEN_FREE','Citizen Free','Core self-service tools.','CITIZEN',0,'MONTH',
  '{"conversations_per_month":10}'),
 ('03000000-0000-0000-0000-000000000002','LAWYER_PRO','Lawyer Pro','Professional directory and scheduling tools.','LAWYER',999,'MONTH',
  '{"directory":true,"scheduling":true}')
ON CONFLICT DO NOTHING;

INSERT INTO prompt_versions(id,prompt_key,version,locale,system_prompt,model_config,safety_config,active)
VALUES ('10000000-0000-0000-0000-000000000001','citizen-legal-chat',1,'en-IN',
        'Provide grounded general information about Indian law. State uncertainty, cite primary sources, and recommend a qualified advocate for fact-specific advice.',
        '{"temperature":0.2,"max_output_tokens":1200}',
        '{"disallow_impersonation":true,"disclaimer_required":true}',true)
ON CONFLICT DO NOTHING;

INSERT INTO legal_templates(id,template_key,name,legal_domain,locale,jurisdiction,description,schema_json,body_template,version,active)
VALUES
 ('20000000-0000-0000-0000-000000000001','consumer-complaint','Consumer complaint notice','CONSUMER','en-IN','IN',
  'Starter notice for a consumer grievance. Review before sending.',
  '{"type":"object","required":["consumerName","businessName","facts","remedy"],"properties":{"consumerName":{"type":"string"},"businessName":{"type":"string"},"facts":{"type":"string"},"remedy":{"type":"string"}}}',
  E'To: {{businessName}}\n\nSubject: Consumer grievance\n\nI, {{consumerName}}, state: {{facts}}\n\nRequested remedy: {{remedy}}\n\nThis draft should be reviewed for the applicable forum and limitation period.',1,true),
 ('20000000-0000-0000-0000-000000000002','rti-application','Right to Information application','ADMINISTRATIVE','en-IN','IN',
  'Basic RTI application structure under the Right to Information Act, 2005.',
  '{"type":"object","required":["publicAuthority","informationRequested"],"properties":{"publicAuthority":{"type":"string"},"informationRequested":{"type":"string"}}}',
  E'To: The Public Information Officer\n{{publicAuthority}}\n\nInformation requested:\n{{informationRequested}}\n\nPlease provide the information in the requested form, subject to the Act.',1,true)
ON CONFLICT DO NOTHING;

INSERT INTO learning_resources(id,slug,title,summary,body_markdown,legal_domain,locale,level,published,published_at)
VALUES
 ('30000000-0000-0000-0000-000000000001','understanding-legal-notices','Understanding a legal notice',
  'How to read, preserve, and respond to a legal notice.',
  E'# Understanding a legal notice\n\nDo not ignore deadlines. Preserve the envelope and attachments, record when it was received, and verify the sender. Avoid admissions before understanding the allegations. A qualified advocate can assess limitation, jurisdiction, and an appropriate response.\n\nThis lesson is general information, not legal advice.',
  'GENERAL','en-IN','BASIC',true,now()),
 ('30000000-0000-0000-0000-000000000002','consumer-forum-basics','Consumer commission basics',
  'An introduction to consumer dispute redressal in India.',
  E'# Consumer commission basics\n\nKeep invoices, correspondence, payment proof, warranties, and a chronology. Forum, territorial jurisdiction, value thresholds, and limitation should be verified against current law and official guidance.\n\nThis lesson is general information.',
  'CONSUMER','en-IN','BASIC',true,now())
ON CONFLICT DO NOTHING;

INSERT INTO knowledge_sources(id,title,source_uri,publisher,jurisdiction,legal_domain,status,version_label,metadata)
VALUES ('40000000-0000-0000-0000-000000000001','India Code',
        'https://www.indiacode.nic.in/','Legislative Department, Government of India','IN','GENERAL','DRAFT','catalogue',
        '{"seed":"catalogue-only","content_ingested":false}')
ON CONFLICT DO NOTHING;
