# Supply Chain Command Center or Solvana Pharma
An academic project from the Advanced Programing module at Efrei

UML spec : https://github.com/Copni/Supply-Chain-Command-Center-UML-spec

## Run locally

Use Java 21 or later. Set `SPRING_DATASOURCE_USERNAME` and
`SPRING_DATASOURCE_PASSWORD` in the environment where you run Spring Boot
(for IntelliJ, use the application's run configuration). The default JDBC URL
points to the project's Aiven PostgreSQL database and requires SSL. Set
`SPRING_DATASOURCE_URL` to use a different database.

Run `mvn spring-boot:run` to start the application. Flyway applies the SQL
migrations in `src/main/resources/db/migration` before Hibernate validates
the mappings. Run `mvn test` to exercise the migrations and JPA mappings on
an in-memory H2 database in PostgreSQL mode.

## Database migrations

`V1` describes the original schema. `V2` assigns each stock row to one
batch, with a unique row per site and batch. It also adds regions, stock
movements, and order and shipment lines.

For a fresh PostgreSQL schema, both versions run on startup. If an existing
schema has tables and no Flyway history, compare it with `V1` on a copy
before explicitly baselining that schema at version `1`. Then run `V2` on
the copy before applying it to the shared database. The upgrade retains stock
IDs and quantities. It requires exactly one matching batch per legacy stock
row because the previous schema did not record quantities per batch. Resolve
any ambiguous allocations before migrating. Fill in region assignments and
order or shipment details from verified records where they are known.

To run the application integration tests against an isolated, empty PostgreSQL
schema, set `SOLVANA_TEST_JDBC_URL`, `SOLVANA_TEST_DB_USER` and
`SOLVANA_TEST_DB_PASSWORD` for that database, then run
`mvn -Dtest=SolvanaPharmaApplicationTests test`.

## S3 test data

`S3DemoData.create()` builds a fresh set of fictional users, sites, batch
stocks, orders, shipments and stock movements. Its fixed clock keeps
near-expiry and delivery dates reproducible. It includes a delivered batch
with zero remaining at the receiving hospital and a planned shipment with
reserved refrigerated stock.

`mockReads` returns a Mockito repository with `findAll` and `findById`
backed by the fixture. Use `stubReads` to configure the same reads on an
existing typed repository mock. Create a fresh fixture in each test so
changes to domain objects stay local to that test.

Run `mvn -Dtest=S3DemoDataTests test` to run the fixture tests with plain
JUnit and Mockito. They run without a Spring application context or a
database connection. The default `mvn test` also runs the S2 migration
checks on in-memory H2.

## S4 authentication and access

Run `mvn -Dtest=AccessIntegrationTests test` to verify sign-in, session
rotation, logout, CSRF, account status, and access by site, region and
supplier. The tests use H2 in memory and load fictional accounts from the
test classpath.

To try the same accounts in a browser using a fresh in-memory H2 database,
run this PowerShell command from the project root:

```powershell
mvn spring-boot:test-run '-Dspring-boot.run.arguments=--spring.datasource.url=jdbc:h2:mem:solvana-s4-demo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1 --spring.datasource.username=sa --spring.datasource.password= --spring.flyway.url=jdbc:h2:mem:solvana-s4-demo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1 --spring.flyway.user=sa --spring.flyway.password= --spring.flyway.locations=classpath:db/migration,classpath:demo/s4'
```

Open `http://localhost:8080/login`. Sign in with
`pharmacy.north@scc.example`, `planner.north@scc.example` or
`admin@scc.example` and the fictional password `SccDemo-Only42!`.
The browser opens `/api/me` with the account role and scope IDs. The same
password is rejected for `inactive@scc.example` or `pending@scc.example`.
Open `/logout` and confirm to end the session.

Regular application startup loads accounts from the configured database.
Accounts need a BCrypt password hash, an active status and any assignment
required by their role. Use Spring Security roles for operation permissions
and `AccountAccess` in business services for access to a specific record.
