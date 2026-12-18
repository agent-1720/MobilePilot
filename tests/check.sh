#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/com/mobilepilot/agent
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out" "$src/DirectControls.java" "$src/Commands.java" "$src/TurnGate.java" tests/flows/*.java
java -cp "$out" com.mobilepilot.agent.FlowChecks
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out/turns" "$src/LiveSession.java" "$src/Commands.java" "$src/TurnGate.java" tests/turns/*.java
java -cp "$out/turns" com.mobilepilot.agent.SessionChecks
