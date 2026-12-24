-- OPTIONAL: read-only verification, safe on an existing database.
-- The first three counts must be zero; installed objects should all be true.

-- Read-only checks; all three violation counts should be 0.
SELECT 'property_contract_mismatch' AS test, COUNT(*) AS violations
FROM public.property p
WHERE (p.status = 'Rented') IS DISTINCT FROM
      (EXISTS (SELECT 1 FROM public.rental_contract r
               WHERE r.property_id = p.property_id AND r.contract_status = 'Active'))
UNION ALL
SELECT 'active_contract_past_end', COUNT(*)
FROM public.rental_contract WHERE contract_status = 'Active' AND end_date < CURRENT_DATE
UNION ALL
SELECT 'invalid_appointment_slot', COUNT(*)
FROM public.viewing_appointment
WHERE appointment_date_time::time NOT BETWEEN TIME '09:00' AND TIME '18:00'
   OR appointment_date_time IS DISTINCT FROM date_trunc('hour', appointment_date_time);

-- The first query checks data, this one verifies the new database objects.
SELECT 'check' AS kind, conname AS name, convalidated AS enabled
FROM pg_constraint
WHERE conrelid = 'public.viewing_appointment'::regclass AND conname = 'chk_appointment_slot'
UNION ALL
SELECT 'trigger', tgname, tgenabled IN ('O','A')
FROM pg_trigger
WHERE tgname IN ('realestate360_property_state', 'realestate360_contract_state')
  AND tgrelid IN ('public.property'::regclass, 'public.rental_contract'::regclass);


-- Read-only inventory of all public RealEstate360 tables.
-- The query_log count changes as the application executes SQL.
SELECT 'agent' AS table_name, COUNT(*) AS record_count FROM public.agent
UNION ALL SELECT 'branch', COUNT(*) FROM public.branch
UNION ALL SELECT 'building', COUNT(*) FROM public.building
UNION ALL SELECT 'building_manager', COUNT(*) FROM public.building_manager
UNION ALL SELECT 'property', COUNT(*) FROM public.property
UNION ALL SELECT 'property_owner', COUNT(*) FROM public.property_owner
UNION ALL SELECT 'query_log', COUNT(*) FROM public.query_log
UNION ALL SELECT 'rental_contract', COUNT(*) FROM public.rental_contract
UNION ALL SELECT 'tenant', COUNT(*) FROM public.tenant
UNION ALL SELECT 'utility_bill', COUNT(*) FROM public.utility_bill
UNION ALL SELECT 'viewing_appointment', COUNT(*) FROM public.viewing_appointment
ORDER BY table_name;


-- Read-only Phase III verification. Expected 9 rows in object check, all installed = true.
-- Run on the target branch after realestate360_constraints_views_procedures_triggers.sql.
WITH expected_views(name) AS (
    VALUES ('v_available_properties_overview'),
           ('v_active_rental_contracts'),
           ('v_district_portfolio_summary')
), expected_procedures(name, arguments) AS (
    VALUES ('sp_close_rental_contract', 'integer, character varying'),
           ('sp_mark_bill_paid', 'integer')
), expected_triggers(table_name, name) AS (
    VALUES ('property', 'realestate360_property_state'),
           ('rental_contract', 'realestate360_contract_state'),
           ('property', 'trg_check_property_floor'),
           ('viewing_appointment', 'trg_check_appointment_available')
)
SELECT 'view' AS kind, e.name AS name,
       EXISTS (SELECT 1 FROM pg_views v WHERE v.schemaname = 'public' AND v.viewname = e.name) AS installed
FROM expected_views e
UNION ALL
SELECT 'procedure', e.name,
       EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
               WHERE n.nspname = 'public' AND p.proname = e.name AND p.prokind = 'p'
                 AND oidvectortypes(p.proargtypes) = e.arguments)
FROM expected_procedures e
UNION ALL
SELECT 'trigger', e.name,
       EXISTS (SELECT 1 FROM pg_trigger t JOIN pg_class c ON c.oid = t.tgrelid
               JOIN pg_namespace n ON n.oid = c.relnamespace
               WHERE n.nspname = 'public' AND c.relname = e.table_name AND t.tgname = e.name
                 AND NOT t.tgisinternal AND t.tgenabled IN ('O','A'))
FROM expected_triggers e
ORDER BY kind, name;

-- Existing rows that violate the new floor rule. Expected 0.
SELECT COUNT(*) AS invalid_property_floor
FROM public.property p JOIN public.building b ON b.building_id = p.building_id
WHERE p.floor_number <= 0 OR p.floor_number > b.total_floors;

-- Diagnostic: scheduled viewings that now reference a non-available property.
-- A status transition after scheduling is possible; investigate rather than deleting data.
SELECT COUNT(*) AS scheduled_viewing_on_unavailable_property
FROM public.viewing_appointment a JOIN public.property p ON p.property_id = a.property_id
WHERE a.status = 'Scheduled' AND p.status <> 'Available';

-- Referential actions for cascade demonstrations.
SELECT c.conname AS foreign_key,
       c.conrelid::regclass AS child_table,
       c.confrelid::regclass AS parent_table,
       pg_get_constraintdef(c.oid) AS definition
FROM pg_constraint c JOIN pg_namespace n ON n.oid = c.connamespace
WHERE n.nspname = 'public' AND c.contype = 'f'
ORDER BY 2, 1;
