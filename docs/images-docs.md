# Avatars and logos

## Overview

People can have a profile picture, and projects and workspaces can have a logo. The pictures make it easier to recognise who and what you are looking at. They are optional; without one, the client shows its own placeholder, such as initials.

## Who can do what

| Picture | Who can see it | Who can change or remove it |
| --- | --- | --- |
| Avatar of a person | That person, and everyone who shares a workspace with them | That person |
| Logo of a project | Project members and workspace admins | Project Manager and workspace admins |
| Logo of a workspace | Workspace members | Workspace admins |

## How it works

1. The client uploads one image.
2. The server checks that it really is an image, reduces it to at most 512 pixels on the longest side and saves it as WebP. The shape is kept; the image is not cropped.
3. The new picture replaces the old one.

A picture has the same address all the time, for example `/api/v1/users/17/avatar`. Browsers may keep it for 5 minutes, so other people can see an old picture for a short time after a change.

If there is no picture, the answer is `404`. The answer is the same when you are not allowed to see it.

## Rules and limits

- An image can be at most 5 MB.
- PNG, JPEG and WebP are accepted. GIF and SVG are not.
- A project logo cannot be changed in a completed or archived project, and no logo can be changed in an archived workspace.
- Changes to pictures are not written to the audit log, and nobody is notified.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/users/{userId}/avatar` | Get a person's avatar |
| `PUT /api/v1/users/me/avatar` | Set your own avatar |
| `DELETE /api/v1/users/me/avatar` | Remove your own avatar |
| `GET /api/v1/projects/{projectId}/logo` | Get a project logo |
| `PUT /api/v1/projects/{projectId}/logo` | Set a project logo |
| `DELETE /api/v1/projects/{projectId}/logo` | Remove a project logo |
| `GET /api/v1/workspaces/{workspaceId}/logo` | Get a workspace logo |
| `PUT /api/v1/workspaces/{workspaceId}/logo` | Set a workspace logo |
| `DELETE /api/v1/workspaces/{workspaceId}/logo` | Remove a workspace logo |

Example: set your avatar. The part of the form is named `file`, and the answer is `204` without content.

```http
PUT /api/v1/users/me/avatar
Content-Type: multipart/form-data; boundary=X

--X
Content-Disposition: form-data; name="file"; filename="me.jpg"
Content-Type: image/jpeg

(content of the image)
--X--
```

All picture endpoints are in the [avatars and logos reference](reference/api/avatars-and-logos.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 403 | `ACCESS_DENIED` | Your role does not allow you to change this logo |
| 404 | `RESOURCE_NOT_FOUND` | There is no picture, or you may not see it |
| 409 | `CONFLICT` | The project is completed or archived |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived |
| 413 | `FILE_TOO_LARGE` | The image is larger than 5 MB |
| 415 | `FILE_TYPE_NOT_ALLOWED` | The file is not a PNG, JPEG or WebP image |

## For developers

- **Where the rules are:** [ImageService](../src/main/java/team/sprintory_backend/attachment/services/ImageService.java), with the endpoints in [ImageController](../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java). Images are stored in the same place as [attachments](attachments-docs.md).
- **Changing the picture:** the storage keys on users, projects and workspaces are changed only by their own update queries (`setAvatarKey`, `setLogoKey`). Saving one of these entities for another reason therefore never brings back an old picture.
- **Old pictures** are not deleted immediately. The nightly clean-up removes files that nothing refers to any more.

**Related guides:** [Task attachments](attachments-docs.md) · [File storage](s3-storage-docs.md) · [Workspaces](workspaces-docs.md) · [Projects](projects-docs.md)
