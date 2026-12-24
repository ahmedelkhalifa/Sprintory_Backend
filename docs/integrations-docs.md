# GitHub and calendar integrations

## Overview

Two integrations connect a project with tools the team already uses:

- **GitHub:** branches, commits and pull requests appear on the task they belong to. When a pull request is merged, its task can move to Done automatically.
- **Calendar:** due dates, sprints and milestones appear in Google Calendar, Outlook or Apple Calendar through a private link.

Both work in one direction. Sprintory does not change anything on GitHub or in a calendar. [Slack](slack-docs.md) has its own guide.

## Who can do what

| Action | Who |
| --- | --- |
| See the GitHub settings of a project | Every project member and workspace admins |
| Connect or disconnect a repository, change the GitHub settings | Project Manager and workspace admins |
| See the GitHub links of a task | Every project member |
| Create a calendar feed of a project | Every project member except Viewers, for themselves |
| Create a personal calendar feed | Everyone, for themselves |

## How GitHub works

### Connecting a repository

1. A Project Manager chooses "Connect GitHub". GitHub asks them to install the Sprintory app on a repository, or to confirm their access if the app is already installed.
2. GitHub sends them back to Sprintory with a short-lived code.
3. Sprintory uses the code once to find the repositories this person can access.
4. The Project Manager chooses one, and it is connected.

This proves that the person has access on both sides. Sprintory does not store a GitHub password or token. Both the code and the list of repositories expire after about 10 minutes.

### Linking work to tasks

Work is linked when a task key, such as `MOB-42`, is mentioned. Upper and lower case do not matter.

| On GitHub | Where the key is found |
| --- | --- |
| New branch | In its name |
| Commit | In its message. If the setting for branch commits is on, also in the name of the branch |
| Pull request | In its title or description |

Links appear a few seconds after the event. Work from before the connection is not imported. The task also shows the state of its latest pull request: open, merged or closed.

### Moving a task when a pull request is merged

When a pull request is merged, each linked task moves to the first column of the category Done. This setting is on by default and can be turned off for each project.

A task stays where it is if it is already done, has open subtasks or is blocked by an open task. In the last two cases a person would have to confirm the move, so the watchers are told that the task was not moved.

The history shows such a move as made by GitHub, for example "GitHub (PR #12) - Ada Lovelace".

## How calendar feeds work

A feed is a secret address that a calendar application reads regularly.

| Feed | Contents |
| --- | --- |
| Personal | Due dates of all tasks assigned to you, in all your active projects |
| Project | Sprints, milestones and the due dates of all tasks in one project |

1. Create the feed and copy the address. It is shown **only once**, because Sprintory does not store it in readable form.
2. Add it to your calendar application with "subscribe by URL".
3. The application reads the feed again from time to time. This can take from a few hours up to a day, so changes don't appear at once.

Anyone who has the address can read the feed, so keep it private. If it was shared by mistake, create the feed again: the old address stops working immediately. Your access is checked at every download, so a project feed also stops working when you leave the project.

## Rules and limits

- A project can have at most 5 connected repositories. One repository can be connected to several projects; each project links only its own task keys.
- Disconnecting a repository keeps the existing links on the tasks.
- In a completed or archived project, or an archived workspace, GitHub events are ignored, the project feed is empty and settings cannot be changed.
- Everyone has at most one personal feed, and one feed for each project.
- A feed can be read at most 30 times a minute.

## Main endpoints

**GitHub**

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/integrations/github` | Read the settings and connected repositories |
| `POST /api/v1/projects/{projectId}/integrations/github/authorize` | Exchange GitHub's code for a list of repositories |
| `POST /api/v1/projects/{projectId}/integrations/github/repositories` | Connect a repository |
| `DELETE /api/v1/projects/{projectId}/integrations/github/repositories/{connectionId}` | Disconnect a repository |
| `PATCH /api/v1/projects/{projectId}/integrations/github` | Change the two settings |
| `GET /api/v1/projects/{projectId}/tasks/{taskId}/github-links` | List the links of a task |
| `POST /api/v1/integrations/github/webhook` | Receive events; called only by GitHub |

**Calendar**

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/calendar-feeds` | List your feeds, without their addresses |
| `POST /api/v1/calendar-feeds/personal` | Create your personal feed, or replace its address |
| `DELETE /api/v1/calendar-feeds/personal` | Delete your personal feed |
| `POST /api/v1/projects/{projectId}/calendar-feed` | Create your feed of a project, or replace its address |
| `DELETE /api/v1/projects/{projectId}/calendar-feed` | Delete your feed of a project |
| `GET /api/v1/ical/{token}.ics` | Read a feed; called by calendar applications |

