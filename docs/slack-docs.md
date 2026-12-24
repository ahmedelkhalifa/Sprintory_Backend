# Slack integration

## Overview

The Slack integration posts important project events to Slack channels, for example when a sprint starts or a task is done. People can follow a project in Slack without opening Sprintory. If the team wants it, new project files can be copied to a channel too.

It works in one direction: Sprintory sends to Slack and never reads messages or files from it.

## Who can do what

| Action | Who |
| --- | --- |
| See the connected channels and their settings | Every project member and workspace admins |
| Connect, test, change or disconnect a channel | Project Manager and workspace admins |

Everyone in the Slack channel can read what is posted there, even people who have no access to the project in Sprintory. Opening a link in a message still requires a sign-in and access.

## How it works

### Connecting a channel

1. A Project Manager chooses "Add to Slack". Sprintory returns an address on Slack and a `state` value that protects the process.
2. The browser opens that address. The person chooses a channel and agrees.
3. Slack sends the browser back with a code.
4. The client sends the code and the `state` to Sprintory, which connects the channel.

The person has 10 minutes to finish. Only the person who started can complete it. Choosing a channel that is already connected renews the connection and keeps its settings.

### Choosing what is posted

Every channel has its own switches:

| Switch | Posts | Default |
| --- | --- | --- |
| `sprintEvents` | A sprint was started, completed or cancelled, or is overdue (Scrum only) | On |
| `taskDone` | A task moved to a column of the category Done | On |
| `projectLifecycle` | The project was completed, reopened, archived or restored | On |
| `taskCreatedAssigned` | A task was created or assigned | Off |
| `includeSubtasks` | The two task switches also apply to subtasks | Off |
| `fileSync` | New project files are copied to the channel | Off |

Turning a switch on does not post older events. A message contains the project, what happened, who did it and a link. Descriptions, comments, email addresses and reasons for closing are not included.

### Sharing files

With `fileSync`, each new [project file](project-files-docs.md) is copied to the channel. Turn it on only if everyone in the channel may see the project's files.

- Only files uploaded after the switch was turned on are copied.
- Files attached to a single task, avatars and logos are never copied.
- Deleting a file in Sprintory does not delete the copy in Slack.

`fileSyncStatus` shows whether files can be sent:

| Value | Meaning |
| --- | --- |
| `READY` | Files can be sent |
| `REAUTH_REQUIRED` | Permission for files is missing. Connect the channel again |
| `CHANNEL_ACCESS_REQUIRED` | Slack refused access to the channel. Correct this in Slack, then connect it again |

### When something goes wrong

Messages are sent in the background, so Slack can never slow down or break work in Sprintory. If Slack is temporarily unavailable, sending is tried again after 1 minute, 5 minutes, 15 minutes, 1 hour and 6 hours.

If a connection no longer works, for example because the channel was deleted, its status becomes `NEEDS_RECONNECTING`. Sending stops, and the Project Managers get one notification. Connecting the channel again solves the problem.

## Rules and limits

- A project can have at most 5 channels. One channel can be connected to several projects.
- In a completed or archived project, only messages about the state of the project are sent, and the settings cannot be changed.
- In rare cases, such as a lost answer from Slack, a message can appear twice.
- Disconnecting stops messages from Sprintory. It does not remove the app from Slack or delete earlier messages.
- There are no direct messages, Slack commands or connection with the project chat.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/integrations/slack` | List the channels and their settings |
| `POST /api/v1/projects/{projectId}/integrations/slack/authorize` | Start connecting a channel |
| `POST /api/v1/projects/{projectId}/integrations/slack/callback` | Finish connecting with Slack's code |
| `POST /api/v1/projects/{projectId}/integrations/slack/cancel` | Cancel connecting |
| `PATCH /api/v1/projects/{projectId}/integrations/slack/channels/{id}` | Change the switches |
| `POST /api/v1/projects/{projectId}/integrations/slack/channels/{id}/test` | Send a test message |
| `DELETE /api/v1/projects/{projectId}/integrations/slack/channels/{id}` | Disconnect a channel |

Example: also post new and assigned tasks. The five event switches must always be sent together; `fileSync` may be left out.

```http
PATCH /api/v1/projects/12/integrations/slack/channels/7
Content-Type: application/json

