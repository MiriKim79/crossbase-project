#!/bin/sh
# Compile server/*.java + qa/Bench.java + scripts/*.java into scripts/out, then run Experiment from the repository root.
set -eu
cd "$(dirname "$0")/.."
JAVA=java
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then JAVA="$JAVA_HOME/bin/java"; fi
if ! "$JAVA" -m jdk.compiler/com.sun.tools.javac.Main --release 17 -version >/dev/null 2>&1; then
    echo "JDK 17 or newer required. Install a JDK (not just a JRE) and set JAVA_HOME or add java to PATH." >&2
    exit 1
fi
mkdir -p scripts/out
"$JAVA" -m jdk.compiler/com.sun.tools.javac.Main --release 17 -encoding UTF-8 -d scripts/out server/*.java qa/Bench.java scripts/*.java
exec "$JAVA" -cp scripts/out Experiment "$@"
