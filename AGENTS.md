# Perseid repository instructions

- Start from up-to-date `main`. Keep one small task per branch and pull request.
- Name branches for the change using `type/short-topic` with `feat/`, `fix/`, `perf/`, `test/`, `ci/`, `docs/`, or `chore/`. Use descriptive change names in branch names, commits, pull requests, and docs.
- Write Conventional Commit-style pull request titles, for example `test: add UI and integration tests on five Android versions`. Keep the description short and state what changed, why, and how it was tested.
- Keep test code, fixtures, benchmarks, and CI configuration in Git. Put test results in the pull request description and keep generated test artifacts out of Git.
- Run the five-emulator matrix for release verification. Pull requests run API 36 instrumentation and require only `Android checks` to merge.
- Always write reports in English, even if earlier messages were in another language.
- For small fixes with a clear request, don't ask for plan approval. Do the work, run the checks, open the PR and stop. Ask for approval only for large changes, new dependencies or real decisions.

See [CONTRIBUTING.md](CONTRIBUTING.md) for build and release commands.
