-- RealEstate360 | 3. Install integrity rules, views, procedures and triggers.
-- Run only after the schema and synthetic data scripts on a new, empty database.
-- Two verified transactions follow; execute the entire file.

-- Part A: appointment-slot check and deferred property/contract state checks.
-- No seed/reset/delete. All DDL is atomic. This migration targets public schema.
BEGIN;
SET LOCAL lock_timeout = '10s';
SET LOCAL search_path = public, pg_catalog;
LOCK TABLE public.property, public.rental_contract, public.viewing_appointment
    IN SHARE ROW EXCLUSIVE MODE;

-- Abort instead of silently correcting existing data.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM public.property p
        WHERE (p.status = 'Rented') IS DISTINCT FROM
              (EXISTS (SELECT 1 FROM public.rental_contract r
                       WHERE r.property_id = p.property_id AND r.contract_status = 'Active'))
    ) THEN
        RAISE EXCEPTION 'Property/contract state mismatch; migration cancelled.';
    END IF;
END;
$$;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conrelid = 'public.viewing_appointment'::regclass
          AND conname = 'chk_appointment_slot'
    ) THEN
        ALTER TABLE public.viewing_appointment ADD CONSTRAINT chk_appointment_slot CHECK (
            appointment_date_time::time BETWEEN TIME '09:00' AND TIME '18:00'
            AND appointment_date_time = date_trunc('hour', appointment_date_time)
        );
    END IF;
END;
$$;

-- Check the final transaction state, not the intermediate state between two SQL updates.
CREATE OR REPLACE FUNCTION public.realestate360_assert_property_state(p_id integer)
RETURNS void
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
DECLARE
    actual_status text;
    has_active boolean;
BEGIN
    -- Serialize validation with application operations on this apartment.
    SELECT status INTO actual_status
    FROM public.property WHERE property_id = p_id FOR NO KEY UPDATE;
    IF NOT FOUND THEN
        RETURN; -- Deleted property: existing foreign keys protect its contracts.
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.rental_contract
        WHERE property_id = p_id AND contract_status = 'Active'
    ) INTO has_active;

    IF (actual_status = 'Rented') IS DISTINCT FROM has_active THEN
        RAISE EXCEPTION 'Property %: rental status does not match active contracts.', p_id
            USING ERRCODE = '23514', CONSTRAINT = 'chk_rental_property_state';
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.realestate360_check_property_state()
RETURNS trigger
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        PERFORM public.realestate360_assert_property_state(OLD.property_id);
    ELSIF TG_OP = 'INSERT' THEN
        PERFORM public.realestate360_assert_property_state(NEW.property_id);
    ELSE
        PERFORM public.realestate360_assert_property_state(NEW.property_id);
        IF OLD.property_id IS DISTINCT FROM NEW.property_id THEN
            PERFORM public.realestate360_assert_property_state(OLD.property_id);
        END IF;
    END IF;
    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS realestate360_property_state ON public.property;
CREATE CONSTRAINT TRIGGER realestate360_property_state
AFTER INSERT OR UPDATE OR DELETE ON public.property
DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW EXECUTE FUNCTION public.realestate360_check_property_state();

DROP TRIGGER IF EXISTS realestate360_contract_state ON public.rental_contract;
CREATE CONSTRAINT TRIGGER realestate360_contract_state
AFTER INSERT OR UPDATE OR DELETE ON public.rental_contract
DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW EXECUTE FUNCTION public.realestate360_check_property_state();

COMMIT;


-- RealEstate360: Phase III database objects.
-- Prerequisite: schema, seed data and Part A above.
-- Test on a disposable/development branch first. No seed, reset, delete, or data update.
-- Existing views/procedures/triggers with these names are replaced atomically.
BEGIN;
SET LOCAL lock_timeout = '10s';
SET LOCAL search_path = public, pg_catalog;

-- 2. Views
CREATE OR REPLACE VIEW v_available_properties_overview AS
SELECT
    p.property_id,
    b.building_name,
    b.district,
    b.city,
    p.door_number,
    p.floor_number,
    p.room_count,
    p.square_meters,
    p.monthly_rent,
    p.deposit_amount,
    b.monthly_dues_amount,
    o.first_name || ' ' || o.last_name AS owner_name,
    o.phone_number AS owner_phone
FROM property p
JOIN building b ON p.building_id = b.building_id
JOIN property_owner o ON p.owner_id = o.owner_id
WHERE p.status = 'Available';

CREATE OR REPLACE VIEW v_active_rental_contracts AS
SELECT
    rc.contract_id,
    p.property_id,
    b.building_name,
    b.district,
    p.door_number,
    t.first_name || ' ' || t.last_name AS tenant_name,
    o.first_name || ' ' || o.last_name AS owner_name,
    a.first_name || ' ' || a.last_name AS agent_name,
    rc.start_date,
    rc.end_date,
    rc.monthly_rent_amount,
    rc.deposit_paid,
    (rc.end_date - CURRENT_DATE) AS days_remaining
