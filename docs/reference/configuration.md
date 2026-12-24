# Configuration reference

This page lists every setting of the backend. Most of them can be changed with an environment variable: `${AI_PROVIDER:none}` means "use the variable `AI_PROVIDER`, or `none` if it is not set".

- An **empty** variable is not the same as a missing one: it replaces the default with an empty text. Give every variable a value or leave it out.
- The backend does not read a `.env` file by itself. See [development](../development.md) for running it locally and [deployment](../deployment.md) for the server.
- Never put real passwords or keys into the repository.

## application-prod.properties

| Property | Configured default / expression |
| --- | --- |
| `spring.jpa.hibernate.ddl-auto` | `validate` |
| `spring.flyway.enabled` | `true` |
| `server.forward-headers-strategy` | `framework` |
| `springdoc.api-docs.enabled` | `false` |
| `springdoc.swagger-ui.enabled` | `false` |

Source: [application-prod.properties](../../src/main/resources/application-prod.properties).

## application.properties

| Property | Configured default / expression |
| --- | --- |
| `spring.application.name` | `sprintory_backend` |
| `spring.profiles.active` | `${SPRING_PROFILES_ACTIVE:dev}` |
| `spring.datasource.url` | `${DB_URL}` |
| `spring.datasource.username` | `${DB_USERNAME}` |
| `spring.datasource.password` | `${DB_PASSWORD}` |
| `spring.jpa.hibernate.ddl-auto` | `validate` |
| `spring.flyway.enabled` | `true` |
| `app.jwt.secret` | `${JWT_SECRET}` |
| `app.jwt.access-expiration-ms` | `900000` |
| `app.jwt.refresh-expiration-ms` | `2629800000` |
| `app.cookie.secure` | `${COOKIE_SECURE:false}` |
| `app.frontend-url` | `${FRONTEND_URL:http://localhost:5173}` |
| `spring.mail.host` | `${MAIL_HOST:localhost}` |
| `spring.mail.port` | `${MAIL_PORT:1025}` |
| `spring.mail.username` | `${MAIL_USERNAME:}` |
| `spring.mail.password` | `${MAIL_PASSWORD:}` |
| `spring.mail.properties[mail.smtp.auth]` | `${MAIL_SMTP_AUTH:false}` |
| `spring.mail.properties[mail.smtp.starttls.enable]` | `${MAIL_SMTP_STARTTLS:false}` |
| `spring.mail.properties[mail.smtp.connectiontimeout]` | `5000` |
| `spring.mail.properties[mail.smtp.timeout]` | `5000` |
| `spring.mail.properties[mail.smtp.writetimeout]` | `5000` |
| `app.mail.from` | `${MAIL_FROM:no-reply@sprintory.local}` |
| `app.auth.link-expiration-ms` | `86400000` |
| `app.auth.verify-email-path` | `${VERIFY_EMAIL_PATH:/verify-email}` |
| `app.auth.reset-password-path` | `${RESET_PASSWORD_PATH:/reset-password}` |
| `app.workspace.invite-path` | `${INVITE_PATH:/accept-invite}` |
| `app.workspace.invite-expiration-ms` | `604800000` |
| `app.notifications.task-path` | `/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}` |
| `app.notifications.project-path` | `/workspaces/{workspaceId}/projects/{projectId}` |
| `app.notifications.chat-path` | `/workspaces/{workspaceId}/projects/{projectId}/chat?channelId={channelId}&messageId={messageId}` |
| `app.notifications.preferences-path` | `/settings` |
| `app.notifications.retention-days` | `90` |
| `app.attachments.storage` | `${ATTACHMENTS_STORAGE:local}` |
| `app.attachments.s3.bucket` | `${ATTACHMENTS_S3_BUCKET:}` |
| `app.attachments.s3.region` | `${AWS_REGION:}` |
| `app.attachments.dir` | `${ATTACHMENTS_DIR:./data/attachments}` |
| `app.attachments.retention-days` | `30` |
| `spring.servlet.multipart.max-file-size` | `20MB` |
| `spring.servlet.multipart.max-request-size` | `101MB` |
| `server.tomcat.max-swallow-size` | `110MB` |
| `app.attachments.images.max-dimension` | `2560` |
| `app.attachments.images.quality` | `0.80` |
| `app.attachments.images.max-pixels` | `40000000` |
| `app.attachments.images.max-concurrent` | `2` |
| `spring.data.web.pageable.max-page-size` | `100` |
| `app.seed.admin-email` | `${SEED_ADMIN_EMAIL}` |
| `app.seed.admin-password` | `${SEED_ADMIN_PASSWORD}` |
| `spring.security.oauth2.client.registration.google.client-id` | `${GOOGLE_CLIENT_ID:dummy}` |
| `spring.security.oauth2.client.registration.google.client-secret` | `${GOOGLE_CLIENT_SECRET:dummy}` |
| `spring.security.oauth2.client.registration.google.scope` | `openid,email,profile` |
| `app.oauth2.success-path` | `${OAUTH2_SUCCESS_PATH:/}` |
| `app.oauth2.failure-path` | `${OAUTH2_FAILURE_PATH:/login}` |
| `spring.task.execution.mode` | `force` |
| `sprintory.jira-import.enabled` | `${SPRINTORY_JIRA_IMPORT_ENABLED:false}` |
| `sprintory.jira-format-repair.enabled` | `${SPRINTORY_JIRA_FORMAT_REPAIR_ENABLED:false}` |
| `app.github.app-slug` | `${GITHUB_APP_SLUG:}` |
| `app.github.client-id` | `${GITHUB_CLIENT_ID:}` |
| `app.github.client-secret` | `${GITHUB_CLIENT_SECRET:}` |
| `app.github.webhook-secret` | `${GITHUB_WEBHOOK_SECRET:}` |
| `app.integrations.calendar.sprint-path` | `/workspaces/{workspaceId}/projects/{projectId}/sprints/{sprintId}` |
| `app.integrations.calendar.milestone-path` | `/workspaces/{workspaceId}/projects/{projectId}/milestones/{milestoneId}` |
| `app.reports.export.font` | `${REPORT_EXPORT_FONT:}` |
| `app.slack.client-id` | `${SLACK_CLIENT_ID:}` |
| `app.slack.client-secret` | `${SLACK_CLIENT_SECRET:}` |
| `app.slack.encryption-key` | `${SLACK_ENCRYPTION_KEY:}` |
| `spring.ai.model.chat` | `${AI_PROVIDER:none}` |
| `spring.ai.model.embedding` | `none` |
| `spring.ai.model.image` | `none` |
| `spring.ai.model.audio.speech` | `none` |
| `spring.ai.model.audio.transcription` | `none` |
| `spring.ai.model.moderation` | `none` |
| `spring.ai.openai.api-key` | `${AI_API_KEY:}` |
| `spring.ai.openai.chat.model` | `${AI_MODEL:}` |
| `spring.ai.openai.chat.reasoning-effort` | `${AI_REASONING_EFFORT:none}` |
| `spring.ai.openai.chat.max-completion-tokens` | `4000` |
| `spring.ai.openai.chat.timeout` | `${app.ai.answer-timeout}` |
| `spring.ai.openai.chat.max-retries` | `1` |
| `spring.ai.tools.limits.max-total-tool-calls` | `8` |
| `app.ai.order-reasoning-effort` | `${AI_ORDER_REASONING_EFFORT:low}` |
| `app.ai.answer-timeout` | `50s` |
| `app.ai.questions-per-hour` | `30` |
| `app.ai.server-monthly-tokens` | `${AI_SERVER_MONTHLY_TOKENS:5000000}` |
| `app.ai.workspace-monthly-tokens` | `${AI_WORKSPACE_MONTHLY_TOKENS:1000000}` |
| `springdoc.override-with-generic-response` | `false` |
| `springdoc.default-produces-media-type` | `application/json` |
| `springdoc.model-converters.pageable-converter.enabled` | `false` |
| `springdoc.swagger-ui.doc-expansion` | `none` |
| `springdoc.swagger-ui.operations-sorter` | `alpha` |

