# Review a problem and verify judging

[Tiếng Việt](problem-review.md) | English

Start the [Judge Server](judge-server.en.md), [backend](../backend/README.en.md), and [frontend](../frontend/README.en.md). Register two local accounts, one author and one reviewer. To provision the first reviewer in the dedicated Compose development database, register an account named `reviewer` and run this from the repository root.

```bash
docker compose -f infra/compose.yml exec -T postgres psql -U codeforge -d codeforge -v ON_ERROR_STOP=1 -c "UPDATE users SET role = 'PROBLEM_MANAGER' WHERE username = 'reviewer';"
```

Confirm the result is `UPDATE 1`, then sign in again as the reviewer.

1. As the author, open the authored problems page and create an A + B problem. Add a sample `2 3` → `5` and a hidden case `10 20` → `30`. Save and submit for review.
2. As the reviewer, filter for pending problems, open the draft, and approve it. To exercise rejection, reject it with a note first, then switch to the author account to make changes and resubmit.
3. Open the practice list in a private browser window. Confirm the published problem appears and its detail page shows only the sample.
4. Sign in as the author. Submit a solution that prints the sum and confirm `AC`. Submit a solution that always prints `5` and confirm `WA` on the hidden case.

## API and error handling

| Action | Endpoint |
| --- | --- |
| Create a draft | `POST /api/problems` |
| Add a test case | `POST /api/problems/{id}/test-cases` |
| Submit for review | `POST /api/problems/{id}/submit-review` |
| Approve or reject | `POST /api/problems/{id}/approve` or `POST /api/problems/{id}/reject` with a `reviewNote` for rejection |
| Check sync status | `GET /api/problems/{id}/test-cases/status` |
| Retry sync | `POST /api/problems/{id}/test-cases/sync` |

Problem Managers need another reviewer for their own problems. Admins can approve their own drafts directly. If snapshot writing fails during approval, the API returns `503` and the problem keeps its previous state. Fix the storage setup and retry approval. If a manual sync returns `429`, wait the number of seconds in `Retry-After` before trying again. See the [system architecture](architecture.md) for snapshot selection during judging.
