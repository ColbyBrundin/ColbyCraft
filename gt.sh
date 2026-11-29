#!/bin/sh
# Builds and runs the game tests, printing only compile errors and test results.
cd "$(dirname "$0")" && ./gw.sh build --console=plain "$@" 2>&1 \
  | grep -E "error:|warning: \[|GAME TESTS|tests passed|required test|failed|FAILED|BUILD|Exception in|Caused by|at com\.colbycraft|\] \[.*\] test|Test .* failed" \
  | grep -v "Services\|authlib\|PKIX\|certpath\|SSLHandshake\|ValidatorException\|certificate_unknown" | head -60
