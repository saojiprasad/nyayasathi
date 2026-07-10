-- Optional: run only after V1. The baseline remains portable when pgvector is not installed.
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_available_extensions WHERE name='vector') THEN
    EXECUTE 'CREATE EXTENSION IF NOT EXISTS vector';
    IF NOT EXISTS (
      SELECT 1 FROM information_schema.columns
       WHERE table_name='knowledge_chunks' AND column_name='embedding_vector'
    ) THEN
      EXECUTE 'ALTER TABLE knowledge_chunks ADD COLUMN embedding_vector vector(1536)';
      EXECUTE 'CREATE INDEX ix_kb_embedding_hnsw ON knowledge_chunks USING hnsw (embedding_vector vector_cosine_ops)';
    END IF;
  ELSE
    RAISE NOTICE 'pgvector is unavailable; retaining portable real[] embedding column';
  END IF;
END $$;
