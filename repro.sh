#!/usr/bin/env bash
# Builds the Boot JAR with Gradle, runs it in proxy mode and in AspectJ mode, and compares the woven classes.
# Usage: ./repro.sh [boot version]     Needs JDK 21 or later and curl. PORT overrides the default 18080.
set -euo pipefail
cd "$(dirname "$0")"
PORT=${PORT:-18080}
BIN=${JAVA_HOME:+$JAVA_HOME/bin/}
pid=
stop() { if [ -n "$pid" ]; then kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; pid=; fi; }
trap stop EXIT

./gradlew --quiet clean bootJar ${1:+-PbootVersion=$1}
echo "Built build/libs/app.jar with: $(unzip -Z1 build/libs/app.jar | sed -n 's|BOOT-INF/lib/\(spring-boot-[0-9].*\)\.jar|\1|p; s|BOOT-INF/lib/\(spring-security-aspects.*\)\.jar|\1|p' | tr '\n' ' ')"

mkdir -p build/run
cd build/run # the weaver dumps to ./_ajdump

run() { # profile, extra JVM arguments
  local profile=$1; shift
  echo; echo "== $profile: java ${*:+$* }-jar ../libs/app.jar --spring.profiles.active=$profile"
  "${BIN}java" "$@" -jar ../libs/app.jar --spring.profiles.active="$profile" --server.port="$PORT" >"$profile.log" 2>&1 &
  pid=$!
  for _ in $(seq 60); do
    grep -q 'Started DemoApplication' "$profile.log" && break
    kill -0 "$pid" 2>/dev/null || { cat "$profile.log"; exit 1; }
    sleep 0.5
  done
  grep -q 'Started DemoApplication' "$profile.log" || { cat "$profile.log"; exit 1; }
  for path in method/pre-authorize class/pre-authorize class/post-authorize 'class/pre-filter?values=a,b' class/post-filter class/secured; do
    status=$(curl -s -o body -w '%{http_code}' -u user:password "http://localhost:$PORT/$path")
    [ "$status" = 200 ] && body=$(cat body) || body=
    printf '/%-28s %s %s\n' "$path" "$status" "$body"
  done
  stop
}

run proxy
run aspectj -javaagent:../libs/aspectjweaver.jar

echo; echo "== Classes dumped by the weaver: before vs after"
for class in PreAuthorizeOnMethod PreAuthorizeOnClass PostAuthorizeOnClass PreFilterOnClass PostFilterOnClass SecuredOnClass; do
  before=_ajdump/_before/demo/$class.class after=_ajdump/demo/$class.class
  if cmp -s "$before" "$after"; then result=IDENTICAL; else result=woven; fi
  printf '%-22s %-10s %s -> %s bytes\n' $class $result $(wc -c <"$before") $(wc -c <"$after")
done
echo; echo "== PreAuthorizeOnClass after weaving"
"${BIN}javap" -c -p _ajdump/demo/PreAuthorizeOnClass.class
