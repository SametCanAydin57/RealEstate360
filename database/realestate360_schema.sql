-- RealEstate360 | 1. Baseline PostgreSQL schema (11 tables, keys, constraints and indexes).
-- EMPTY DATABASE ONLY: never run against production or an existing populated DB.
BEGIN;
SET LOCAL search_path = public, pg_catalog;

CREATE TABLE public."agent" (
    "agent_id" serial NOT NULL,
    "branch_id" integer NOT NULL,
    "first_name" character varying(50) NOT NULL,
    "last_name" character varying(50) NOT NULL,
    "email" character varying(100) NOT NULL,
    "phone_number" character varying(20) NOT NULL,
    "role" character varying(20) NOT NULL,
    "hire_date" date DEFAULT CURRENT_DATE NOT NULL
);

CREATE TABLE public."branch" (
    "branch_id" serial NOT NULL,
    "branch_name" character varying(100) NOT NULL,
    "city" character varying(50) NOT NULL,
    "district" character varying(50) NOT NULL,
    "address" text NOT NULL,
    "phone_number" character varying(20) NOT NULL,
    "email" character varying(100) NOT NULL
);

CREATE TABLE public."building" (
    "building_id" serial NOT NULL,
    "branch_id" integer NOT NULL,
    "manager_id" integer,
    "building_name" character varying(100) NOT NULL,
    "address" text NOT NULL,
    "city" character varying(50) NOT NULL,
    "district" character varying(50) NOT NULL,
    "total_floors" integer NOT NULL,
    "monthly_dues_amount" numeric(10,2) DEFAULT 0
);

CREATE TABLE public."building_manager" (
    "manager_id" serial NOT NULL,
    "first_name" character varying(50) NOT NULL,
    "last_name" character varying(50) NOT NULL,
    "phone_number" character varying(20) NOT NULL,
    "email" character varying(100),
    "notes" text
);

CREATE TABLE public."property" (
    "property_id" serial NOT NULL,
    "building_id" integer NOT NULL,
    "owner_id" integer NOT NULL,
    "door_number" character varying(10) NOT NULL,
    "floor_number" integer NOT NULL,
    "room_count" character varying(10) NOT NULL,
    "square_meters" integer NOT NULL,
    "monthly_rent" numeric(10,2) NOT NULL,
    "deposit_amount" numeric(10,2) NOT NULL,
    "status" character varying(20) DEFAULT 'Available'::character varying NOT NULL
);

CREATE TABLE public."property_owner" (
    "owner_id" serial NOT NULL,
    "first_name" character varying(50) NOT NULL,
    "last_name" character varying(50) NOT NULL,
    "national_id" character varying(11) NOT NULL,
    "phone_number" character varying(20) NOT NULL,
    "email" character varying(100),
    "address" text
);

