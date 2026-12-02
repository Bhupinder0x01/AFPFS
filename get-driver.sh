#!/usr/bin/env bash
# Downloads the MySQL JDBC driver (MySQL Connector/J) into lib/.
# This is the only external library AFPFS needs.
set -e
cd "$(dirname "$0")"
mkdir -p lib

VERSION="8.4.0"
JAR="mysql-connector-j-$VERSION.jar"
URL="https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/$VERSION/$JAR"

if [ -s "lib/$JAR" ]; then
  echo "MySQL driver already present: lib/$JAR"
  exit 0
fi

echo "Downloading $JAR ..."
if command -v curl >/dev/null 2>&1; then
  curl -fL --silent --show-error -o "lib/$JAR.part" "$URL" || FAILED=1
elif command -v wget >/dev/null 2>&1; then
  wget -q -O "lib/$JAR.part" "$URL" || FAILED=1
else
  echo "Need curl or wget to download the driver." >&2
  FAILED=1
fi

if [ -n "$FAILED" ]; then
  rm -f "lib/$JAR.part"
  echo "Download failed. Download the jar by hand from:" >&2
  echo "  $URL" >&2
  echo "(or https://dev.mysql.com/downloads/connector/j/ -> 'Platform Independent') and put it in lib/" >&2
  exit 1
fi
mv "lib/$JAR.part" "lib/$JAR"
echo "MySQL driver ready: lib/$JAR"
