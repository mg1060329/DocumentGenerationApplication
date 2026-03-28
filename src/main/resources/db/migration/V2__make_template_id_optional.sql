-- ============================================
-- V2__make_template_id_optional.sql
-- Make template_id nullable in generation_jobs table.
-- templateId is now optional for both PDF and EXCEL generation.
-- ============================================

ALTER TABLE generation_jobs
    ALTER COLUMN template_id DROP NOT NULL;