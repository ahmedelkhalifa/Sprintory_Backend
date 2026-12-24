# Sprintory Backend

Sprintory is a web platform for planning and running team projects. It brings together the things a team usually spreads over several tools: tasks and boards, sprints, schedules, time tracking, reports, files and team chat. An AI assistant helps the team see what to do next and what might be late.

This repository contains the **backend**: the server that stores the data, applies the rules and offers the API. The web interface (the frontend) is a separate application in its own repository.

## What Sprintory can do

- **Organise people and projects.** Workspaces, teams, projects, and roles that decide who can see and change what.
- **Plan and track work.** Tasks, subtasks, dependencies, milestones and a timeline, on a Scrum or Kanban board.
- **Run sprints.** Sprint planning, burndown, velocity and retrospectives.
- **Manage time and people.** Time logging, allocations and workload, with a warning when someone has too much to do.
- **Work together.** Comments, mentions, project chat, files, notifications and live board updates.
- **See how a project is doing.** Reports, PDF and CSV exports, a health label and an audit log.
- **Connect other tools.** GitHub, Slack, calendar apps and a one-time import from Jira.
- **Get help from the assistant.** Suggested priorities, delay warnings, summaries, and a chat that can propose changes. Nothing is changed until a person approves it.

## How it works

```mermaid
flowchart LR
  Browser["Web interface<br/>(separate repository)"] -->|REST API and live updates| Backend["Sprintory backend"]
  Backend --> DB[("PostgreSQL<br/>database")]
  Backend --> Files["File storage<br/>(local or Amazon S3)"]
  Backend --> Services["Email, GitHub, Slack,<br/>AI model"]
```

The backend is one Spring Boot application written in Java 17. It uses PostgreSQL 16 for its data, Flyway for database changes and Maven to build. Email, GitHub, Slack, S3 and the AI model are optional: the application starts without them.

## Quick start

You need **JDK 17** and **Docker**.

1. Start a local database and a test mailbox.
2. Set the required environment variables.
3. Start the application with `bash ./mvnw spring-boot:run` (on Windows: `mvnw.cmd spring-boot:run`).
4. Open <http://localhost:8080/swagger-ui.html> to see the API and try it.

The [local development guide](docs/development.md) has the exact commands for each step.

## How to read the documentation

There are three kinds of documentation. Each one answers a different question:

| Where | Answers | Use it when |
| --- | --- | --- |
| **Guides** in [`docs/`](docs/README.md) | What is this feature, who can use it and how does it work? | You are learning about the project. |
| **Reference** in [`docs/reference/`](docs/reference/README.md) | What exactly does this endpoint, field, error or setting look like? | You need an exact detail. |
| **Swagger** at `/swagger-ui.html` | What happens when I call this? | The application is running locally and you want to try a request. |

The feature guides follow the same order: a plain overview, who can do what, how it works, the rules, the main endpoints, and common errors. The last part, **For developers**, points to the code. You can stop reading before it if you only want to understand the feature.

### Path 1: I want to understand the project

You don't need to read any code for this path.

1. This page
2. [Requirements](docs/requirements.md): what the system was asked to do, and where each part is described
3. [Roles and access](docs/roles-docs.md): who can do what
4. [Workspaces](docs/workspaces-docs.md), then [Projects](docs/projects-docs.md): how everything is organised
5. [Tasks](docs/tasks-docs.md), then [Boards](docs/board-docs.md): the daily work
6. [Sprints](docs/sprints-docs.md): how a Scrum team plans its work
7. [Reports](docs/reports-docs.md) and [Project health](docs/project-health-docs.md): how progress is measured
8. [AI assistant](docs/ai-docs.md): what it suggests and why
9. [Architecture](docs/architecture.md): how the parts fit together

After that, pick any other feature from the [full list of guides](docs/README.md).

### Path 2: I want to work on the code

1. [Local development](docs/development.md): get the application running
2. [Architecture](docs/architecture.md): how the code is organised
3. [API conventions](docs/api-conventions.md): the rules every endpoint follows
4. [Roles and access](docs/roles-docs.md): how permissions are checked
5. The guide of the feature you will change, including its **For developers** part
6. That feature's page in the [reference](docs/reference/README.md)
7. [Tests](docs/integration-tests.md): how to run and write them
8. [Deployment](docs/deployment.md) and [CI/CD](docs/cd-setup.md): how a change reaches the server

### I want to…

| I want to… | Go to |
| --- | --- |
| Run the application on my computer | [Local development](docs/development.md) |
| Log in and call the API | [Authentication](docs/auth-endpoints.md), then [API conventions](docs/api-conventions.md) |
| Find an endpoint | [API reference](docs/reference/README.md) |
| Know what an error code means | [Error reference](docs/reference/errors.md) |
| Know why someone is not allowed to do something | [Roles and access](docs/roles-docs.md) |
| Find a setting or environment variable | [Configuration reference](docs/reference/configuration.md) |
| See how the database is built | [Database reference](docs/reference/database.md) |
| Find the class or test behind a feature | [Source and test map](docs/reference/implementation.md) |
| Put the application on a server | [Deployment](docs/deployment.md) |
| Connect GitHub, a calendar or Slack | [GitHub and calendar](docs/integrations-docs.md), [Slack](docs/slack-docs.md) |

## Words you will meet

| Word | Meaning |
| --- | --- |
| **Workspace** | The space of one organisation. It holds its people, teams and projects, and other workspaces can't see inside it. |
| **Team** | A named group of people in a workspace. |
| **Project** | One piece of work with its own members, roles, board and tasks. It uses either Scrum or Kanban. |
| **Scrum** | A way of working in short, fixed periods called sprints. |
| **Kanban** | A way of working with a steady flow of tasks, without sprints. |
| **Board** | The columns that show the state of each task, such as To Do, In Progress and Done. |
| **Backlog** | The ordered list of work that has not been planned yet. |
| **Sprint** | A fixed period in which a Scrum team works on chosen tasks. |
| **Points** | A team's estimate of how big a task is. |
| **Velocity** | How many points a team finishes in a sprint, on average. |
| **Milestone** | A named goal with a target date. |
| **Dependency** | A link that says one task must be finished before another. |
| **Allocation** | The share of a person's time planned for a project or task, over a period. |
| **WIP limit** | The most tasks a Kanban column should hold at once ("work in progress"). |
| **Insight** | Something the assistant noticed, such as a likely delay, with its reasons. |
| **Proposal** | A change the assistant prepared. It is only made when a person approves it. |
