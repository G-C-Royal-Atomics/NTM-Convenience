#!/usr/bin/env sh
# Gradle startup script for UN*X (с fallback на системный gradle, если gradle-wrapper.jar отсутствует)
APP_HOME=$(cd "${APP_HOME:-$(dirname "$0")}" && pwd -P)
JAR_PATH="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"

if [ -f "$JAR_PATH" ]; then
    exec java $GRADLE_OPTS -classpath "$JAR_PATH" org.gradle.wrapper.GradleWrapperMain "$@"
elif command -v gradle >/dev/null 2>&1; then
    exec gradle "$@"
else
    echo "ERROR: gradle-wrapper.jar not found and system 'gradle' is not installed." >&2
    echo "Install Gradle 8.10.2 or run 'gradle wrapper --gradle-version 8.10.2' once with internet access." >&2
    exit 1
fi
