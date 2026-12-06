# Changelog

All notable changes to DevOpsQuiz are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/): MAJOR.MINOR.PATCH.

## [1.1.0] - 2026-12-06

### Added
- End-of-game review: after the result, the quiz lists every question answered incorrectly with
  the correct answer and its explanation.
- `--version` prints the application version.

### Changed
- Version constant raised to 1.1.0.

## [1.0.0] - 2026-12-06

First stable release.

### Added
- Console quiz with five categories (Linux, Git/GitHub, DevOps, Jenkins, Docker), 10 questions
  each, plus a general quiz across all categories.
- 10 random questions per game, A/B/C/D answers, score, percentage and feedback.
- Persistent high scores in `highscores.txt`; the folder is set by `QUIZ_DATA_DIR`
  (`/app/data` in Docker, a volume).
- Logs on stderr for startup, end of game, invalid input and errors (visible in `docker logs`).
- `--health` non-interactive health check, used by the pipeline and the Docker `HEALTHCHECK`.
- Five JUnit 5 tests (correct answer, incorrect answer, score, valid category, invalid input) run
  with JUnit Platform Console Standalone.
- Jenkins pipeline: javac build, JUnit tests, Docker image, health check and deployment.
- Dockerfile and Docker volume for the scores.

[1.1.0]: https://github.com/MohamadSiyam66/javaqz/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/MohamadSiyam66/javaqz/releases/tag/v1.0.0
