#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
mkdir -p build

classpath=build
for j in lib/*.jar; do
    classpath="$classpath:$j"
done

compiler=(javac)
if ! command -v javac >/dev/null; then
    compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
fi
"${compiler[@]}" -encoding UTF-8 -cp "$classpath" -d build src/domain/*.java src/application/*.java \
    src/adapters/*.java src/adapters/http/*.java src/adapters/out/*.java src/infrastructure/*.java
exec java -cp "$classpath" infrastructure.Main "${1:-app.properties}"
