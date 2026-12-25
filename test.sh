#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
jar="${JSON_JAR:-$tmp/json.jar}"
if [[ -z "${JSON_JAR:-}" ]]; then
  curl -fsSL https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar -o "$jar"
fi
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $jar" | sha256sum -c -
apk="${1:-app/build/outputs/apk/debug/app-debug.apk}"
if [[ ! -f "$apk" ]]; then
  if [[ $# -gt 0 ]]; then echo "Missing APK: $apk" >&2; exit 1; fi
  apk="$tmp/fixture.apk"
  echo "DistributionTest uses synthetic transfer data"
  head -c 250000 /dev/urandom > "$apk"
fi
javac -encoding UTF-8 -cp "$jar" -sourcepath app/src/main/java -d "$tmp/classes" tests/*.java
n=0
for f in tests/*Test.java; do
  java -ea -Dtest.apk="$apk" -cp "$tmp/classes:$jar" "ru.brigada.work.$(basename "$f" .java)"
  n=$((n+1))
done
echo "Passed: $n"
