#!/bin/sh
set -eu
cd "$(dirname "$0")"
JAVA=java
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then JAVA="$JAVA_HOME/bin/java"; fi
if ! "$JAVA" -m jdk.compiler/com.sun.tools.javac.Main --release 17 -version >/dev/null 2>&1; then
    echo "JDK 17 or newer required. Install a JDK (not just a JRE) and set JAVA_HOME or add java to PATH." >&2
    exit 1
fi
mkdir -p out
"$JAVA" -m jdk.compiler/com.sun.tools.javac.Main --release 17 -encoding UTF-8 -d out ./*.java
exec "$JAVA" -cp out LocalServer "$@"
