# Tests

## Overview

The project has two kinds of automated tests:

| Kind | What it checks | Needs Docker |
| --- | --- | --- |
| **Unit tests** | One class at a time, such as a calculation or the rules of a service. Other parts are replaced by mocks. | No |
| **Integration tests** | The whole application with a real PostgreSQL 16 database, often through real HTTP requests | Yes |

Integration tests start their own temporary database with [Testcontainers](https://testcontainers.com) and remove it afterwards. You don't need a database, a `.env` file or any keys, and the tests can't reach your development database.

## Running the tests

Start Docker, then run the full build:

```bash
bash ./mvnw -B clean verify
```

On Windows without Bash, use `mvnw.cmd -B clean verify`. The same build runs on GitHub for every pull request.

While you work, it is faster to run only some tests:

```bash
bash ./mvnw -B -Dtest=SomeTest test
bash ./mvnw -B -Dtest=SomeTest#someMethod test
bash ./mvnw -B -Dtest=FirstTest,SecondTest test
```

Run the full build once more before you open a pull request.

## When a test fails

1. The summary at the end of the output names the failed tests. Details are in `target/surefire-reports`.
2. If many integration tests fail at once, the application probably did not start. Look for the **first** error, because the others usually follow from it.

| Error | Usual cause |
| --- | --- |
| `Could not find a valid Docker environment` | Docker is not running. |
| `Schema validation: missing column` or `missing table` | An entity was changed without a migration. |
| `Could not resolve placeholder` | A new setting has no default and is missing in the test settings. |
| A failure in `OpenApiDocsIntegrationTest` | A new endpoint has no `@Operation` summary, or its controller has no known `@Tag`. |

## Writing tests

- **Unit test:** a plain JUnit class with Mockito. Prefer this for rules and calculations.
- **Integration test:** extend [AbstractIntegrationTest](../src/test/java/team/sprintory_backend/AbstractIntegrationTest.java). It starts the application with the `test` profile and the temporary database. Use it for queries, database rules, transactions and access checks over HTTP.
- Put the test in the same package as the class it tests.

What a new feature should cover:

- the normal case and the values that are refused
- **access**: not logged in, wrong role, not a member, an id from another project
- a completed or archived project, which must refuse changes
- two people changing the same thing at once, if the code uses a lock
- no history entry, notification or email when a change is refused

The tests use the same migrations as production, so they also check that the database matches the code.

## Outside services

Normal test runs never contact real services. The assistant uses a scripted model, and files are stored under `target/`.

Some tests run only when you ask for them:

| Test | Command | Needs |
| --- | --- | --- |
| S3 storage against a local emulator | `bash ./mvnw -B clean verify -Dsprintory.s3.integration=true` | Docker |
| S3 storage against real AWS | `bash ./mvnw -B -Dtest=S3AttachmentStorageAwsSmokeTest -Dsprintory.s3.awsSmoke=true test` | An empty test bucket in `SPRINTORY_S3_TEST_BUCKET`, `AWS_REGION` and AWS credentials |
| File migration script | `python3 -m unittest discover -s scripts -p 'test_attachments_s3_migrate.py' -v` | Python 3 |

Never run the AWS test against the production bucket. Google sign-in, GitHub, Slack, real email and the real AI model must be tried by hand with test accounts.

**Related guides:** [Local development](development.md) · [CI/CD](cd-setup.md) · [Source and test map](reference/implementation.md)
