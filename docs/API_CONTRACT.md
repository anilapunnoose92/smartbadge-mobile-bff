# SmartBadge Mobile BFF API Contract

## POST /bff/v1/me

Returns the mobile-ready SmartBadge profile for the current employee. The BFF calls configured downstream services, selects the employee or manager view, filters configured widgets and quick actions, localizes labels, and returns a normalized response for the mobile app.

### Headers

| Header | Required | Description |
| --- | --- | --- |
| `Authorization: Bearer <jwt>` | Yes outside `local` profile | User JWT. In `local` profile this is optional. |
| `Accept-Language` | No | Supported values are `en` and `ar`. Unsupported values fall back to `en`. |
| `Content-Type: application/json` | No | Request has no body. |

### Request Body

No request body is required.

### Example Request

```bash
curl -X POST http://localhost:8080/bff/v1/me \
  -H "Accept-Language: en"
```

### Success Response

Status: `200 OK`

```json
{
  "error": null,
  "success": true,
  "timestamp": "2026-05-15T15:55:40.123+04:00",
  "data": {
    "viewType": "MANAGER",
    "profile": {
      "name": "Sivaraj Thavamani",
      "staffId": "S4861934",
      "businessCardType": "EMIRATES",
      "image": null,
      "contactNo": "N/A",
      "role": "Senior Software Engineer",
      "grade": "IT.07",
      "departmentId": null,
      "locale": "en",
      "darkMode": true
    },
    "gettingStarted": [
      {
        "widgetId": "2",
        "actionId": "WI_2000",
        "title": "Add Bank Details",
        "subtitle": "Required for payroll setup",
        "displayOrder": "2"
      }
    ],
    "quickActions": [
      {
        "actionId": "QA_1002",
        "title": "Apply Leave",
        "displayOrder": 3
      }
    ],
    "upcomingLeaves": {
      "leaveBalance": 3,
      "staffId": "S4861934",
      "leaves": [
        {
          "referenceId": "LEV-REQ-1778668787173",
          "leaveType": "ANNUAL_LEAVE",
          "leaveStatus": "APPROVED",
          "fromDate": "23/05/2026",
          "toDate": "24/05/2026",
          "reason": "EID Holiday"
        }
      ],
      "leaveMaster": null
    }
  }
}
```

### Response Fields

| Field | Type | Description |
| --- | --- | --- |
| `success` | boolean | Indicates whether the request completed successfully. |
| `error` | object/null | Error details when `success` is `false`. |
| `timestamp` | string | BFF response timestamp. |
| `data.viewType` | string | `EMPLOYEE` or `MANAGER`. Derived from downstream team data. |
| `data.profile` | object | Employee profile summary normalized for mobile. |
| `data.gettingStarted` | array | Widgets filtered by `bff.profile.views.<VIEW>.getting-started-widget-ids`. |
| `data.quickActions` | array | Actions filtered by `bff.profile.views.<VIEW>.quick-action-ids`. |
| `data.upcomingLeaves` | object | Leave summary mapped from ADL `leaveDocumentDto`. |

### Profile Object

| Field | Source | Notes |
| --- | --- | --- |
| `name` | `employee.name` | From ADL employee response. |
| `staffId` | `employee.staffId` | From ADL employee response. |
| `businessCardType` | `employee.businessCardType` | Example: `EMIRATES`. |
| `image` | `employee.image` | `null` when not supplied by ADL. |
| `contactNo` | `employee.contacts[0].value` | Defaults to `N/A` when not supplied by ADL. |
| `role` | `employee.jobTitle` | Defaults to `Engineer` if missing. |
| `grade` | `employee.grade` | Defaults to `G5` if missing. |
| `departmentId` | `employee.department_id` | `null` when not supplied by ADL. |
| `locale` | `Accept-Language` | Normalized to configured locale. |
| `darkMode` | `preference.darkMode` | From preference service. |

### Error Responses

#### Rate Limit Exceeded

Status: `429 Too Many Requests`

```json
{
  "error": {
    "errorCode": "RATE_LIMIT_EXCEEDED",
    "errorMessage": "Too many requests"
  },
  "success": false,
  "data": null
}
```

#### Profile Fallback Failure

Status: `200 OK`

```json
{
  "error": {
    "errorCode": "PROFILE_FALLBACK_ERROR",
    "errorMessage": "Unable to load static profile data"
  },
  "success": false,
  "timestamp": "2026-05-15T15:55:40.123+04:00",
  "data": null
}
```

## Downstream Contracts

### ADL Employee Service

Configured service key: `employee`

Configured URI:

```yaml
bff:
  profile:
    services:
      employee:
        uri: http://localhost:8090/api/v1/adl/user/{staffId}
```

Expected response shape:

```json
{
  "error": null,
  "success": true,
  "data": {
    "staffId": "S4861934",
    "name": "Sivaraj Thavamani",
    "email": "stsivaraj@gmail.coms",
    "title": "MR",
    "jobTitle": "Senior Software Engineer",
    "grade": "IT.07",
    "businessCardType": "EMIRATES",
    "address": [],
    "leaveDocumentDto": {
      "leaveBalance": 3,
      "staffId": "S4861934",
      "leaves": [],
      "leaveMaster": null
    },
    "teamMembers": {
      "staffId": "S4861934",
      "teamMembers": []
    }
  },
  "timestamp": "2026-05-13T10:42:41.2764879Z"
}
```

### Preference Service

Configured service key: `preference`

Configured URI:

```yaml
bff:
  profile:
    services:
      preference:
        uri: http://localhost:8091/api/v1/{staffId}/preferences
```

Expected response shape:

```json
{
  "locale": "en",
  "darkMode": true,
  "gettingStarted": [
    {
      "widgetId": "2",
      "actionId": "WI_2000",
      "title": "Add Bank Details",
      "subtitle": "Required for payroll setup",
      "displayOrder": "2"
    }
  ],
  "quickActions": [
    {
      "actionId": "QA_1002",
      "title": "Apply Leave",
      "displayOrder": 3
    }
  ]
}
```

## Behavior Rules

- `MANAGER` view is selected when `employee.teamMembers.teamMembers` contains more than one member.
- Otherwise, `EMPLOYEE` view is selected.
- Widgets and quick actions are filtered by the selected view config in `application.yml`.
- Labels are localized from `src/main/resources/i18n/profile_<locale>.json`.
- Downstream failures use configured static fallback data.
- Rate limiting is configured under `bff.gateway.rate-limit`.
