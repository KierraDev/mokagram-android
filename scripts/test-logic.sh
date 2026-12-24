#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
javac -encoding UTF-8 -d "$classes" \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/GhostPolicy.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/StreamerPolicy.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/MetadataStripperLogic.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/RegDateEstimator.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/MokagramJson.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/MokagramSettingsRegistry.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/MokagramPresetCodec.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/InlineEvaluator.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/QuickCommandsParser.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/MediaFingerprint.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/RegexMessageFilter.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/ScamGuard.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/AvatarShapes.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/FancyFontTransform.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/LrcParser.java \
  tests/GhostPolicyTest.java \
  tests/StreamerPolicyTest.java \
  tests/MetadataStripperTest.java \
  tests/RegDateEstimatorTest.java \
  tests/MokagramPresetTest.java \
  tests/InlineEvaluatorTest.java \
  tests/QuickCommandsTest.java \
  tests/MediaFingerprintTest.java \
  tests/RegexMessageFilterTest.java \
  tests/ScamGuardTest.java \
  tests/AvatarShapesTest.java \
  tests/FancyFontTransformTest.java \
  TMessagesProj/src/main/java/org/telegram/messenger/FourierTransform.java \
  TMessagesProj/src/main/java/org/telegram/messenger/mokagram/SongSpectrum.java \
  tests/SongSpectrumTest.java \
  tests/LrcParserTest.java
java -cp "$classes" GhostPolicyTest
java -cp "$classes" StreamerPolicyTest
java -cp "$classes" MetadataStripperTest
java -cp "$classes" RegDateEstimatorTest
java -cp "$classes" MokagramPresetTest
java -cp "$classes" InlineEvaluatorTest
java -cp "$classes" QuickCommandsTest
java -cp "$classes" MediaFingerprintTest
java -cp "$classes" RegexMessageFilterTest
java -cp "$classes" ScamGuardTest
java -cp "$classes" AvatarShapesTest
java -cp "$classes" FancyFontTransformTest
java -cp "$classes" LrcParserTest

java -cp "$classes" SongSpectrumTest
