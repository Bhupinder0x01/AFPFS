#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
[ -d bin ] || ./build.sh

# classpath separator: ':' on macOS/Linux, ';' for Java under Windows shells (Git Bash, MSYS, Cygwin)
SEP=":"
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";" ;; esac

java -cp "bin${SEP}lib/*" com.filesystem.Main "$@"
