#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
jar="$(mktemp -d)/session-checks.jar"
trap 'rm -rf "$(dirname "$jar")"' EXIT
kotlinc app/src/main/java/com/example/studychrono/Session.kt app/src/main/java/com/example/studychrono/StudyData.kt tests/SessionChecks.kt -include-runtime -d "$jar"
java -jar "$jar"
