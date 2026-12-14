# ADR-007: Build and test in a Docker container

**Status:** Accepted
**Date:** 2026-12-13

## Context
The jobs run on Linux with Java 17. We develop on Windows, where Hadoop's local mode needs extra native files, and our installed default is Java 21.

## Decision
`docker compose run --rm build` compiles, tests and packages the project in a container with Maven and Java 17. The build refuses to run on any other Java version.

## Consequences
- Both team members get the same build, and it matches the Java version of the cluster.
- The jobs can be tested locally, without paying for a cluster.
- Docker must be installed and running.

## Alternatives considered
- **Hadoop installed on Windows:** needs unofficial native files (`winutils`), set up again on each machine.
- **WSL:** works too, but each machine needs its own Java and Maven setup.
- **Testing only on EMR:** every test run costs money and takes minutes to start.

**Revisit if** a team member cannot run Docker.
