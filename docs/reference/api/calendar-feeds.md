# Calendar feeds — REST reference

6 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/calendar-feeds` | [List my calendar feeds](#operation-1) | 200 |
| POST | `/api/v1/calendar-feeds/personal` | [Create my personal feed, or replace its address](#operation-2) | 201 |
| DELETE | `/api/v1/calendar-feeds/personal` | [Delete my personal feed](#operation-3) | 204 |
| POST | `/api/v1/projects/{projectId}/calendar-feed` | [Create my feed of a project, or replace its address (not Viewers)](#operation-4) | 201 |
| DELETE | `/api/v1/projects/{projectId}/calendar-feed` | [Delete my feed of a project](#operation-5) | 204 |
| GET | `/api/v1/ical/{token}.ics` | [Download a feed as an iCalendar file](#operation-6) | 200 |

## Operation 1

**GET `/api/v1/calendar-feeds`** — List my calendar feeds.

Handler: [CalendarFeedController.list](../../../src/main/java/team/sprintory_backend/calendar/controllers/CalendarFeedController.java#L40). Return declaration: `CalendarFeedsResponse` — [CalendarFeedsResponse](../../../src/main/java/team/sprintory_backend/calendar/dto/CalendarFeedsResponse.java#L7). Success status: 200 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [CalendarFeedService.list](../../../src/main/java/team/sprintory_backend/calendar/services/CalendarFeedService.java#L71).

## Operation 2

**POST `/api/v1/calendar-feeds/personal`** — Create my personal feed, or replace its address.

Handler: [CalendarFeedController.createPersonal](../../../src/main/java/team/sprintory_backend/calendar/controllers/CalendarFeedController.java#L47). Return declaration: `ResponseEntity<CalendarFeedCreatedResponse>` — [CalendarFeedCreatedResponse](../../../src/main/java/team/sprintory_backend/calendar/dto/CalendarFeedCreatedResponse.java#L6). Success status: 201 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [CalendarFeedService.createPersonal](../../../src/main/java/team/sprintory_backend/calendar/services/CalendarFeedService.java#L90).

## Operation 3

**DELETE `/api/v1/calendar-feeds/personal`** — Delete my personal feed.

Handler: [CalendarFeedController.deletePersonal](../../../src/main/java/team/sprintory_backend/calendar/controllers/CalendarFeedController.java#L55). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [CalendarFeedService.deletePersonal](../../../src/main/java/team/sprintory_backend/calendar/services/CalendarFeedService.java#L96).

## Operation 4

**POST `/api/v1/projects/{projectId}/calendar-feed`** — Create my feed of a project, or replace its address (not Viewers).

Handler: [CalendarFeedController.createForProject](../../../src/main/java/team/sprintory_backend/calendar/controllers/CalendarFeedController.java#L63). Return declaration: `ResponseEntity<CalendarFeedCreatedResponse>` — [CalendarFeedCreatedResponse](../../../src/main/java/team/sprintory_backend/calendar/dto/CalendarFeedCreatedResponse.java#L6). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [CalendarFeedService.createForProject](../../../src/main/java/team/sprintory_backend/calendar/services/CalendarFeedService.java#L103).

## Operation 5

**DELETE `/api/v1/projects/{projectId}/calendar-feed`** — Delete my feed of a project.

Handler: [CalendarFeedController.deleteForProject](../../../src/main/java/team/sprintory_backend/calendar/controllers/CalendarFeedController.java#L73). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [CalendarFeedService.deleteForProject](../../../src/main/java/team/sprintory_backend/calendar/services/CalendarFeedService.java#L110).

## Operation 6

**GET `/api/v1/ical/{token}.ics`** — Download a feed as an iCalendar file.

Handler: [CalendarFeedController.download](../../../src/main/java/team/sprintory_backend/calendar/controllers/CalendarFeedController.java#L86). Return declaration: `ResponseEntity<String>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `token` | `String` `@PathVariable` |

Direct domain delegate(s): [CalendarFeedService.download](../../../src/main/java/team/sprintory_backend/calendar/services/CalendarFeedService.java#L118).
