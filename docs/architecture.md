# CodeForge System Architecture

CodeForge is an online judge for programming practice. Its React frontend calls a Java 21 Spring Boot API. PostgreSQL stores accounts, problems, test cases, and submissions. The backend coordinates execution through QingDaoU Judge Server and supplies test cases through a shared filesystem.

## System overview

```mermaid
flowchart TD
    Browser["React + TypeScript frontend"]
    API["Spring Boot API"]
    Executor["Backend judge workers"]
    DB[("PostgreSQL")]
    Files[("Test case snapshots on the host")]
    Judge["QingDaoU Judge Server"]

    Browser -->|"/api over HTTP"| API
    API -->|"Read and write application data"| DB
    Executor -->|"Read and update submissions"| DB
    API -->|"Write test case snapshots"| Files
    API -->|"Run code with inline input"| Judge
    Executor -->|"Judge code with a snapshot ID"| Judge
    Judge -->|"Read-only /test_case mount"| Files
```

| Directory | Responsibility |
| --- | --- |
| `frontend/` | React and TypeScript UI. React Router handles navigation, TanStack Query manages API data, and i18next provides Vietnamese and English text. Vite proxies `/api` during local development. |
| `backend/` | REST controllers, Spring Security, domain services, JPA repositories, the Judge Server HTTP client, and workers that claim submissions from PostgreSQL. Backend packages follow features such as `problem`, `testcase`, `submission`, and `user`. |
| `infra/` | PostgreSQL Compose configuration for local development. |
| `worker/` | Reserved for a separate worker. Submission judging currently runs inside the Spring Boot process. |
| `docs/` | Architecture, Judge Server setup, and problem review documentation. |

## Data and state

Flyway migrations under `backend/src/main/resources/db/migration/` define the PostgreSQL schema. Hibernate validates the schema on startup. The optional `dev-seed` profile adds development fixtures through Flyway.

```mermaid
erDiagram
    USERS o|--o{ PROBLEMS : authors
    USERS o|--o{ SUBMISSIONS : submits
    PROBLEMS ||--o{ TEST_CASES : contains
    PROBLEMS ||--o{ SUBMISSIONS : receives
    PROBLEMS ||--o{ PROBLEM_TAGS : has
    TAGS ||--o{ PROBLEM_TAGS : labels
```

- **Problem state** tracks authoring and publication with `DRAFT`, `PENDING_REVIEW`, `REJECTED`, `PUBLISHED`, and `DISABLED`. The current API provides transitions for review and publication. `DISABLED` is represented in the schema and status filters. Disable and restore operations are still pending. Problems also store the active test case directory and active Special Judge source.
- **Test case sync state** tracks filesystem preparation with `PENDING`, `SYNCED`, and `FAILED`, plus the timestamp of the latest attempt.
- **Submission state** tracks processing with `PENDING`, `JUDGING`, `COMPLETED`, and `FAILED`. A verdict such as `AC`, `WA`, `TLE`, `MLE`, `RE`, `CE`, or `SE` describes the evaluation outcome. Submissions store diagnostics and the snapshot ID selected when judging starts.

## Problem authoring and test case snapshots

An authenticated user creates a draft and adds at least one test case before submitting it for review. Rejection records a reason and lets the author revise and resubmit. Approval writes a test case snapshot before publishing the problem. The public practice list shows published problems. See the [problem review guide](problem-review.en.md).

Test case mutations persist in PostgreSQL. For published problems, an after-commit listener triggers synchronization. Changes to Special Judge configuration also mark the problem for synchronization. The snapshot service writes the input and output files and the Judge Server's `info` file under a fresh `codeforge_<problemId>_<UUID>` directory. It updates the active directory and Special Judge source after the files are written.

A failed sync can leave database edits pending while the previous active snapshot continues to serve submissions. For a published problem, its author or a problem manager or admin can retry through the test case API. Managers and admins can also sync unpublished problems. A manual retry during the cooldown returns HTTP `429` with `Retry-After`. An I/O failure during approval returns HTTP `503` and rolls back publication and the sync attempt metadata. The reviewer can retry approval. Cleanup preserves a snapshot while it is active or while a submission in a state other than `COMPLETED` still references it.

## Submission judging

