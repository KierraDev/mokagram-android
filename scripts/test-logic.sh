#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
javac -d "$classes" \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/GhostPolicy.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/StreamerPolicy.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/MetadataStripperLogic.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/RegDateEstimator.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/MokagramJson.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/MokagramSettingsRegistry.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/MokagramPresetCodec.java \
  tests/GhostPolicyTest.java \
  tests/StreamerPolicyTest.java \
  tests/MetadataStripperTest.java \
  tests/RegDateEstimatorTest.java \
  tests/MokagramPresetTest.java
java -cp "$classes" GhostPolicyTest
java -cp "$classes" StreamerPolicyTest
java -cp "$classes" MetadataStripperTest
java -cp "$classes" RegDateEstimatorTest
java -cp "$classes" MokagramPresetTest