CREATE TABLE public."query_log" (
    "log_id" serial NOT NULL,
    "executed_query" text NOT NULL,
    "execution_timestamp" timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE TABLE public."rental_contract" (
    "contract_id" serial NOT NULL,
    "property_id" integer NOT NULL,
    "tenant_id" integer NOT NULL,
    "owner_id" integer NOT NULL,
    "agent_id" integer NOT NULL,
    "start_date" date NOT NULL,
    "end_date" date NOT NULL,
    "monthly_rent_amount" numeric(10,2) NOT NULL,
    "deposit_paid" numeric(10,2) NOT NULL,
    "contract_status" character varying(20) DEFAULT 'Active'::character varying NOT NULL
);

CREATE TABLE public."tenant" (
    "tenant_id" serial NOT NULL,
    "first_name" character varying(50) NOT NULL,
    "last_name" character varying(50) NOT NULL,
    "national_id" character varying(11) NOT NULL,
    "phone_number" character varying(20) NOT NULL,
    "email" character varying(100),
    "preferred_district" character varying(50),
    "max_budget" numeric(10,2)
);

CREATE TABLE public."utility_bill" (
    "bill_id" serial NOT NULL,
    "property_id" integer NOT NULL,
    "bill_type" character varying(20) NOT NULL,
    "amount" numeric(10,2) NOT NULL,
    "due_date" date NOT NULL,
    "payment_status" character varying(20) DEFAULT 'Unpaid'::character varying NOT NULL
);

CREATE TABLE public."viewing_appointment" (
    "appointment_id" serial NOT NULL,
    "agent_id" integer NOT NULL,
    "tenant_id" integer NOT NULL,
    "property_id" integer NOT NULL,
    "appointment_date_time" timestamp without time zone NOT NULL,
    "status" character varying(20) DEFAULT 'Scheduled'::character varying NOT NULL,
    "feedback_notes" text
);

ALTER TABLE public."agent" ADD CONSTRAINT "agent_pkey" PRIMARY KEY (agent_id);
ALTER TABLE public."branch" ADD CONSTRAINT "branch_pkey" PRIMARY KEY (branch_id);
ALTER TABLE public."building_manager" ADD CONSTRAINT "building_manager_pkey" PRIMARY KEY (manager_id);
ALTER TABLE public."building" ADD CONSTRAINT "building_pkey" PRIMARY KEY (building_id);
ALTER TABLE public."property_owner" ADD CONSTRAINT "property_owner_pkey" PRIMARY KEY (owner_id);
ALTER TABLE public."property" ADD CONSTRAINT "property_pkey" PRIMARY KEY (property_id);
ALTER TABLE public."query_log" ADD CONSTRAINT "query_log_pkey" PRIMARY KEY (log_id);
ALTER TABLE public."rental_contract" ADD CONSTRAINT "rental_contract_pkey" PRIMARY KEY (contract_id);
ALTER TABLE public."tenant" ADD CONSTRAINT "tenant_pkey" PRIMARY KEY (tenant_id);
ALTER TABLE public."utility_bill" ADD CONSTRAINT "utility_bill_pkey" PRIMARY KEY (bill_id);
ALTER TABLE public."viewing_appointment" ADD CONSTRAINT "viewing_appointment_pkey" PRIMARY KEY (appointment_id);

ALTER TABLE public."agent" ADD CONSTRAINT "agent_email_key" UNIQUE (email);
ALTER TABLE public."branch" ADD CONSTRAINT "branch_email_key" UNIQUE (email);
ALTER TABLE public."property_owner" ADD CONSTRAINT "property_owner_national_id_key" UNIQUE (national_id);
ALTER TABLE public."tenant" ADD CONSTRAINT "tenant_national_id_key" UNIQUE (national_id);
ALTER TABLE public."property" ADD CONSTRAINT "uq_property_id_owner" UNIQUE (property_id, owner_id);

ALTER TABLE public."agent" ADD CONSTRAINT "agent_role_check" CHECK (((role)::text = ANY ((ARRAY['Manager'::character varying, 'Agent'::character varying, 'Consultant'::character varying])::text[])));
ALTER TABLE public."building" ADD CONSTRAINT "building_monthly_dues_amount_check" CHECK ((monthly_dues_amount >= (0)::numeric));
ALTER TABLE public."building" ADD CONSTRAINT "building_total_floors_check" CHECK ((total_floors > 0));
ALTER TABLE public."rental_contract" ADD CONSTRAINT "chk_contract_dates" CHECK ((end_date > start_date));
ALTER TABLE public."property_owner" ADD CONSTRAINT "chk_owner_national_id_digits" CHECK (((national_id)::text ~ '^[0-9]{11}$'::text));
ALTER TABLE public."tenant" ADD CONSTRAINT "chk_tenant_national_id_digits" CHECK (((national_id)::text ~ '^[0-9]{11}$'::text));
ALTER TABLE public."property" ADD CONSTRAINT "property_deposit_amount_check" CHECK ((deposit_amount >= (0)::numeric));
ALTER TABLE public."property" ADD CONSTRAINT "property_monthly_rent_check" CHECK ((monthly_rent > (0)::numeric));
ALTER TABLE public."property" ADD CONSTRAINT "property_square_meters_check" CHECK ((square_meters > 0));
ALTER TABLE public."property" ADD CONSTRAINT "property_status_check" CHECK (((status)::text = ANY ((ARRAY['Available'::character varying, 'Rented'::character varying, 'Maintenance'::character varying])::text[])));
ALTER TABLE public."rental_contract" ADD CONSTRAINT "rental_contract_contract_status_check" CHECK (((contract_status)::text = ANY ((ARRAY['Active'::character varying, 'Expired'::character varying, 'Terminated'::character varying])::text[])));
ALTER TABLE public."rental_contract" ADD CONSTRAINT "rental_contract_deposit_paid_check" CHECK ((deposit_paid >= (0)::numeric));
ALTER TABLE public."rental_contract" ADD CONSTRAINT "rental_contract_monthly_rent_amount_check" CHECK ((monthly_rent_amount > (0)::numeric));
ALTER TABLE public."tenant" ADD CONSTRAINT "tenant_max_budget_check" CHECK ((max_budget > (0)::numeric));
ALTER TABLE public."utility_bill" ADD CONSTRAINT "utility_bill_amount_check" CHECK ((amount > (0)::numeric));
ALTER TABLE public."utility_bill" ADD CONSTRAINT "utility_bill_bill_type_check" CHECK (((bill_type)::text = ANY ((ARRAY['Dues'::character varying, 'Electricity'::character varying, 'Water'::character varying, 'Gas'::character varying])::text[])));
ALTER TABLE public."utility_bill" ADD CONSTRAINT "utility_bill_payment_status_check" CHECK (((payment_status)::text = ANY ((ARRAY['Paid'::character varying, 'Unpaid'::character varying])::text[])));
ALTER TABLE public."viewing_appointment" ADD CONSTRAINT "viewing_appointment_status_check" CHECK (((status)::text = ANY ((ARRAY['Scheduled'::character varying, 'Completed'::character varying, 'Cancelled'::character varying])::text[])));

ALTER TABLE public."agent" ADD CONSTRAINT "agent_branch_id_fkey" FOREIGN KEY (branch_id) REFERENCES branch(branch_id) ON DELETE RESTRICT;
ALTER TABLE public."building" ADD CONSTRAINT "building_branch_id_fkey" FOREIGN KEY (branch_id) REFERENCES branch(branch_id) ON DELETE RESTRICT;
ALTER TABLE public."building" ADD CONSTRAINT "building_manager_id_fkey" FOREIGN KEY (manager_id) REFERENCES building_manager(manager_id) ON DELETE SET NULL;
ALTER TABLE public."rental_contract" ADD CONSTRAINT "fk_contract_property_owner_match" FOREIGN KEY (property_id, owner_id) REFERENCES property(property_id, owner_id) ON DELETE RESTRICT;
ALTER TABLE public."property" ADD CONSTRAINT "property_building_id_fkey" FOREIGN KEY (building_id) REFERENCES building(building_id) ON DELETE CASCADE;
ALTER TABLE public."property" ADD CONSTRAINT "property_owner_id_fkey" FOREIGN KEY (owner_id) REFERENCES property_owner(owner_id) ON DELETE RESTRICT;
ALTER TABLE public."rental_contract" ADD CONSTRAINT "rental_contract_agent_id_fkey" FOREIGN KEY (agent_id) REFERENCES agent(agent_id) ON DELETE RESTRICT;
ALTER TABLE public."rental_contract" ADD CONSTRAINT "rental_contract_owner_id_fkey" FOREIGN KEY (owner_id) REFERENCES property_owner(owner_id) ON DELETE RESTRICT;
ALTER TABLE public."rental_contract" ADD CONSTRAINT "rental_contract_property_id_fkey" FOREIGN KEY (property_id) REFERENCES property(property_id) ON DELETE RESTRICT;
ALTER TABLE public."rental_contract" ADD CONSTRAINT "rental_contract_tenant_id_fkey" FOREIGN KEY (tenant_id) REFERENCES tenant(tenant_id) ON DELETE RESTRICT;
ALTER TABLE public."utility_bill" ADD CONSTRAINT "utility_bill_property_id_fkey" FOREIGN KEY (property_id) REFERENCES property(property_id) ON DELETE CASCADE;
ALTER TABLE public."viewing_appointment" ADD CONSTRAINT "viewing_appointment_agent_id_fkey" FOREIGN KEY (agent_id) REFERENCES agent(agent_id) ON DELETE CASCADE;
ALTER TABLE public."viewing_appointment" ADD CONSTRAINT "viewing_appointment_property_id_fkey" FOREIGN KEY (property_id) REFERENCES property(property_id) ON DELETE CASCADE;
ALTER TABLE public."viewing_appointment" ADD CONSTRAINT "viewing_appointment_tenant_id_fkey" FOREIGN KEY (tenant_id) REFERENCES tenant(tenant_id) ON DELETE CASCADE;

CREATE UNIQUE INDEX uq_agent_email_lower ON public.agent USING btree (lower(TRIM(BOTH FROM email)));
CREATE UNIQUE INDEX uq_agent_phone ON public.agent USING btree (TRIM(BOTH FROM phone_number));
CREATE UNIQUE INDEX uq_branch_email_lower ON public.branch USING btree (lower(TRIM(BOTH FROM email)));
CREATE UNIQUE INDEX uq_branch_name_lower ON public.branch USING btree (lower(TRIM(BOTH FROM branch_name)));
CREATE UNIQUE INDEX uq_branch_phone ON public.branch USING btree (TRIM(BOTH FROM phone_number));
CREATE UNIQUE INDEX uq_building_name_district ON public.building USING btree (lower(TRIM(BOTH FROM building_name)), lower(TRIM(BOTH FROM district)));
CREATE UNIQUE INDEX uq_manager_email_lower ON public.building_manager USING btree (lower(TRIM(BOTH FROM email))) WHERE (email IS NOT NULL);
CREATE UNIQUE INDEX uq_manager_phone ON public.building_manager USING btree (TRIM(BOTH FROM phone_number));
CREATE UNIQUE INDEX uq_owner_email_lower ON public.property_owner USING btree (lower(TRIM(BOTH FROM email))) WHERE (email IS NOT NULL);
CREATE UNIQUE INDEX uq_owner_phone ON public.property_owner USING btree (TRIM(BOTH FROM phone_number));
CREATE UNIQUE INDEX uq_property_building_door ON public.property USING btree (building_id, lower(TRIM(BOTH FROM door_number)));
CREATE UNIQUE INDEX uq_rental_contract_one_active ON public.rental_contract USING btree (property_id) WHERE ((contract_status)::text = 'Active'::text);
CREATE UNIQUE INDEX uq_tenant_email_lower ON public.tenant USING btree (lower(TRIM(BOTH FROM email))) WHERE (email IS NOT NULL);
CREATE UNIQUE INDEX uq_tenant_phone ON public.tenant USING btree (TRIM(BOTH FROM phone_number));
CREATE UNIQUE INDEX uq_va_agent_hour ON public.viewing_appointment USING btree (agent_id, date_trunc('hour'::text, appointment_date_time)) WHERE ((status)::text <> 'Cancelled'::text);
CREATE UNIQUE INDEX uq_va_property_hour ON public.viewing_appointment USING btree (property_id, date_trunc('hour'::text, appointment_date_time)) WHERE ((status)::text <> 'Cancelled'::text);
CREATE UNIQUE INDEX uq_va_tenant_hour ON public.viewing_appointment USING btree (tenant_id, date_trunc('hour'::text, appointment_date_time)) WHERE ((status)::text <> 'Cancelled'::text);

COMMIT;
