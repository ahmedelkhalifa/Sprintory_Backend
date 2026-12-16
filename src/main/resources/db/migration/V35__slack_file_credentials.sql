-- Provisional version: coordinate with project-wide files before merging or deploying.
alter table slack_connection
    add column bot_token_encrypted text,
    add column file_sync boolean not null default false,
    add column file_sync_status varchar(24) not null default 'REAUTH_REQUIRED',
    add constraint ck_slack_file_sync_status check (file_sync_status in ('READY','REAUTH_REQUIRED','CHANNEL_ACCESS_REQUIRED')),
    add constraint ck_slack_file_token check ((file_sync_status = 'READY' and bot_token_encrypted is not null) or (file_sync_status <> 'READY' and bot_token_encrypted is null)),
    add constraint ck_slack_file_connected check (status = 'CONNECTED' or bot_token_encrypted is null);
