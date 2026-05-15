# Project Regeneration Guide

This project can be partly regenerated from `docs/openapi.yml`. The OpenAPI
file is enough to recreate the HTTP API layer, generate clients, or generate a
Spring server stub. It is not enough to recreate the complete working BFF
because the business logic, configuration, i18n data, static data, Docker files,
and security behavior live outside the API contract.

## What the API Spec Can Recreate

- REST paths and HTTP methods
- request and response models
- JWT bearer security declaration
- generated controller interfaces or server stubs
- generated mobile/backend client SDKs
- Swagger/API documentation

## What Must Be Preserved Separately

- `pom.xml`
- `src/main/java/com/emirates/smartbadge/mobilebff/service`
- `src/main/java/com/emirates/smartbadge/mobilebff/client`
- `src/main/java/com/emirates/smartbadge/mobilebff/config`
- `src/main/resources/application.yml`
- `src/main/resources/i18n`
- `src/main/resources/test-data`
- `Dockerfile`
- `docker-compose.yml`
- `.gitlab-ci.yml`
- `.md`
- `docs`
- `scripts`

Do not copy generated or local-only directories:

- `target`
- `logs`
- `.idea`
- `*.iml`

Handle `certs` separately. If it contains private keys or internal certificates,
do not commit it to Git. Store private material in a secret manager, encrypted
vault, or other approved secure storage.

## Generate a Spring Project from the Spec

Install Java 17, Maven, Docker, and OpenAPI Generator CLI on the target laptop.

Generate a Spring Boot WebFlux server stub:

```powershell
openapi-generator-cli generate `
  -i docs/openapi.yml `
  -g spring `
  -o smartbadge-generated `
  --additional-properties=library=spring-boot,reactive=true,useSpringBoot3=true,interfaceOnly=true,basePackage=com.emirates.smartbadge.mobilebff,apiPackage=com.emirates.smartbadge.mobilebff.api,modelPackage=com.emirates.smartbadge.mobilebff.model
```

The generated output will contain API interfaces and model classes. Copy or
recreate the existing services, config, resources, and Docker files listed above
to make the application behave like this repo.

## Generate Client SDKs

Generate a TypeScript client:

```powershell
openapi-generator-cli generate `
  -i docs/openapi.yml `
  -g typescript-fetch `
  -o generated-clients/typescript
```

Generate a Java client:

```powershell
openapi-generator-cli generate `
  -i docs/openapi.yml `
  -g java `
  -o generated-clients/java
```

## Validate the Spec

```powershell
openapi-generator-cli validate -i docs/openapi.yml
```

## Recreate the Current Working Project

For a complete rebuild on another laptop, transfer the source-controlled
project files through a private Git repository or secure archive. Then run:

```powershell
mvn clean package
docker-compose up --build
```

For local profile behavior, this project uses:

- Java 17
- Spring Boot WebFlux
- Azure Entra ID resource server security
- local mock JWT support through the `local` Spring profile
- static fallback data from `src/main/resources/test-data`
- profile localization from `src/main/resources/i18n`

## API Endpoints Covered

- `POST /bff/v1/me`
- `GET /smartbadge/bff/api/v1/leave`
- `POST /smartbadge/bff/api/v1/leave/submit`
- `GET /smartbadge/bff/api/v1/leave/requests`

## Important Limitation

OpenAPI generation creates structure, not behavior. After generation, implement
or transfer the existing service classes to preserve:

- downstream employee and preference service calls
- static data fallback resolution
- manager versus employee profile selection
- localization logic
- rate limiting
- retry, circuit breaker, and bulkhead behavior
- JWT claim extraction