```mermaid
sequenceDiagram
    participant UI as Frontend
    participant API as Submission API
    participant DB as PostgreSQL
    participant Job as Backend judge worker
    participant Judge as Judge Server

    UI->>API: POST /api/submissions
    API->>DB: Save submission as PENDING
    API-->>UI: Return submission record
    Job->>DB: Lock next due row, select active snapshot and commit JUDGING
    Job->>Judge: POST /judge with snapshot ID and execution limits
    Judge-->>Job: Return execution result
    Job->>DB: Save verdict or failure
    UI->>API: Poll GET /api/submissions/{id} until terminal state
```

The API requires an active snapshot when accepting a submission. When the queued job starts, it locks the problem row, selects the then-active snapshot, and records the directory ID with the `JUDGING` transition. This keeps an in-flight run tied to its selected files even if a newer snapshot becomes active. Each worker polls PostgreSQL after finishing its previous request. It claims one due row using `FOR UPDATE SKIP LOCKED` and releases the locks before calling Judge Server. Run Code remains synchronous.

### Queue configuration

| Environment variable | Default | Effect |
|---|---:|---|
| `JUDGE_WORKERS` | 1 | Concurrent submission requests per backend instance |
| `JUDGE_POLL_INTERVAL_MS` | 500 | Delay between polls for each worker |
| `JUDGE_MAX_ATTEMPTS` | 3 | Total attempts including interrupted attempts |
| `JUDGE_RETRY_DELAY_MS` | 5000 | First retry delay, subsequent delays use three times this value |
| `JUDGE_LEASE_SECONDS` | 360 | Must exceed the sum of connect and read timeouts |
| `JUDGE_RECOVERY_INTERVAL_MS` | 10000 | Interval between expired lease checks |

Transport failures and HTTP 5xx responses trigger retries on the same submission. Verdicts are final. Other request failures and exhausted attempts become `FAILED`. Each attempt selects the active snapshot again. Stop all legacy backend instances before applying V32 because the migration requeues legacy `JUDGING` rows.

For a one-off run, `POST /api/problems/{id}/run` sends user input inline and returns the Judge Server result within the request. This flow creates no submission record. Both execution paths support C++, Java, and Python. The backend authenticates to the Judge Server with the SHA-256 digest of the shared token in `X-Judge-Server-Token`.

## Authentication and authorization

Spring Security uses stateless bearer JWTs. Login issues a token and account passwords use BCrypt. The frontend attaches the token to API calls and routes users who must change their password to the password change screen. The backend enforces account status, password-change requirements, and permissions.

- **Public access** includes published problem browsing, eligible one-off runs, and public submission metadata. Submission source code and failed test case details are restricted to the owner.
- **Authenticated users** can submit solutions and manage their own drafts and rejected problems. Ownership and problem state also govern test case operations.
- **Problem Managers and Admins** can manage problems and review pending problems for publication. Problem Managers cannot approve or reject their own problems. Admins can publish their own drafts and manage user accounts.

## API conventions

The API is grouped under `/api` by feature, including auth, problems, nested test cases, submissions, users, and tags. List endpoints use Spring Data pagination. The problems list defaults to 20 entries per page with a maximum of 100. Clients use structured error codes for localized messages, with field errors available for validation failures.

## Local deployment and operational boundaries

| Component | Local setup |
| --- | --- |
| Frontend | Vite typically serves port `5173` and proxies `/api` to Spring Boot. [Frontend README](../frontend/README.en.md) |
| Backend | Spring Boot serves port `8081`. The bundled PostgreSQL container publishes port `5433` on loopback. [Backend README](../backend/README.en.md) |
| Judge Server | The judge publishes host port `8080` on loopback and reads `data/codeforge/test_case` through its read-only `/test_case` mount. The backend writes to the same host directory using `JUDGE_STORAGE_PATH`. [Judge Server setup](judge-server.en.md) |

Pending jobs survive backend restarts. Workers requeue expired leases while attempts remain. The Judge Server may execute a request twice after a timeout or crash. Only the current attempt token can commit a result. PostgreSQL and the snapshot directory also have separate persistence boundaries. Sync status and the active snapshot ID determine which version of test cases the judge can use. Both compilation and evaluation depend on the availability of the external Judge Server.
