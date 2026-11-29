#!/usr/bin/env bash
# PROTOTYPE (throwaway): diff each renderer's output against the expected files
# (expected/ = today's skill output for org.acme/shop; pom-full adds inbound-kafka by hand,
# since the Kafka step has no script yet).
set -u
cd "$(dirname "$0")"
rx=inbound-http-jsonapi/src/main/java/org/acme/shop/feature/example/ExampleReceiver.java
for lang in ts kotlin mustache-ts mustache-jvm; do
  for pair in "none:pom-none.xml:ExampleReceiver-plain.java" "full:pom-full.xml:ExampleReceiver-validation.java"; do
    IFS=: read -r set pom rcv <<<"$pair"
    for f in "pom.xml:$pom" "$rx:$rcv"; do
      IFS=: read -r got want <<<"$f"
      if diff -u "expected/$want" "out/$lang/$set/$got" >/dev/null 2>&1; then
        echo "OK    $lang/$set/$(basename "$got")"
      else
        echo "DIFF  $lang/$set/$(basename "$got")"; diff -u "expected/$want" "out/$lang/$set/$got" | head -30
      fi
    done
  done
done
