# Sprintory — Avatars and logos API contract

**Status:** backend implemented 15 Dec 2026; tests and the run against PostgreSQL still open. See [§9 Implementation status](#9-implementation-status).
**Applies to:** backend `/api/v1/users/{userId}/avatar`, `/api/v1/users/me/avatar`, `/api/v1/projects/{projectId}/logo` and `/api/v1/workspaces/{workspaceId}/logo`.
**Related:** [Task attachments](./attachments-docs.md) (type detection, WebP conversion, storage, clean-up), [Project files](./project-files-docs.md), [Workspaces](./workspaces-docs.md), [Projects](./projects-docs.md) (§3.9 settings), [Roles and permissions](./roles-docs.md), [API and Git Conventions](./api-conventions.md) (error shape §4, private projects §5), [Requirements](./requirements.md) R38.

This document is the single reference for avatars and logos. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

- **Three pictures:** every **user** can have an avatar, every **project** a logo and every **workspace** a logo. Each is optional; without one the frontend shows initials (or a coloured letter), as today.
- **Fixed URLs.** Each picture has one address built from an id the frontend already has: `/api/v1/users/{id}/avatar`, `/api/v1/projects/{id}/logo`, `/api/v1/workspaces/{id}/logo`. It answers the image, or `404` when there is none. **No existing response changes**: wherever a person (`{id, name}`), a project or a workspace is shown, the frontend builds the URL from the id.
- **Upload only.** Avatars are what the user uploads in Sprintory; nothing is copied from Google sign-in.
- **Static images only:** PNG, JPEG or WebP, at most 5 MB. No GIF, no SVG. The type is read from the content, never from the name or the browser's `Content-Type` (as for attachments).
- **Always stored as WebP, at most 512 px** on the long side, keeping the proportions. The server does **not** crop; the frontend can offer a square crop before uploading and should show pictures with `object-fit: cover` in a round or square frame.
- **Replacing** a picture uploads the new one; **removing** it goes back to initials. The old file is deleted by the nightly clean-up.
- **Private like the rest.** A picture is only served to someone allowed to see its owner (§3); everyone else gets `404`, the same as "no picture".
- **Nothing is audited or notified** for any picture change.

### Who can do what

| Picture | See it | Change or remove it |
| --- | --- | --- |
| User avatar | the user, and anyone who shares at least one workspace with them | only the user themself |
| Project logo | whoever can see the project: its members and the workspace's admins | `EDIT_SETTINGS`: the Project Manager and workspace admins. Project active, workspace not archived |
| Workspace logo | the workspace's members | workspace admins. Workspace not archived |

No new permissions: the project logo uses `EDIT_SETTINGS` like the other project settings, the workspace logo uses `WorkspaceAccess.requireActiveAdmin`.

---

## 2. Endpoints at a glance

| # | Method | Path | Request | Success |
| --- | --- | --- | --- | --- |
| 3.1 | GET | `/api/v1/users/{userId}/avatar` | none | `200` + `image/webp`, or `304` |
| 3.2 | PUT | `/api/v1/users/me/avatar` | multipart, one part `file` | `204` |
| 3.2 | DELETE | `/api/v1/users/me/avatar` | none | `204` |
| 3.3 | GET | `/api/v1/projects/{projectId}/logo` | none | `200` + `image/webp`, or `304` |
| 3.3 | PUT | `/api/v1/projects/{projectId}/logo` | multipart, one part `file` | `204` |
| 3.3 | DELETE | `/api/v1/projects/{projectId}/logo` | none | `204` |
| 3.4 | GET | `/api/v1/workspaces/{workspaceId}/logo` | none | `200` + `image/webp`, or `304` |
| 3.4 | PUT | `/api/v1/workspaces/{workspaceId}/logo` | multipart, one part `file` | `204` |
| 3.4 | DELETE | `/api/v1/workspaces/{workspaceId}/logo` | none | `204` |

All of them need a login (the `access_token` cookie).

---

## 3. Endpoints in detail

### Common to every GET

- **Response `200`:** the picture, with
  - `Content-Type: image/webp`, `Content-Disposition: inline`;
  - `X-Content-Type-Options: nosniff`, `Content-Security-Policy: default-src 'none'; sandbox` (as attachment downloads);
  - `Cache-Control: private, max-age=300` and an `ETag`.
- **`304 Not Modified`** when the request's `If-None-Match` matches the current `ETag`; browsers do this on their own after the 5 minutes.
- **`404 RESOURCE_NOT_FOUND`** when there is no picture **or** the caller may not see the owner; the two are not told apart. The message is "Image not found.".
- `401` without a login.

### Common to every PUT

- **Request:** `multipart/form-data` with exactly one part named `file`.
- **Rules, in this order:**
  1. one non-empty `file` part, else `400 BAD_REQUEST`;
  2. at most 5 MB, else `413 FILE_TOO_LARGE` "Image too large (max 5 MB)." (files over 20 MB are stopped earlier by the server's upload limit, with the same code and "File too large (max 20 MB).");
  3. the content is a PNG, JPEG or WebP image, else `415 FILE_TYPE_NOT_ALLOWED` "Only PNG, JPEG and WebP images are allowed.";
  4. the image can be decoded and has at most 40 million pixels, else `400 BAD_REQUEST` "This image could not be read.";
  5. it is scaled down to at most 512 px on the long side (never up), rotated by its EXIF orientation (JPEG), and stored as WebP.
- The file name is ignored.
- **Response `204`.** The new picture replaces the old one at once. Others may see the old one for up to 5 minutes (their browser cache).
- The stored file is removed again if the request fails after storing it.

### Common to every DELETE

- **Response `204`**, also when there was no picture (safe to repeat).

### 3.1 See a user's avatar

`GET /api/v1/users/{userId}/avatar`

- Allowed for the user themself and for anyone who is a member of at least one workspace the user is a member of. Leaving the last shared workspace stops it at once.
- An unknown user, a user sharing no workspace with the caller and a user without an avatar all give `404`.

### 3.2 Set or remove one's own avatar

`PUT /api/v1/users/me/avatar` · `DELETE /api/v1/users/me/avatar`

- Only for oneself; there is no way to change someone else's avatar.
- Works in every state of one's workspaces (an archived workspace does not block it).
- To show it, use `GET /api/v1/users/{ownId}/avatar` (the id from `GET /api/v1/auth/me`).

### 3.3 Project logo

`GET` / `PUT` / `DELETE /api/v1/projects/{projectId}/logo`

- **GET:** project members and admins of its workspace, also when the project is completed or archived or the workspace archived. Anyone else: `404`.
- **PUT / DELETE:** `EDIT_SETTINGS` (Project Manager, workspace admins).
- **Errors (PUT / DELETE):** `401`; `403` without `EDIT_SETTINGS`; `404` "Project not found."; `409 CONFLICT` "Project is read-only."; `409 WORKSPACE_ARCHIVED`; and the upload errors above.

### 3.4 Workspace logo

`GET` / `PUT` / `DELETE /api/v1/workspaces/{workspaceId}/logo`

- **GET:** workspace members, also when the workspace is archived. Anyone else: `404`.
- **PUT / DELETE:** workspace admins.
- **Errors (PUT / DELETE):** `401`; `403` for a member who is not an admin; `404` "Workspace not found."; `409 WORKSPACE_ARCHIVED`; and the upload errors above.

---

## 4. Errors

Every error uses the shared shape from [API conventions §4](./api-conventions.md#4-standard-error-responses). Branch on `code`, not on `message`.

| Code | Status | Message | When |
| --- | --- | --- | --- |
| `BAD_REQUEST` | 400 | "Choose an image to upload." / "This image could not be read." | no or empty `file` part; an image that cannot be decoded or is over 40 megapixels |
| `AUTHENTICATION_ERROR` | 401 | Authentication required. Please log in. | no valid access cookie |
| `ACCESS_DENIED` | 403 | You do not have access to this resource. | changing a project logo without `EDIT_SETTINGS`; a workspace logo without being admin |
| `RESOURCE_NOT_FOUND` | 404 | Image not found. / Project not found. / Workspace not found. | no picture, or not allowed to see it (GET); owner not visible (PUT, DELETE) |
| `CONFLICT` | 409 | Project is read-only. | completed or archived project (project logo) |
| `WORKSPACE_ARCHIVED` | 409 | This workspace is archived. Restore it to make changes. | project or workspace logo in an archived workspace |
| `FILE_TOO_LARGE` | 413 | Image too large (max 5 MB). | over 5 MB |
| `FILE_TYPE_NOT_ALLOWED` | 415 | Only PNG, JPEG and WebP images are allowed. | GIF, SVG, PDF, anything else |

---

## 5. Frontend flows

### 5.1 Showing a picture

1. Build the URL from the id: `API + "/api/v1/users/" + user.id + "/avatar"` (projects and workspaces alike) and use it in an `<img>`. The frontend and API are on the same site (`app.` / `api.`), so the browser sends the login cookie with the image request; nothing else is needed.
2. On the image's `error` event (a `404`), show the initials instead and remember that for this id during the session, so the same list does not ask again for every row.
3. Show it in a fixed square with `object-fit: cover` (round for people). Pictures are not cropped by the server.
4. A person shown as "Deleted user" (`null` id) has no picture: use initials directly.
5. A failed image request appears in the browser console as a network error; that is expected.

### 5.2 Changing one's avatar (profile settings)

1. File picker with `accept="image/png,image/jpeg,image/webp"`; check the size (≤ 5 MB) before sending. Optionally let the user crop to a square in the browser.
2. `PUT /api/v1/users/me/avatar` with `FormData` (`file`). On `204`, show the new picture by adding a version to its URL, `…/avatar?v=<Date.now()>`, everywhere the own avatar is on screen (header, profile); other pages pick it up within 5 minutes.
3. **Remove picture** → `DELETE`; on `204` show the initials.
4. Errors: show `413` / `415` / `400` messages next to the picker.

### 5.3 Project and workspace logos

- **Project settings** page, shown when the project's `permissions` contain `EDIT_SETTINGS` and the project is active: the same upload / remove controls, against `/projects/{id}/logo`.
- **Workspace settings**, for workspace admins of a non-archived workspace: against `/workspaces/{id}/logo`.
- Show logos on project cards, the sidebar, the project header and the workspace switcher; fall back to the coloured initial.

---

## 6. Data model

| Table | Column | Notes |
| --- | --- | --- |
| `users` | `avatar_key` | `varchar(36)`, unique, null = no avatar |
| `projects` | `logo_key` | `varchar(36)`, unique, null = no logo |
| `workspaces` | `logo_key` | `varchar(36)`, unique, null = no logo |

- The key is a random UUID: the picture's only name in storage, the same storage as attachments (local or S3). From `V35__feedback_fixes_and_project_files.sql`.
- **The nightly clean-up treats these keys as referenced.** Replacing or removing a picture only changes the column; the clean-up later deletes the file nothing points to (after its one-day grace period). Deleting a user, project or workspace removes the row, and so the picture.
- The `ETag` is derived from the key, so a new picture always has a new `ETag`.
- **The key fields are `updatable = false`** on `User`, `Project` and `Workspace` and change only through `UserRepository.setAvatarKey`, `ProjectRepository.setLogoKey` and `WorkspaceRepository.setLogoKey`. Hibernate writes every column on a save, so otherwise a project-settings save or a workspace rename running at the same moment would write the old key back.
- **Code:** `attachment/services/ImageService` (rules), `attachment/controllers/ImageController`; pictures go through `FileUploads.preparePicture` (`FileTypeDetector.pictureType`, `ImageOptimizer.toPicture`). "Shares a workspace" is `WorkspaceMemberRepository.shareWorkspace`. Spring itself answers `304` for a GET whose `If-None-Match` matches the `ETag`.

---

## 7. What the API reveals

- Whether a user, project or workspace exists is never revealed through these URLs: "does not exist", "not allowed" and "no picture" are the same `404`.
- A picture can reveal what someone looks like, so avatars are limited to people who share a workspace (R38), never to every logged-in user.

---

## 8. Decisions

| Date | Decision |
| --- | --- |
| 15 Dec 2026 | Avatars for users, logos for projects and workspaces, built together with project files and on the same file pipeline (type from content, WebP, storage, clean-up). |
| 15 Dec 2026 | Fixed URLs per id, answering the image or `404`, instead of adding `avatarUrl` to responses: no existing response or test changes, and every place that shows a person already has their id. |
| 15 Dec 2026 | Avatars are visible to the user and to people who share a workspace with them; logos to whoever can see the project / workspace. Everything else is `404`. |
| 15 Dec 2026 | Upload only; no Google profile picture. |
| 15 Dec 2026 | Project logo needs `EDIT_SETTINGS`; workspace logo needs workspace admin. No audit entries, no notifications. |
| 15 Dec 2026 | PNG, JPEG, WebP only (no GIF, no SVG), 5 MB, scaled to at most 512 px, always stored as WebP, no server-side crop. Images that cannot be converted are refused rather than stored as uploaded, so every picture is a small WebP. |
| 15 Dec 2026 | Replacing or removing only changes the key column; the existing nightly clean-up deletes the old file, so no delete has to be undone on a rollback. |
| 15 Dec 2026 | `PUT` / `DELETE` answer `204`; the frontend adds `?v=` after its own change; others see it after the 5-minute private cache. |

---

## 9. Implementation status

| Part | Status |
| --- | --- |
| Contract (this file) | written 15 Dec 2026 |
| Migration (V35: `avatar_key`, `logo_key` ×2) | written 15 Dec 2026 |
| Shared upload pipeline, `ImageService`, controller, Swagger group "Avatars and logos" | done 15 Dec 2026 |
| Clean-up counts the new keys | done 15 Dec 2026 |
| Tests (service rules, PostgreSQL over HTTP) | open |
| Frontend (profile, project and workspace settings, `<img>` everywhere) | not started |