Example: keep the automatic move and also link commits by their branch.

```http
PATCH /api/v1/projects/12/integrations/github
Content-Type: application/json

{ "autoMove": true, "branchCommits": true }
```

All endpoints and fields are in the [GitHub reference](reference/api/github-integration.md) and the [calendar reference](reference/api/calendar-feeds.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `GITHUB_AUTHORIZATION_FAILED` | GitHub did not accept the code. Start connecting again |
| 400 | `INVALID_TOKEN` | Choosing a repository took too long. Start connecting again |
| 401 | `INVALID_WEBHOOK_SIGNATURE` | The event was not signed with the right secret |
| 403 | `ACCESS_DENIED` | Your role does not allow this |
| 404 | `RESOURCE_NOT_FOUND` | The project, connection or feed does not exist, or you cannot see it |
| 409 | `GITHUB_REPOSITORY_LIMIT_REACHED` | The project already has 5 repositories |
| 409 | `GITHUB_REPOSITORY_ALREADY_CONNECTED` | This repository is already connected to the project |
| 409 | `CONFLICT` | The project is completed or archived |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived |
| 429 | `CALENDAR_FEED_RATE_LIMIT` | The feed was read too often |
| 502 | `GITHUB_UNAVAILABLE` | GitHub could not be reached |

## Setting up the GitHub App

GitHub works only after a GitHub App has been registered. Without it, the application still starts, and the settings say `configured: false`. Use one app for each environment, because an app has only one webhook address.

1. On GitHub, open **Settings → Developer settings → GitHub Apps** and create an app.
2. Set the callback URL to `<frontend address>/integrations/github/callback`, and turn on **Request user authorization (OAuth) during installation**.
3. Set the webhook URL to `<API address>/api/v1/integrations/github/webhook`, and choose a long random secret.
4. Give read-only access to **Contents**, **Pull requests** and **Metadata**.
5. Subscribe to the events **Create**, **Push** and **Pull request**.
6. Create a client secret, and set these variables:

| Variable | Value |
| --- | --- |
| `GITHUB_APP_SLUG` | The name of the app in its GitHub address |
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | The client id and secret of the app |
| `GITHUB_WEBHOOK_SECRET` | The webhook secret |

GitHub cannot reach `localhost`. For local tests, forward the events with a relay such as [smee.io](https://smee.io). No private key is needed. Calendar feeds need no setup.

## For developers

- **Connecting and settings:** [GitHubIntegrationService](../src/main/java/team/sprintory_backend/github/services/GitHubIntegrationService.java).
- **Receiving events:** [GitHubWebhookService](../src/main/java/team/sprintory_backend/github/services/GitHubWebhookService.java) checks the signature over the unchanged request body, stores the event and answers `202`. [GitHubDeliveryWorker](../src/main/java/team/sprintory_backend/github/services/GitHubDeliveryWorker.java) processes stored events every 5 seconds and tries up to 5 times. GitHub does not repeat a failed delivery by itself, so an event must be stored before any work is done.
- **Processing:** [GitHubEventProcessor](../src/main/java/team/sprintory_backend/github/services/GitHubEventProcessor.java) creates the links and moves tasks through the normal board move. [TaskKeyExtractor](../src/main/java/team/sprintory_backend/github/services/TaskKeyExtractor.java) finds the keys. The same event is never processed twice.
- **Calendar:** [CalendarFeedService](../src/main/java/team/sprintory_backend/calendar/services/CalendarFeedService.java) stores only a hash of the secret address. Code that removes someone from a project or workspace must also delete their project feeds.
- **Secrets:** never write a feed address, a GitHub code or token, or the content of an event to a log.
- **Fields:** see the [GitHub DTOs](reference/dto/github.md) and the [calendar DTOs](reference/dto/calendar.md).

**Related guides:** [Slack](slack-docs.md) · [Tasks](tasks-docs.md) · [Notifications](notifications-docs.md) · [Deployment](deployment.md)
