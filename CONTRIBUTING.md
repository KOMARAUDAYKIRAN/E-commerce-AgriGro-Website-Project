# Contributing to AgriGro

Thank you for your interest in AgriGro (AgriBazaar), an open-source agricultural marketplace built with Java 21, Spring Boot, MySQL, HTML/CSS/JavaScript and React. We welcome focused improvements to the maintained marketplace, tests, accessibility, security and documentation.

Read the [README](README.MD) and [Code of Conduct](CODE_OF_CONDUCT.md) first.

## Before you begin

- Look at the [issue tracker](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/issues) and [pull requests](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/pulls) for prior work. Describe the current behavior, expected behavior and acceptance criteria before making substantial changes.
- The recommended test environment is Docker Engine with Compose v2.24+, Git and private environment configuration. For local development outside Docker, use Java 21, Maven, MySQL 8.4 and Node 22. Follow [Deployment readiness](DEPLOYMENT_READINESS.md) for database initialization and credentials; no default admin account is provided.
- Keep real user information, secrets, database backups, API tokens and uploaded customer files out of Git. Use synthetic test fixtures.

## Development workflow

1. Fork the repository on GitHub and clone your fork.

   ```sh
   git clone https://github.com/YOUR_USERNAME/E-commerce-AgriGro-Website-Project.git
   cd E-commerce-AgriGro-Website-Project
   git remote add upstream https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project.git
   git fetch upstream
   git switch -c feature/your-change upstream/main
   ```

2. Follow the README quick start to run a fresh, disposable local environment.
3. Implement a small focused change against current main, adding or updating tests for behavior changes.
4. Run the relevant checks. From the repository root:

   ```sh
   node --test agriBazzar-frontend/tests/*.test.cjs
   python3 -m unittest discover -s deploy -p test_launch_ops.py
   ```

   For backend changes, use a configured test MySQL database and run `mvn verify` from `agriBazaar-backend/`. For administration changes, run `npm ci`, `npm test -- --watchAll=false --runInBand --testPathPattern=adminApi.test.js` and `npm run build` from `admin-dashboard/`. Repeat relevant marketplace flows in a disposable staging instance; do not run test scripts against a live customer database.
5. Inspect `git diff` and `git status`. Stage only intentional changes, commit and push to your fork.

   ```sh
   git add path/to/changed-file
   git commit -m "feat: describe the change"
   git push -u origin feature/your-change
   ```

## Code guidelines

- Keep authorization, ownership and input validation on the backend. Never disable authentication to work around a frontend issue.
- Keep controllers thin and business logic in services; use clear Java naming and focused tests.
- Prefer the maintained REST, static browser and React gateway architecture. Avoid reintroducing obsolete JSP/demo paths or hardcoded endpoints/credentials.
- Use accessible, responsive controls and preserve keyboard navigation. Avoid unsafe DOM insertion.
- Document database changes with reviewed migrations and a recovery plan. Never use destructive schema updates on existing data.
- Do not claim externally integrated services, live data, payments or production readiness without verification.

## Commit conventions

| Prefix | Use |
| --- | --- |
| `feat:` | New functionality |
| `fix:` | Bug fix |
| `docs:` | Documentation |
| `style:` | Formatting only |
| `refactor:` | Internal restructuring |
| `test:` | Tests |
| `chore:` | Maintenance |

## Pull request process

- Target `main`. Rebase or merge current upstream changes before requesting review; do not force-push other contributors' branches.
- Link the relevant issue (use `Closes #number` only if the PR fully resolves it). Describe the change, verification steps, screenshots for UI changes, and any migrations or limitations.
- Review the diff for accidental build output, generated data, configuration or credentials. Keep existing contributor attribution.
- Wait for applicable GitHub Actions checks. Address review feedback and avoid merging conflicting or unverified changes.
- Report security vulnerabilities privately via [SECURITY.md](SECURITY.md).

## Contact

Repository maintainer: [Uday Kiran Komara](https://github.com/KOMARAUDAYKIRAN). Prior contributor Venkat is acknowledged in the original contribution guide and project history.

For ordinary project discussions, use GitHub issues. For private vulnerability reports, use the contact in SECURITY.md.
