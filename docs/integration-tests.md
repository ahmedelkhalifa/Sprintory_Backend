# Tests and verification

## Test categories
Plain JUnit and Mockito cover pure calculators, service validations, controllers, parsing and integration adapters without Docker where mocks suffice. Spring context/integration tests extend AbstractIntegrationTest or import PostgresTestConfiguration; @ActiveProfiles("test") and @ServiceConnection supply a disposable PostgreSQL 16 Alpine Testcontainers DB. The dummy localhost:1 URL in test properties is a guard: no production database used. Flyway and Hibernate validate the same schema as production, dev seeder excluded. Attachment test files under target/test-attachments; local storage default. See [source and test map](reference/implementation.md).

## Standard run
~~~bash
docker info
bash ./mvnw -B clean verify
~~~
CI runs Maven verify on Ubuntu with Java 17, installs DejaVu/fontconfig for report charts and has Docker available. On Windows run mvnw.cmd. Use -Dtest=Class#method or comma separated classes to diagnose failures before rerunning full verify; never remove a failing test or report only a subset as full success. Surefire reports in target/surefire-reports. A full-context failure may cascade; identify the earliest underlying cause (e.g. missing property, migration or circular dependency) instead of debugging every subsequent context skip.

## Special environments
- FakeChatModel is scripted; use fake/off in local/CI runs, never send real project data to a provider in unit tests.
- AWS integration and actual-bucket smoke tests have explicit opt-ins. Default CI should not contact real AWS; use a dedicated empty approved test bucket for real smoke tests, not production. Read [storage guide](s3-storage-docs.md).
- Python attachment migration tests: python3 -m unittest discover -s scripts -p 'test_attachments_s3_migrate.py' -v.
- Live Slack/GitHub/OpenAI/Google/mail checks require test accounts, deliberate credentials and environment configuration; mocking does not prove a live provider works.

## What to verify on a PR
Permissions: unauthenticated/forbidden/invisible, wrong workspace or project ID, revoked member, Viewer/admin edge cases; lifecycle: complete/archive/read-only; concurrency: invariant locks; data: migration from preexisting schema plus new DB; event delivery: rollback/no publication, retries and permanent failure; API: DTO compatibility and Swagger tag/Operation coverage; UI integration: separate frontend behavior and real login. Review exact changed behavior and test output. Do not claim that a build or tests have passed unless they actually ran.
