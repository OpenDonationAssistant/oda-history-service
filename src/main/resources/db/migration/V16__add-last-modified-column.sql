-- PostgreSQL >= 11: now() is STABLE, so a NOT NULL DEFAULT is stored in
-- pg_attribute.attmissingval and this ALTER is metadata-only -- no table rewrite,
-- no backfill, no sequential scan to prove NOT NULL. Existing rows read the
-- default lazily, so they carry the migration time without being touched.
--
-- Do not split this into add-column + update + set-default + set-not-null:
-- Flyway runs the migration in a single transaction, so the ACCESS EXCLUSIVE
-- lock from ADD COLUMN is held until commit and the UPDATE would rewrite every
-- row while blocking all reads and writes on history (and, because Flyway runs
-- at application startup, would block pod readiness).
--
-- SET LOCAL bounds that wait and expires at commit; a busy table makes the
-- migration fail fast and retry on next start instead of queueing every
-- reader and writer behind it.
set local lock_timeout = '3s';

alter table history
  add column last_modified timestamp with time zone not null default now();
