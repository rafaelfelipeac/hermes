#!/usr/bin/env bash
set -eo pipefail
mkdir -p .superpowers
./hermes verify --full 2>&1 | tee .superpowers/full.txt
./hermes review --profile full 2>&1 | tee -a .superpowers/full.txt