{
  "sprintEvents": true,
  "taskDone": true,
  "projectLifecycle": true,
  "taskCreatedAssigned": true,
  "includeSubtasks": false
}
```

The `{id}` is the id of the connection in Sprintory, not the id of the channel in Slack. All endpoints and fields are in the [Slack reference](reference/api/slack-integration.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `INVALID_TOKEN` | Connecting took too long or was started by someone else. Start again |
| 400 | `SLACK_AUTHORIZATION_FAILED` | Slack refused the connection |
| 403 | `ACCESS_DENIED` | Your role does not allow this |
| 404 | `RESOURCE_NOT_FOUND` | The project or channel does not exist, or you cannot see it |
| 409 | `SLACK_CHANNEL_LIMIT_REACHED` | The project already has 5 channels |
| 409 | `SLACK_NEEDS_RECONNECTING` | The connection no longer works. Connect the channel again |
| 409 | `SLACK_FILE_SYNC_UNAVAILABLE` | Files cannot be sent to this channel yet |
| 409 | `CONFLICT` | The project is completed or archived |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived |
| 429 | `SLACK_RATE_LIMIT` | Too many messages. Try the test again later |
| 502 | `SLACK_UNAVAILABLE` | Slack could not be reached |
| 502 | `SLACK_DELIVERY_FAILED` | Slack did not accept the test message |
| 503 | `SERVICE_UNAVAILABLE` | Slack is not configured on this server |

## Setting up the Slack app

Without a Slack app, the application still starts, and the settings say `configured: false`.

1. Create an app at [api.slack.com/apps](https://api.slack.com/apps).
2. Add the bot permissions `incoming-webhook` and `files:write`.
3. Add the redirect address `<frontend address>/integrations/slack/callback`. Slack requires HTTPS, so a plain `localhost` address does not work.
4. Turn on distribution if channels of other Slack workspaces should be connected. The app does not need to be in the Slack Marketplace.
5. Set these variables:

| Variable | Value |
| --- | --- |
| `SLACK_CLIENT_ID`, `SLACK_CLIENT_SECRET` | The client id and secret of the app |
| `SLACK_ENCRYPTION_KEY` | A key for encrypting the saved credentials. Create it once with `openssl rand -base64 32` |

Keep the encryption key. If it is lost or changed, every channel must be connected again.

## For developers

- **Connecting and settings:** [SlackService](../src/main/java/team/sprintory_backend/slack/services/SlackService.java). Saved credentials are encrypted and never appear in an answer, a log or the audit log.
- **Sending:** [SlackEventListener](../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java) saves each message in the transaction of the action. [SlackWorker](../src/main/java/team/sprintory_backend/slack/services/SlackWorker.java) sends messages later, and [SlackFileWorker](../src/main/java/team/sprintory_backend/slack/services/SlackFileWorker.java) sends files. Never call Slack inside the transaction of an action.
- **Files:** [SlackFileQueue](../src/main/java/team/sprintory_backend/slack/services/SlackFileQueue.java) is called when a project file is uploaded or deleted. [StoredProjectFileSource](../src/main/java/team/sprintory_backend/slack/services/StoredProjectFileSource.java) reads the file from the normal storage.
- **Reconnecting** gives a connection a new generation number, so messages prepared for the old connection are not sent.
- **Fields:** see the [Slack DTOs](reference/dto/slack.md).

**Related guides:** [GitHub and calendar](integrations-docs.md) · [Project files](project-files-docs.md) · [Notifications](notifications-docs.md) · [Deployment](deployment.md)
