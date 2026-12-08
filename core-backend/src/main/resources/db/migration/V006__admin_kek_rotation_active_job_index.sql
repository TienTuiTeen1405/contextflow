-- ContextFlow V6 — V006: Prevent duplicate active CREDENTIAL_KEK_ROTATION jobs (CF-DEC-045).
SET LOCAL search_path TO contextflow, public;

CREATE UNIQUE INDEX one_active_kek_rotation_job
    ON ai_jobs (job_type)
    WHERE job_type = 'CREDENTIAL_KEK_ROTATION'
      AND status IN ('PENDING', 'PROCESSING');
