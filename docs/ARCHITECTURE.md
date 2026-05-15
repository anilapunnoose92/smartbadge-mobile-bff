# SmartBadge Mobile BFF Architecture

## High-Level Architecture

```mermaid
flowchart LR
    mobile[Mobile App / Postman]
    bff[SmartBadge Mobile BFF<br/>Spring Boot WebFlux]
    jwt[Azure Entra ID<br/>JWT Validation]
    yaml[application.yml<br/>Routing, Views, Limits, Fallbacks]
    i18n[i18n JSON Resources<br/>profile_en / profile_ar]
    adl[ADL Employee Service<br/>/api/v1/adl/user/{staffId}]
    pref[Preference Service<br/>/api/v1/{staffId}/preferences]
    fallback[Static Fallback Data<br/>src/main/resources/test-data]

    mobile -->|POST /bff/v1/me| bff
    bff --> jwt
    bff --> yaml
    bff --> i18n
    bff -->|WebClient + Resilience4j| adl
    bff -->|WebClient + Resilience4j| pref
    adl -.timeout/error/local.-> fallback
    pref -.timeout/error/local.-> fallback
    fallback --> bff
    bff -->|Mobile-ready profile response| mobile
```

### High-Level Responsibilities

| Component | Responsibility |
| --- | --- |
| Mobile App | Calls the BFF endpoint and renders the mobile profile view. |
| SmartBadge Mobile BFF | Authenticates requests, applies rate limiting, orchestrates downstream calls, selects view, maps response, localizes labels. |
| Azure Entra ID | Validates JWT outside the `local` Spring profile. |
| `application.yml` | Holds service routes, URI variables, timeout, retry, bulkhead, view fields, widgets, quick actions, and localization config. |
| ADL Employee Service | Provides employee profile, leave document data, and team member data. |
| Preference Service | Provides locale preference, dark mode, getting-started widgets, and quick actions. |
| Static Fallback Data | Supports local demos and degraded behavior when downstream calls fail. |
| i18n Resources | Provide localized labels for widgets and quick actions. |

## Low-Level Architecture

```mermaid
flowchart TD
    request[POST /bff/v1/me]

    subgraph gateway[Gateway Layer]
        rate[GatewayRateLimitFilter<br/>bff.gateway.rate-limit]
        security[SecurityConfig<br/>local permitAll / JWT resource server]
    end

    subgraph controller[Controller Layer]
        profileController[ProfileController]
    end

    subgraph service[Service Layer]
        profileService[ProfileService]
        envelope[EnvelopeFactory]
        localization[ProfileLocalizationService]
    end

    subgraph config[Configuration Binding]
        gatewayProps[GatewayProperties]
        profileProps[BffProfileProperties]
        webClientConfig[WebClientConfig]
    end

    subgraph client[Client Layer]
        downstream[DownstreamClient]
        webclient[WebClient]
        retry[RetryOperator]
        circuit[CircuitBreakerOperator]
        bulkhead[BulkheadOperator]
    end

    subgraph resources[Resources]
        yaml[application.yml]
        profileEn[i18n/profile_en.json]
        profileAr[i18n/profile_ar.json]
        employeeMock[test-data/employee.json]
        prefMock[test-data/preference.json]
    end

    subgraph downstreamServices[Downstream Services]
        employeeSvc[Employee / ADL Service]
        prefSvc[Preference Service]
    end

    response[Envelope Response<br/>success/error/data/timestamp]

    request --> rate
    rate --> security
    security --> profileController
    profileController --> profileService

    yaml --> gatewayProps
    yaml --> profileProps
    webClientConfig --> downstream
    profileProps --> profileService
    profileProps --> downstream
    profileProps --> localization
    gatewayProps --> rate

    profileService --> downstream
    downstream --> bulkhead
    bulkhead --> circuit
    circuit --> retry
    retry --> webclient
    webclient --> employeeSvc
    webclient --> prefSvc

    employeeSvc -.failure/local blank URI.-> employeeMock
    prefSvc -.failure/local blank URI.-> prefMock
    employeeMock --> downstream
    prefMock --> downstream

    profileEn --> localization
    profileAr --> localization

    downstream --> profileService
    localization --> profileService
    profileService --> envelope
    envelope --> response
```

## Runtime Flow For `/bff/v1/me`

```mermaid
sequenceDiagram
    participant Client as Mobile App
    participant Rate as GatewayRateLimitFilter
    participant Sec as SecurityConfig
    participant Ctrl as ProfileController
    participant Svc as ProfileService
    participant Dn as DownstreamClient
    participant ADL as ADL Employee Service
    participant Pref as Preference Service
    participant I18n as ProfileLocalizationService

    Client->>Rate: POST /bff/v1/me
    Rate->>Rate: Consume token by JWT oid/sub or IP
    alt Rate limit exceeded
        Rate-->>Client: 429 RATE_LIMIT_EXCEEDED
    else Allowed
        Rate->>Sec: Continue filter chain
        Sec->>Ctrl: Authenticated request or local profile
        Ctrl->>Svc: getCurrentUserProfile(Accept-Language)
        Svc->>Svc: Resolve JWT context and locale
        par Independent downstream calls
            Svc->>Dn: get("employee", context)
            Dn->>ADL: GET /api/v1/adl/user/{staffId}
        and
            Svc->>Dn: get("preference", context)
            Dn->>Pref: GET /api/v1/{staffId}/preferences
        end
        Dn-->>Svc: Employee + preference JSON or static fallback
        Svc->>Svc: Select MANAGER if teamMembers.teamMembers size > 1
        Svc->>Svc: Filter widgets/actions from selected YAML view
        Svc->>I18n: Localize labels by actionId/widgetId
        I18n-->>Svc: Localized items
        Svc-->>Ctrl: Envelope success response
        Ctrl-->>Client: 200 OK
    end
```

## Key Implementation Classes

| Class | Layer | Responsibility |
| --- | --- | --- |
| `ProfileController` | Controller | Exposes `POST /bff/v1/me`. |
| `ProfileService` | Service | Orchestrates downstream calls, selects view, filters widgets/actions, builds mobile response. |
| `DownstreamClient` | Client | Generic WebClient wrapper using configured URI, timeout, retry, circuit breaker, bulkhead, and fallback data. |
| `GatewayRateLimitFilter` | Gateway | Applies request rate limiting before controller work begins. |
| `ProfileLocalizationService` | Service | Resolves locale and overlays localized widget/action labels. |
| `BffProfileProperties` | Config | Binds `bff.profile` services, views, localization, and fallback config. |
| `GatewayProperties` | Config | Binds `bff.gateway.rate-limit`. |
| `SecurityConfig` | Security | Permits all in `local`; validates JWT outside local profile. |
| `EnvelopeFactory` | Service | Standardizes success and failure envelopes. |

## Configuration-Driven Behavior

| Concern | Config Path |
| --- | --- |
| Rate limit | `bff.gateway.rate-limit` |
| Downstream routing | `bff.profile.services.*.uri` |
| URI variables | `bff.profile.services.*.uri-variables` |
| Static fallback | `bff.profile.services.*.static-data-path` |
| Timeout | `bff.profile.services.*.timeout` |
| Retry | `bff.profile.services.*.retry-instance` and `resilience4j.retry.instances` |
| Bulkhead | `bff.profile.services.*.bulkhead-instance` and `resilience4j.bulkhead.instances` |
| View priority | `bff.profile.view-priority` |
| Widgets | `bff.profile.views.<VIEW>.getting-started-widget-ids` |
| Quick actions | `bff.profile.views.<VIEW>.quick-action-ids` |
| Localization | `bff.profile.localization` |

