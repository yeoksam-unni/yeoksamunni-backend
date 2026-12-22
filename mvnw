#!/bin/sh
# Maven Wrapper: .mvn/wrapper/maven-wrapper.properties에 적힌 Maven을 처음 한 번 받아서 실행
# 사용: ./mvnw spring-boot:run, ./mvnw test
set -e
BASE="$(cd "$(dirname "$0")" && pwd)"
URL="$(sed -n 's/^distributionUrl=//p' "$BASE/.mvn/wrapper/maven-wrapper.properties" | tr -d '\r')"
NAME="$(basename "$URL" -bin.zip)"
DIST="${MAVEN_USER_HOME:-$HOME/.m2}/wrapper/dists/$NAME"
MVN="$DIST/$NAME/bin/mvn"
if [ ! -x "$MVN" ]; then
  echo "Maven을 받아요 ($NAME)" >&2
  mkdir -p "$DIST"
  TMP="$(mktemp -d)"
  if command -v curl >/dev/null 2>&1; then curl -fsSL -o "$TMP/maven.zip" "$URL"; else wget -q -O "$TMP/maven.zip" "$URL"; fi
  unzip -q "$TMP/maven.zip" -d "$TMP"
  rm -rf "${DIST:?}/$NAME"
  mv "$TMP/$NAME" "$DIST/$NAME"
  rm -rf "$TMP"
fi
exec "$MVN" -f "$BASE/pom.xml" "$@"
