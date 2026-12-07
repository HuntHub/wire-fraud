#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "$0")/../../../.." && pwd)"

if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
  :
elif command -v brew >/dev/null 2>&1; then
  java_home="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
  if [[ ! -x "$java_home/bin/java" ]]; then
    echo "Homebrew openjdk@21 not found at $java_home" >&2
    exit 1
  fi
  export JAVA_HOME="$java_home"
elif command -v java >/dev/null 2>&1; then
  # CI (setup-java) or system JDK — trust PATH / existing JAVA_HOME
  :
else
  echo "Java 21 required (set JAVA_HOME, install Temurin 21, or brew openjdk@21)" >&2
  exit 1
fi

export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$PATH"

echo "JAVA_HOME=${JAVA_HOME:-"(from PATH)"}"
java -version
cd "$root/backend"
mvn clean package
test -f target/wire-approval-engine.jar
echo "JAR: $root/backend/target/wire-approval-engine.jar"
