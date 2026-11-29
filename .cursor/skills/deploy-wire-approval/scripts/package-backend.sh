#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "$0")/../../../.." && pwd)"
java_home="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"

if [[ ! -x "$java_home/bin/java" ]]; then
  echo "Homebrew openjdk@21 not found at $java_home" >&2
  exit 1
fi

export JAVA_HOME="$java_home"
export PATH="$JAVA_HOME/bin:$PATH"

echo "JAVA_HOME=$JAVA_HOME"
java -version
cd "$root/backend"
mvn clean package
test -f target/wire-approval-engine.jar
echo "JAR: $root/backend/target/wire-approval-engine.jar"
