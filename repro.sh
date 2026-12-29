#!/usr/bin/env bash
# Needs JDK 21+ (JAVA_HOME) and curl. Usage: ./repro.sh [security version] [framework version]
set -euo pipefail
cd "$(dirname "$0")"
SEC=${1:-7.2.1} FW=${2:-7.1.1} AJ=1.9.27 MM=1.16.0
BIN=${JAVA_HOME:?set JAVA_HOME}/bin
OUT=build/$SEC; LIB=$OUT/lib
rm -rf "$OUT/classes" "$OUT/ctw" "$OUT/_ajdump"
mkdir -p "$LIB" "$OUT/classes"
get() { # group-path artifact version
  [ -s "$LIB/$2-$3.jar" ] || curl -sSf -o "$LIB/$2-$3.jar" "https://repo.maven.apache.org/maven2/$1/$2/$3/$2-$3.jar"
}
for a in core config aspects crypto; do get org/springframework/security spring-security-$a "$SEC"; done
for a in core beans context aop expression; do get org/springframework spring-$a "$FW"; done
for a in observation commons; do get io/micrometer micrometer-$a $MM; done
get commons-logging commons-logging 1.3.5
get org/jspecify jspecify 1.0.0
for a in aspectjrt aspectjweaver aspectjtools; do get org/aspectj $a $AJ; done
CP=$(ls "$LIB"/*.jar | grep -v -e aspectjtools -e aspectjweaver | tr '\n' ':')

"$BIN/javac" -proc:none -parameters -cp "$CP" -d "$OUT/classes" src/repro/*.java
cp -R src/META-INF "$OUT/classes/"

echo "== 1. Proxy mode (Spring Security $SEC)"
"$BIN/java" -cp "$OUT/classes:$CP" repro.Repro proxy

echo; echo "== 2. AspectJ mode, load-time weaving"
ABS=$(printf %s "$CP" | tr ':' '\n' | sed "/./s|^|$PWD/|" | tr '\n' ':')
(cd "$OUT" && "$BIN/java" -javaagent:lib/aspectjweaver-$AJ.jar -cp "classes:$ABS" repro.Repro aspectj) 2>&1 | grep -v 'see also'

echo; echo "== 3. Classes dumped by the weaver: before vs after"
for c in MethodLevel ClassLevel SecuredClassLevel; do
  b=$OUT/_ajdump/_before/repro/$c.class a=$OUT/_ajdump/repro/$c.class
  if cmp -s "$b" "$a"; then r="IDENTICAL, no advice woven"; else r="changed"; fi
  echo "$c: $r ($(wc -c <"$b" | tr -d ' ') -> $(wc -c <"$a" | tr -d ' ') bytes)"
done
for c in MethodLevel ClassLevel; do
  echo; echo "-- woven $c.adminOnly()"
  "$BIN/javap" -c -p "$OUT/_ajdump/repro/$c.class" | sed -n '/ adminOnly();/,/^$/p'
done

echo "== 4. AspectJ mode, compile-time weaving (ajc, no agent)"
"$BIN/java" -cp "$LIB/aspectjtools-$AJ.jar:$CP" org.aspectj.tools.ajc.Main -showWeaveInfo -proc:none -Xlint:ignore \
  -inpath "$OUT/classes" -aspectpath "$LIB/spring-security-aspects-$SEC.jar" -cp "$CP" -d "$OUT/ctw" 2>&1 \
  | grep -v -e 'see also' -e '^[[:space:]]*$' | sed "s|$PWD/||g"
"$BIN/java" -cp "$OUT/ctw:$CP" repro.Repro aspectj

echo; echo "== 5. The other three annotations at class level: proxy mode, then AspectJ load-time weaving"
"$BIN/java" -cp "$OUT/classes:$CP" repro.OtherAnnotations proxy
echo "--"
(cd "$OUT" && "$BIN/java" -javaagent:lib/aspectjweaver-$AJ.jar -cp "classes:$ABS" repro.OtherAnnotations aspectj) 2>&1 | grep -v 'see also'
for c in PostAuthorizeClass PreFilterClass PostFilterClass; do
  cmp -s "$OUT/_ajdump/_before/repro/$c.class" "$OUT/_ajdump/repro/$c.class" && echo "$c: IDENTICAL, no advice woven" || echo "$c: changed"
done
