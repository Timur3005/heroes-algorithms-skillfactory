#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"
mkdir -p build
scratch=$(mktemp -d "$PWD/build/check.XXXXXX")
trap 'rm -r -- "$scratch"' EXIT
mkdir "$scratch/classes" "$scratch/tests"

starter_url='https://lms.skillfactory.ru/asset-v1:skillfactory+MIFIDEV-1sem+JUN2025+type@asset+block@%D0%9F%D1%80%D0%BE%D0%B5%D0%BA%D1%82_%D1%81%D1%82%D1%83%D0%B4%D0%B5%D0%BD%D1%82%D0%B0.zip'
library="$scratch/heroes_task_lib.jar"
curl --fail --location --silent --show-error --retry 2 --max-time 60 \
  "$starter_url" --output "$scratch/starter.zip"
printf '%s  %s\n' f592a24e1a43f1f08465df8ec2f71048cfcf4acc97fe75375938d34d5114d3af "$scratch/starter.zip" |
  shasum -a 256 --check
unzip -p "$scratch/starter.zip" heroes_student_task/libs/heroes_task_lib-1.0-SNAPSHOT.jar > "$library"

javac --release 17 -encoding UTF-8 -cp "$library" -d "$scratch/classes" src/programs/*.java
(
  cd "$scratch/classes"
  jar --create --no-manifest --date=2026-01-01T00:00:00Z --file "$scratch/obf.jar" programs/*.class
)
javac --release 17 -encoding UTF-8 -cp "$scratch/obf.jar:$library" -d "$scratch/tests" tests/*Test.java
test_classpath="$scratch/tests:$scratch/obf.jar:$library"
java -ea -cp "$test_classpath" ArmyAlgorithmsTest
java -ea -cp "$test_classpath" programs.BoardAlgorithmsTest
mv "$scratch/obf.jar" build/obf.jar
printf '%s\n' 'Готово: build/obf.jar'
