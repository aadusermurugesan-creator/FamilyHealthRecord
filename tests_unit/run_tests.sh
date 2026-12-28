#!/usr/bin/env bash
# Compiles the Android-free logic classes with the tests and runs them on the local JVM.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf build/tests && mkdir -p build/tests
javac -encoding UTF-8 -d build/tests src/com/tsi/kidsmed/logic/*.java tests/*.java
java -cp build/tests LogicTests
# An 80 MB file converted with a 48 MB heap: the conversion must not hold the file in memory.
java -Xmx48m -cp build/tests LargePhotoTest
python3 -I tests/migration_test.py build/tests tests/schema_v1.sql
