# Database setup (fallback only)

The normal review uses the existing Neon database already configured in the
application. No SQL setup is required. The following instructions are for
recreating the project on a **new, empty PostgreSQL database**, not resetting
the supplied database.

## Recreate in Neon

Create a new empty database in a persistent branch and select that database in
Neon SQL Editor. Run each entire file separately in this order, waiting for
success after each one:

1. [realestate360_schema.sql](realestate360_schema.sql) — 11 tables, primary and
   foreign keys, constraints and indexes.
2. [realestate360_sample_data_160_properties.sql](realestate360_sample_data_160_properties.sql)
   — synthetic İzmir dataset (160 properties).
3. [realestate360_constraints_views_procedures_triggers.sql](realestate360_constraints_views_procedures_triggers.sql)
   — additional integrity rules, 3 views, 2 stored procedures and 4 triggers.
   It combines the two previously verified installation transactions.
4. Optional: [realestate360_verify.sql](realestate360_verify.sql) — read-only
   consistency, counts, object installation, floor and appointment diagnostics,
   and foreign-key checks. The three principal violation counts should be zero
   at the time of the original demonstration; the nine Phase III objects must
   all be installed. Date-dependent checks may change over time because the
   seed is a snapshot from December 2026.

The seed starts with 30 agents, 12 branches, 36 buildings, 24 managers, 160
properties, 75 owners, 150 contracts, 135 tenants, 320 bills and 55 appointments.
The query log starts empty and grows when the application runs.

After creating the database, use Neon Connect to obtain its JDBC connection
details and update `../realestate360/application-local.properties`. Start the
application using either method in the root README. Do not edit the supplied
connection when using the existing database.

The three installation files are intended for an empty database only.
The verification file does not change data. Historical rollback/mutation
test scripts were removed from the final submission; the completed test
results are retained in the report, and Java automated tests are included.
