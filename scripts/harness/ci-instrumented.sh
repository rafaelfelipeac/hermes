#!/usr/bin/env bash
set -eo pipefail
mkdir -p .superpowers
./hermes verify --instrumented 2>&1 | tee .superpowers/instrumented.txt
./hermes review --profile instrumented 2>&1 | tee -a .superpowers/instrumented.txt
