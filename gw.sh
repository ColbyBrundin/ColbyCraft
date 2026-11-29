#!/bin/sh
# Runs the Gradle wrapper with JDK 25 and the Windows certificate store, which
# the wrapper's own download (before the daemon starts) also needs.
export JAVA_HOME="/c/Users/Colby Brundin/.jdks/jdk-25.0.3+9"
export GRADLE_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT"
cd "$(dirname "$0")" && exec ./gradlew "$@"
