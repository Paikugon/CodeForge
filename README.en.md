# CodeForge

[Tiếng Việt](README.md) | English

CodeForge is an Online Judge capstone project for practicing programming and judging submissions automatically. It combines a React and TypeScript frontend, a Java 21 Spring Boot API, PostgreSQL, and QingDaoU Judge Server/Judger for sandboxed code execution.

## Quick start

1. Start the [Judge Server](docs/judge-server.en.md).
2. Start PostgreSQL, configure the environment, and run the [backend](backend/README.en.md) on port 8081.
3. Start the [frontend](frontend/README.en.md) and open the URL printed by Vite, typically `http://localhost:5173`.

See the [system architecture](docs/architecture.md) for the judging and snapshot flow.

## Problem authoring

Sign in to create a draft, add test cases, and submit it for review. Published problems appear in the practice list. See the [review workflow and API](docs/problem-review.en.md).

## Sources and Acknowledgments

CodeForge integrates open-source components from **QingDaoU OnlineJudge**:

- [QingDaoU/OnlineJudge](https://github.com/QingDaoU/OnlineJudge): the original OnlineJudge project and the judging ecosystem used by CodeForge.
- [QingDaoU/JudgeServer](https://github.com/QingDaoU/JudgeServer): the HTTP service wrapping the judging engine.
- [QingDaoU/Judger](https://github.com/QingDaoU/Judger): the execution engine and sandbox.
- [QingDaoU/OnlineJudgeDeploy](https://github.com/QingDaoU/OnlineJudgeDeploy): Docker deployment configuration on which the project's separate deployment repository is based.

Thanks to QingDaoU for developing and sharing these open-source judging components. The Judge Server setup is adapted from QingDaoU’s deployment configuration for this project.

When using or redistributing upstream components, consult the licenses and copyright notices in their respective repositories.