Source: [application.properties](../../src/main/resources/application.properties).

## Additional compose / operator settings

The keys below appear in the template. Compose supplies the production database connection, profile and local attachment path. For exact values/operators see the [template](../../.env.example) and [compose file](../../deploy/docker-compose.yml).

`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `COOKIE_SECURE`, `JWT_SECRET`, `FRONTEND_URL`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `OAUTH2_SUCCESS_PATH`, `OAUTH2_FAILURE_PATH`, `GITHUB_APP_SLUG`, `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET`, `GITHUB_WEBHOOK_SECRET`, `SLACK_CLIENT_ID`, `SLACK_CLIENT_SECRET`, `SLACK_ENCRYPTION_KEY`, `AI_PROVIDER`, `AI_API_KEY`, `AI_MODEL`, `AI_REASONING_EFFORT`, `AI_ORDER_REASONING_EFFORT`, `AI_SERVER_MONTHLY_TOKENS`, `AI_WORKSPACE_MONTHLY_TOKENS`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS`, `MAIL_FROM`, `VERIFY_EMAIL_PATH`, `RESET_PASSWORD_PATH`, `INVITE_PATH`, `ATTACHMENTS_DIR`, `ATTACHMENTS_STORAGE`, `SEED_ADMIN_EMAIL`, `SEED_ADMIN_PASSWORD`, `SPRING_PROFILES_ACTIVE`, `BACKEND_IMAGE`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `SPRINTORY_JIRA_FORMAT_REPAIR_ENABLED`.

## Java-only setting

| Property | Default | Source |
| --- | --- | --- |
| `app.handover.worker-enabled` | `true` | [HandoverWorker](../../src/main/java/team/sprintory_backend/project/handover/HandoverWorker.java) — disables dispatch, not nightly pruning |
