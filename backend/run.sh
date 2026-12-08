#!/usr/bin/env bash
# Start the backend with a JDK that is compatible with Lombok 1.18.x.
# This machine defaults to Java 27, which Lombok cannot process; the project
# targets Java 21. Override with JAVA_HOME if you already use a compatible JDK.
set -e

if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/javac" ]; then
  for candidate in /usr/lib/jvm/java-21-openjdk /usr/lib/jvm/java-17-openjdk; do
    if [ -x "$candidate/bin/javac" ]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
fi

echo "Using JAVA_HOME=${JAVA_HOME:-<system default>}"
exec mvn spring-boot:run "$@"
