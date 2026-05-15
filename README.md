# SmartBadge Mobile BFF

Spring Boot WebFlux Maven project regenerated from `docs/openapi.yml` plus the preservation list in `docs/project-regeneration.md`.

## Tech Stack

- Java 17
- Spring Boot 3 WebFlux
- Azure Entra ID JWT resource server security
- Local profile with mock/open access for quick testing
- Static fallback data from `src/main/resources/test-data`
- i18n placeholder files in `src/main/resources/i18n`
- Resilience4j dependencies/config for retry, circuit breaker and bulkhead

## Run Locally

```bash
mvn clean package
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

## Docker

```bash
docker-compose up --build
```

## Test APIs

```bash
curl -X POST http://localhost:8080/bff/v1/me
curl http://localhost:8080/smartbadge/bff/api/v1/leave
curl -X POST http://localhost:8080/smartbadge/bff/api/v1/leave/submit \
  -H "Content-Type: application/json" \
  -d '{"leaveId":"AL","fromDate":"2026-02-10","toDate":"2026-02-14","noOfDays":"5","reason":"Annual vacation","managerStaffId":"MGR10234"}'
curl http://localhost:8080/smartbadge/bff/api/v1/leave/requests
```

Swagger UI: `http://localhost:8080/swagger-ui.html`

## Notes

This is a working starter BFF with fallback/static behavior. Replace the placeholder client/service logic with actual downstream employee/preference service integrations and Azure tenant configuration for production.
