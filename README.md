# Supply Chain Command Center or Solvana Pharma
An academic project from the Advanced Programing module at Efrei

UML spec : https://github.com/Copni/Supply-Chain-Command-Center-UML-spec

## Run locally

Use Java 21 or later. Set `SPRING_DATASOURCE_USERNAME` and
`SPRING_DATASOURCE_PASSWORD` in the environment where you run Spring Boot
(for IntelliJ, use the application's run configuration). The default JDBC URL
points to the project's Aiven PostgreSQL database and requires SSL. Set
`SPRING_DATASOURCE_URL` to use a different database.

Run `mvn spring-boot:run` to start the application. Run `mvn test` to check
startup against an in-memory H2 database.
