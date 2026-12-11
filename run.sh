#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
[ -d bin ] || ./build.sh
java -cp bin com.filesystem.Main "$@"
