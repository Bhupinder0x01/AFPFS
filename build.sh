#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
mkdir -p bin lib
javac -encoding UTF-8 -d bin $(find src -name "*.java")
echo "Compiled into bin/"

# The MySQL JDBC driver is only needed when the program RUNS (the code compiles against java.sql only).
# Fetch it once if lib/ has no jars yet; the app still runs without it, just without the database features.
if ! ls lib/*.jar >/dev/null 2>&1; then
    ./get-driver.sh || echo "Note: MySQL driver not downloaded - run ./get-driver.sh later to turn on logs, versions, trash and settings."
fi
