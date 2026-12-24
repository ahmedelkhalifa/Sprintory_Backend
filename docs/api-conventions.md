# API conventions

These rules are the same for every endpoint. Read this page once, and the [endpoint reference](reference/README.md) will be easy to use.

## 1. Addresses and methods

- Every endpoint starts with `/api/v1`. Resource names are plural and in lower case, for example `/api/v1/projects`.
- Most ids are numbers created by the server. Assistant conversations, proposals and background jobs use UUIDs.
- Requests and responses are JSON, except for file uploads and downloads.

| Method | Used for | Usual success status |
| --- | --- | --- |
| `GET` | Reading | 200 |
| `POST` | Creating something or running an action | 201 when something is created, otherwise 200 |
| `PUT` | Replacing a value or setting a state | 200 or 204 |
| `PATCH` | Changing only the fields that are sent | 200 |
| `DELETE` | Deleting | 204, without a body |

202 means that the work was accepted and continues in the background. The reference gives the exact status of each endpoint.

A few addresses don't follow this pattern: the Google sign-in redirects, the chat's WebSocket and the Swagger pages.

## 2. Data formats and lists

- Field names are in `camelCase`.
- A **moment** is an ISO timestamp in UTC: `"2027-02-10T09:15:00Z"`.
- A **date** has no time or time zone: `"2027-02-10"`.
- Enum values are in upper case, such as `IN_PROGRESS`.
- In a `PATCH`, a field that is left out does not change. If a field can be emptied, the endpoint has its own way to do that, for example a `clear…` field. The reference shows it.

**Long lists come in pages.** Use `page`, which starts at 0, and `size`, which is 20 by default and at most 100:

```http
GET /api/v1/projects/12/tasks?page=0&size=50
```

```json
{
  "content": [],
  "page": 0,
  "size": 50,
  "totalElements": 0,
  "totalPages": 0
}
```

Each list has its own fixed order. A general `sort` parameter is ignored. Some endpoints offer their own `order` and filter parameters.

## 3. Checks and confirmations

The server checks everything itself: the values, whether you may see the item, whether your role allows the action, and whether the project is still open. A frontend should hide what a user can't do, but it is never the only protection.

**Some actions need a confirmation**, for example closing a sprint before its end date. The server then answers 409 with a code that ends in `_CONFIRMATION_REQUIRED`:

1. Show the person the message and any details in the response.
2. If they agree, send the same request again with the matching confirm field, for example `"confirmEarlyClose": true`.
3. A second confirmation may be needed. Keep the first one in the next request.

Never confirm automatically.

## 4. Standard error responses

Every error has the same shape:

```json
{
  "timestamp": "2027-02-10T09:15:00Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed.",
  "path": "/api/v1/workspaces/7/projects",
  "fieldErrors": { "name": "must not be blank" }
}
```

Use `code` in your program, because it does not change. `message` is meant for people and may be reworded.

Some errors have extra fields:

| Field | Contains |
| --- | --- |
| `fieldErrors` | The problem with each invalid field |
| `cyclePath` | The tasks that would form a circle of dependencies |
| `openBlockers` | The open tasks that block this one |
| `conflicts` | The dates that would conflict |

What the status codes mean:

| Status | Meaning |
| --- | --- |
| 400 | Something in the request is not valid |
| 401 | Not logged in, or the login has expired |
| 403 | Logged in, but not allowed to do this |
| 404 | It does not exist, or you can't see it |
| 409 | It does not fit the current state, or needs a confirmation |
| 413 | The file or export is too large |
| 415 | The file type is not allowed |
| 429 | Too many requests, or a budget is used up |
| 500 | An unexpected error on the server |
| 502 | GitHub or Slack did not answer correctly |
| 503 | A needed service, such as email or the AI model, is not available |

The [error reference](reference/errors.md) explains every code. File downloads also answer errors as JSON, so check the status before saving a file. Chat errors have the same shape and arrive over the WebSocket.

## 5. Login and private projects

The API uses cookies, not an `Authorization` header. A browser frontend must send them with every request:

```js
fetch("https://api.example.com/api/v1/auth/me", { credentials: "include" })
```

Only the one frontend address in `FRONTEND_URL` may call the API from a browser.

**404 instead of 403.** If a person can't see a project, the API answers 404, exactly as if it did not exist. 403 is used only when the person can see the item but may not do this action. Workspace admins can manage every project in their workspace, but they see its work only if they are project members.

See [authentication](auth-endpoints.md) and [roles and access](roles-docs.md).

## 6. Trying the API

When the backend runs with the development profile, Swagger shows every endpoint and can send requests:

- Swagger page: `http://localhost:8080/swagger-ui.html`
- OpenAPI file: `http://localhost:8080/v3/api-docs`

Log in with the login endpoint on that page. The browser keeps the cookies, so the other requests then work too. Swagger is turned off in production.

## 7. Adding or changing an endpoint

- **Use DTOs.** Requests and responses are their own classes. Never return a database entity.
- **Validate the request** with annotations on the DTO and `@Valid` in the controller. Use `Boolean` and `Integer` instead of `boolean` and `int` in requests, so that a missing value can be noticed.
- **Put the rules in the service**, starting with the access check. Other callers, such as the assistant, then follow the same rules.
- **Lists** return `PageResponse` and drop unknown sorting with `Pageables.withoutSort`.
- **Errors** need a value in [ErrorCode](../src/main/java/team/sprintory_backend/exceptionHandler/ErrorCode.java) and a handler in [ExceptionHandler](../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java). Don't invent codes elsewhere.
- **Describe it for Swagger** with `@Operation`, and `@Tag` on a new controller. A test fails if the summary is missing.
- **Change the database** only with a new migration file. Never edit one that has already been merged.
- **Update the documentation** of the feature in the same pull request.

Work on a branch from the latest `main` and open a pull request. The full build must pass before it is merged, see [tests](integration-tests.md). Never commit passwords or keys.

**Related guides:** [Authentication](auth-endpoints.md) · [Architecture](architecture.md) · [Local development](development.md) · [Error codes](reference/errors.md)
