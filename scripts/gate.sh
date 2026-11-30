#!/usr/bin/env bash
# Quality gate shared by humans, Claude agents and CI.
#   scripts/gate.sh fast [test-filter...]  compile + ktlint + detekt + unit tests (optionally filtered)
#   scripts/gate.sh full                   everything CI and the release check: + lintDebug, R8 release build,
#                                          androidTest compile, and the firestore.rules tests (emulator)
#   scripts/gate.sh rules                  the firestore.rules tests only (run after any change to firestore.rules)
#   scripts/gate.sh coverage               unit-test coverage of :app and :core:model (Kover HTML + XML report)
# Examples:
#   scripts/gate.sh fast 'com.joaoeoneves.fintrack.ui.recurring.*'
#   scripts/gate.sh full
set -euo pipefail
cd "$(dirname "$0")/.."

mode="${1:-fast}"
shift || true

case "$mode" in
  fast)
    filters=()
    for f in "$@"; do filters+=(--tests "$f"); done
    # JVM-module tests only run unfiltered: a --tests filter matching nothing fails the task.
    jvm_tests=()
    [ ${#filters[@]} -eq 0 ] && jvm_tests+=(:core:model:test)
    ./gradlew --continue ktlintCheck detekt testDebugUnitTest "${jvm_tests[@]}" "${filters[@]}"
    ;;
  full)
    status=0
    ./gradlew --continue ktlintCheck detekt testDebugUnitTest :core:model:test lintDebug \
      assembleRelease compileDebugAndroidTestKotlin :baselineprofile:assemble || status=$?
    scripts/rules-test.sh || status=$?
    exit "$status"
    ;;
  rules)
    scripts/rules-test.sh
    ;;
  coverage)
    ./gradlew :app:koverHtmlReportCoverage :app:koverXmlReportCoverage
    echo "Coverage report: app/build/reports/kover/htmlCoverage/index.html"
    ;;
  *)
    echo "usage: $0 fast [test-filter...] | full | rules | coverage" >&2
    exit 2
    ;;
esac