FROM rental_contract rc
JOIN property p ON rc.property_id = p.property_id
JOIN building b ON p.building_id = b.building_id
JOIN tenant t ON rc.tenant_id = t.tenant_id
JOIN property_owner o ON rc.owner_id = o.owner_id
JOIN agent a ON rc.agent_id = a.agent_id
WHERE rc.contract_status = 'Active';

CREATE OR REPLACE VIEW v_district_portfolio_summary AS
SELECT
    b.district,
    COUNT(p.property_id) AS total_properties,
    COUNT(p.property_id) FILTER (WHERE p.status = 'Available') AS available_properties,
    COUNT(p.property_id) FILTER (WHERE p.status = 'Rented') AS rented_properties,
    COUNT(p.property_id) FILTER (WHERE p.status = 'Maintenance') AS maintenance_properties,
    ROUND(AVG(p.monthly_rent), 2) AS avg_rent,
    MIN(p.monthly_rent) AS min_rent,
    MAX(p.monthly_rent) AS max_rent,
    ROUND(AVG(p.monthly_rent / NULLIF(p.square_meters, 0)), 2) AS avg_rent_per_sqm
FROM building b
LEFT JOIN property p ON b.building_id = p.building_id
GROUP BY b.district;

-- 3. Stored Procedures
CREATE OR REPLACE PROCEDURE sp_close_rental_contract(
    p_contract_id INT,
    p_new_status VARCHAR
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_property_id INT;
    v_current_status VARCHAR;
BEGIN
    IF p_new_status NOT IN ('Expired', 'Terminated') THEN
        RAISE EXCEPTION 'Invalid status: %. Only Expired or Terminated is allowed.', p_new_status;
    END IF;

    SELECT property_id, contract_status
    INTO v_property_id, v_current_status
    FROM rental_contract
    WHERE contract_id = p_contract_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Contract not found (contract_id = %).', p_contract_id;
    END IF;

    IF v_current_status <> 'Active' THEN
        RAISE EXCEPTION 'Only Active contracts can be closed (current status: %).', v_current_status;
    END IF;

    UPDATE rental_contract
    SET contract_status = p_new_status
    WHERE contract_id = p_contract_id;

    UPDATE property
    SET status = 'Available'
    WHERE property_id = v_property_id;
END;
$$;

CREATE OR REPLACE PROCEDURE sp_mark_bill_paid(
    p_bill_id INT
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_status VARCHAR;
BEGIN
    SELECT payment_status
    INTO v_status
    FROM utility_bill
    WHERE bill_id = p_bill_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Utility bill not found (bill_id = %).', p_bill_id;
    END IF;

    IF v_status = 'Paid' THEN
        RAISE NOTICE 'Utility bill is already paid (bill_id = %).', p_bill_id;
        RETURN;
    END IF;

    UPDATE utility_bill
    SET payment_status = 'Paid'
    WHERE bill_id = p_bill_id;
END;
$$;

-- Additional Phase III business-rule triggers
CREATE OR REPLACE FUNCTION fn_check_property_floor()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_total_floors INT;
BEGIN
    SELECT total_floors
    INTO v_total_floors
    FROM building
    WHERE building_id = NEW.building_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Building not found (building_id = %).', NEW.building_id;
    END IF;

    IF NEW.floor_number <= 0 OR NEW.floor_number > v_total_floors THEN
        RAISE EXCEPTION 'Invalid floor number (%). This building only has floors 1 to %.',
            NEW.floor_number, v_total_floors;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_check_property_floor ON property;
CREATE TRIGGER trg_check_property_floor
BEFORE INSERT OR UPDATE OF floor_number, building_id ON property
FOR EACH ROW
EXECUTE FUNCTION fn_check_property_floor();

CREATE OR REPLACE FUNCTION fn_check_appointment_available()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_status VARCHAR;
BEGIN
    IF NEW.status = 'Scheduled' THEN
        SELECT status
        INTO v_status
        FROM property
        WHERE property_id = NEW.property_id;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Property not found (property_id = %).', NEW.property_id;
        END IF;

        IF v_status <> 'Available' THEN
            RAISE EXCEPTION 'Scheduled appointments can only be created for Available properties (current status: %).',
                v_status;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_check_appointment_available ON viewing_appointment;
CREATE TRIGGER trg_check_appointment_available
BEFORE INSERT OR UPDATE OF status, property_id ON viewing_appointment
FOR EACH ROW
EXECUTE FUNCTION fn_check_appointment_available();

COMMIT;
