#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/com/mobilepilot/agent
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out" "$src/DirectControls.java" "$src/Commands.java" "$src/TurnGate.java" tests/flows/*.java
java -cp "$out" com.mobilepilot.agent.FlowChecks
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out/turns" "$src/LiveSession.java" "$src/Commands.java" "$src/TurnGate.java" "$src/VisionProtocol.java" "$src/SpeechClip.java" tests/turns/*.java
java -cp "$out/turns" com.mobilepilot.agent.SessionChecks
java -cp "$out/turns" com.mobilepilot.agent.ProtocolChecks
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out/engine" "$src/ScreenFlow.java" "$src/SpokenRequest.java" "$src/TaskRequest.java" "$src/ChatRows.java" "$src/AgentDecision.java" "$src/ScreenRules.java" "$src/TextIntent.java" "$src/SearchPolicy.java" "$src/CloudBudget.java" "$src/Commands.java" tests/engine/*.java
java -cp "$out/engine" com.mobilepilot.agent.EngineChecks
java -cp "$out/engine" com.mobilepilot.agent.TaskChecks
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out/perf" "$src/CapturePolicy.java" "$src/PerformanceStats.java" tests/perf/*.java
java -cp "$out/perf" com.mobilepilot.agent.PerformanceChecks
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out/local" "$src/Commands.java" "$src/SpokenRequest.java" "$src/LocalVoice.java" tests/local/*.java
java -cp "$out/local" com.mobilepilot.agent.LocalChecks
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$out/engine" -d "$out/tasks" "$src/CommunicationTask.java" tests/turns/JSONObject.java tests/turns/JSONArray.java tests/flows/Rect.java tests/tasks/*.java
java -cp "$out/tasks:$out/engine" com.mobilepilot.agent.WorkflowChecks
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$out/engine" -d "$out/cloud" "$src/CloudPolicy.java" "$src/LiveMediaProtocol.java" "$src/LiveUtterance.java" tests/cloud/CloudChecks.java
java -cp "$out/cloud:$out/engine" com.mobilepilot.agent.CloudChecks
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$out/cloud:$out/engine" -d "$out/planner" "$src/OpenAIPlanner.java" tests/turns/JSONObject.java tests/turns/JSONArray.java tests/turns/SystemClock.java tests/planner/*.java
java -cp "$out/planner:$out/cloud:$out/engine" com.mobilepilot.agent.PlannerChecks
node --test backend/test/*.test.mjs
