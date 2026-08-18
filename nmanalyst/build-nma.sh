#!/usr/bin/env bash
# build-nma.sh — compile / test the CAVER Analyst suite from the command line.
# Requires a GENUINE JDK 1.8 (Lombok cannot run as an annotation processor on
# JDK 9+). Selects JDK 8 and wires up the NetBeans 12.4 harness.
#
# Run the full clean build ONCE on a fresh checkout, then use the fast commands:
#   bash build-nma.sh                      # whole-suite incremental build (safe default)
#   bash build-nma.sh clean build          # full clean rebuild of the suite (rare)
#   MODULE=NMA bash build-nma.sh compile   # fast compile-check of just the NMA module
#   MODULE=NMA bash build-nma.sh test      # run the NMA module's unit tests
#
# The golden CHART comparison only runs when handed a candidate .dat exported by
# the app (see NMA/test/unit/src/cz/caver/nma/verify/README.md):
#   CANDIDATE_WORKSPACE=/abs/path/saved.cws MODULE=NMA bash build-nma.sh test
#   CANDIDATE=/abs/path/outp_combine-nma_tunnel_2.dat ...   # explicit chart instead
#   CANDIDATE_REQUIRED=1 ...                # absent candidate fails instead of skipping
#   GOLDEN=/abs/path/other.dat ...          # compare against a different fixture
# List what a workspace holds before choosing:
#   MODULE=NMA bash build-nma.sh list-charts /abs/path/saved.cws
#
# Place at the suite root (caver_analyst/).
set -euo pipefail

SUITE_DIR="$(cd "$(dirname "$0")" && pwd)"

# --- Platform shim: classpath separator + POSIX->native path conversion --------
# Under Git Bash/MSYS the shell hands POSIX paths to NATIVE java.exe/javac.exe,
# which do not understand them, and the classpath separator is ';' not ':'.
# Relying on MSYS's undocumented auto-conversion heuristic fails silently (a
# colon-joined classpath is taken as one unresolvable entry -> missing classes,
# not an error), so convert explicitly instead. `cygpath -m` emits forward
# slashes, which also sidesteps the backslash-escaping rules of javac argfiles.
# Both are no-ops on macOS/Linux.
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) CPSEP=';'; topath() { cygpath -m "$1"; } ;;
  *)                    CPSEP=':'; topath() { printf '%s' "$1"; } ;;
esac

# --- Locate a genuine JDK 1.8 -------------------------------------------------
# NOTE: on Git Bash/MSYS `-x "$1/bin/javac"` resolves javac.exe transparently,
# so no .exe special case is needed here.
is_jdk8() { [ -x "$1/bin/javac" ] && "$1/bin/javac" -version 2>&1 | grep -q 'javac 1\.8'; }
find_jdk8() {
  [ -n "${JAVA8_HOME:-}" ] && is_jdk8 "$JAVA8_HOME" && { echo "$JAVA8_HOME"; return 0; }
  local jh; jh="$(/usr/libexec/java_home -v 1.8 2>/dev/null || true)"
  [ -n "$jh" ] && is_jdk8 "$jh" && { echo "$jh"; return 0; }
  local d
  for d in /Library/Java/JavaVirtualMachines/*/Contents/Home \
           "$HOME"/Library/Java/JavaVirtualMachines/*/Contents/Home \
           "/c/Program Files/Java"/jdk1.8* \
           "/c/Program Files/Eclipse Adoptium"/jdk-8* \
           "/c/Program Files/Zulu"/zulu-8* \
           "/c/Program Files/Amazon Corretto"/jdk1.8* \
           "/c/Program Files/BellSoft/LibericaJDK-8" \
           /usr/lib/jvm/java-8* /usr/lib/jvm/java-1.8*; do
    is_jdk8 "$d" && { echo "$d"; return 0; }
  done
  return 1
}
if JH="$(find_jdk8)"; then export JAVA_HOME="$JH"; else
  echo "ERROR: no genuine JDK 1.8 found (needed for Lombok)." >&2
  if [ -x /usr/libexec/java_home ]; then /usr/libexec/java_home -V 2>&1 | sed 's/^/  /' >&2; fi
  echo "Install:   brew install --cask temurin@8   (or adoptium.net, version 8)" >&2
  echo "Elsewhere: JAVA8_HOME=/path/to/jdk8 bash build-nma.sh" >&2
  exit 1
fi

# --- NetBeans 12.4 harness ----------------------------------------------------
# Direct hits first (fast, deterministic, and covers Windows/Linux installs);
# the /Applications scan stays as the macOS fallback.
find_harness() {
  local d
  for d in "/c/Program Files/NetBeans-12.4/netbeans/harness" \
           "/c/Program Files/NetBeans 12.4/netbeans/harness" \
           /opt/netbeans*/harness /usr/local/netbeans*/harness; do
    [ -d "$d" ] && { echo "$d"; return 0; }
  done
  d="$(find /Applications -maxdepth 7 -type d -name harness \
       -path '*NetBeans*12.4*' 2>/dev/null | head -n 1 || true)"
  [ -n "$d" ] && { echo "$d"; return 0; }
  return 1
}
HARNESS="${NB_HARNESS:-$(find_harness || true)}"
[ -n "$HARNESS" ] || { echo "ERROR: NetBeans 12.4 harness not found. Set NB_HARNESS=..." >&2; exit 1; }
NB_DEST="$(dirname "$HARNESS")"

# --- Ant ----------------------------------------------------------------------
# Prefer ant on PATH; fall back to the one bundled with NetBeans (present in
# every 12.4 install), so no separate ant installation is required.
ANT="${ANT:-$(command -v ant || true)}"
[ -n "$ANT" ] || ANT="$NB_DEST/extide/ant/bin/ant"
[ -x "$ANT" ] || { echo "ERROR: ant not found (PATH or $NB_DEST/extide/ant/bin/ant)." >&2; exit 1; }

# --- Build whole suite, or a single module if MODULE is set -------------------
if [ -n "${MODULE:-}" ]; then
  BUILD_FILE="$SUITE_DIR/$MODULE/build.xml"
  [ -f "$BUILD_FILE" ] || { echo "ERROR: no build.xml for module '$MODULE' at $BUILD_FILE" >&2; exit 1; }
  DEFAULT_TGT="compile"          # module-level default: fast compile-check
else
  BUILD_FILE="$SUITE_DIR/build.xml"
  DEFAULT_TGT="build"            # suite-level default: incremental build
fi
TARGET="${*:-$DEFAULT_TGT}"

# --- NMA unit tests: standalone JUnit runner (NOT the NB harness `test`) -------
# NMA depends on asymmetric/renderer/ojalgo by implementation version (build
# number) — REQUIRED at runtime (e.g. the healpix classes asymmetric bundles,
# which are not public packages). The harness `test` target rejects build-number
# implementation deps for test modules, so it cannot run NMA's tests. Instead we
# compile the module normally, then compile and run the JUnit tests directly
# against the built cluster + platform classpath, bypassing the harness check.
LIST_CHARTS_WORKSPACE=""
if [ "${MODULE:-}" = "NMA" ] && [ "${1:-}" = "list-charts" ]; then
  LIST_CHARTS_WORKSPACE="${2:-}"
  [ -n "$LIST_CHARTS_WORKSPACE" ] || {
    echo "usage: MODULE=NMA bash build-nma.sh list-charts <workspace.cws|dir>" >&2; exit 1; }
fi

if [ "${MODULE:-}" = "NMA" ] && { [ "$TARGET" = "test" ] || [ -n "$LIST_CHARTS_WORKSPACE" ]; }; then
  echo "JAVA_HOME:  $JAVA_HOME"
  echo "Mode:       NMA standalone JUnit runner"
  echo

  # 1) Refresh the module's compiled classes against the current sources.
  "$ANT" -f "$SUITE_DIR/NMA/build.xml" \
    -Dnbplatform.default.netbeans.dest.dir="$NB_DEST" \
    -Dnbplatform.default.harness.dir="$HARNESS" \
    compile

  JUNIT="$NB_DEST/platform/modules/ext/junit-4.13.1.jar"
  HAMCREST="$NB_DEST/platform/modules/ext/hamcrest-core-1.3.jar"
  [ -f "$JUNIT" ] || { echo "ERROR: junit jar not found at $JUNIT" >&2; exit 1; }

  # 2) Classpath: freshly built NMA classes + every cluster and platform jar
  #    (mirrors the running app's classpath) + junit/hamcrest.
  #    Directory WILDCARDS (JDK 6+, understood by both javac and java) rather
  #    than an enumerated jar list: enumerating every platform jar exceeds the
  #    Windows command-line length limit. The JVM expands "dir/*" itself, so the
  #    entry must stay quoted here and the * is appended AFTER path conversion.
  #    Caveat: expansion order WITHIN a directory is unspecified, so if two jars
  #    in the same directory ever carry the same class the winner could differ
  #    between machines; if that materialises, switch to a pathing jar with an
  #    explicit Class-Path manifest entry (also works on both tools under JDK 8).
  CLUSTER="$SUITE_DIR/build/cluster"
  CP="$(topath "$SUITE_DIR/NMA/build/classes")"
  for d in "$CLUSTER/modules" "$CLUSTER/modules/ext" \
           "$NB_DEST/platform/lib" "$NB_DEST/platform/core" \
           "$NB_DEST/platform/modules" "$NB_DEST/platform/modules/ext" \
           "$NB_DEST/nb/modules" "$NB_DEST/nb/modules/ext"; do
    [ -d "$d" ] || continue
    CP="${CP}${CPSEP}$(topath "$d")/*"
  done
  CP="${CP}${CPSEP}$(topath "$JUNIT")${CPSEP}$(topath "$HAMCREST")"

  #    nbjunit, for MockServices. Tests that touch Lookup.getDefault() otherwise
  #    boot the whole NetBeans module system, which pops a modal "could not
  #    install some modules" dialog (JavaFX, Windows/Linux masterfs, HTML UI,
  #    Welcome Screen -- none of them relevant here) and blocks the run until
  #    someone clicks it. That makes the suite unusable unattended. MockServices
  #    installs a Lookup WITHOUT starting the module system, which is its real
  #    value here; the stubbing is incidental. Lives under the harness, not the
  #    platform, so it is not picked up by the cluster wildcards above.
  NBJUNIT="$HARNESS/modules/org-netbeans-modules-nbjunit.jar"
  if [ -f "$NBJUNIT" ]; then
    CP="${CP}${CPSEP}$(topath "$NBJUNIT")"
  else
    echo "WARNING: nbjunit not found at $NBJUNIT" >&2
    echo "         Tests using MockServices will not compile, and any test that" >&2
    echo "         reaches Lookup.getDefault() will boot the module system and" >&2
    echo "         block on a modal dialog." >&2
  fi

  # 3) Compile the test sources.
  #    Sources go through an @argfile rather than the command line, for the same
  #    length reason as the classpath. javac argfiles SPLIT ON WHITESPACE and
  #    treat backslash as an escape, so every path is quoted and written in
  #    forward-slash native form.
  TESTSRC="$SUITE_DIR/NMA/test/unit/src"
  OUT="$SUITE_DIR/NMA/build/test-standalone/classes"
  rm -rf "$OUT"; mkdir -p "$OUT"
  OUT_N="$(topath "$OUT")"
  SOURCES_FILE="$SUITE_DIR/NMA/build/test-standalone/sources.txt"
  : > "$SOURCES_FILE"
  find "$TESTSRC" -name '*.java' -print | while IFS= read -r f; do
    printf '"%s"\n' "$(topath "$f")" >> "$SOURCES_FILE"
  done
  [ -s "$SOURCES_FILE" ] || { echo "ERROR: no test sources under $TESTSRC" >&2; exit 1; }
  echo "Compiling test sources..."
  # -proc:none: the classpath includes NB modules that register annotation
  # processors; we don't want javac auto-running them while compiling tests.
  "$JAVA_HOME/bin/javac" -proc:none -source 1.8 -target 1.8 -nowarn \
    -cp "$CP" -d "$OUT_N" "@$(topath "$SOURCES_FILE")"

  # 3b) list-charts: show every exported CNMV chart a workspace holds, with its
  #     structure, tunnel index and mode set, so the right one can be chosen
  #     before running a comparison. No JUnit involved.
  if [ -n "$LIST_CHARTS_WORKSPACE" ]; then
    "$JAVA_HOME/bin/java" -cp "${OUT_N}${CPSEP}${CP}" \
      cz.caver.nma.verify.NMAChartDatComparator --list "$(topath "$LIST_CHARTS_WORKSPACE")"
    exit $?
  fi

  # 4) Golden chart comparison wiring. NMAChartGoldenRegressionTest can only
  #    compare real chart values when it is handed a candidate .dat produced by
  #    the running app; without one it has nothing to read and the suite would
  #    report green having compared nothing. These env vars forward the paths to
  #    the test JVM:
  #      CANDIDATE_WORKSPACE=/abs/path/saved.cws   find the right chart in a workspace
  #      CANDIDATE=/abs/path/outp_combine-nma_tunnel_2.dat   an explicit chart
  #      GOLDEN=/abs/path/other_golden.dat                   override the fixture
  #      CANDIDATE_REQUIRED=1                                absent candidate FAILS
  #    CANDIDATE_WORKSPACE wins when both are given. Prefer it: it resolves the
  #    chart from the manifest's structure.dir and tunnel.index, so the wrong-file
  #    gate cannot be tripped by picking a path by hand.
  #    Paths handed to the test JVM are converted too: the test code opens them
  #    with java.io.File, which cannot resolve a /c/... POSIX path on Windows.
  TEST_JVM_ARGS=()
  # Keep the NetBeans module system out of the UI. With the platform cluster on
  # the classpath, org.netbeans.core.startup provides Lookup and boots modules on
  # the first Lookup.getDefault(); it then raises a modal "could not install some
  # modules" dialog and waits for a click, which makes the suite unusable
  # unattended. This is the platform's own unit-test flag for exactly that.
  TEST_JVM_ARGS+=("-Dnetbeans.full.hack=true")
  if [ -n "${CANDIDATE_WORKSPACE:-}" ]; then
    TEST_JVM_ARGS+=("-Dnma.candidate.workspace=$(topath "$CANDIDATE_WORKSPACE")")
  fi
  if [ -n "${CANDIDATE:-}" ]; then
    TEST_JVM_ARGS+=("-Dnma.candidate.dat=$(topath "$CANDIDATE")")
  fi
  if [ -n "${GOLDEN:-}" ]; then
    TEST_JVM_ARGS+=("-Dnma.golden.dat=$(topath "$GOLDEN")")
  fi
  if [ -n "${CANDIDATE_REQUIRED:-}" ]; then
    TEST_JVM_ARGS+=("-Dnma.candidate.required=true")
  fi

  # 5) Run every *Test class via JUnit (exit code reflects pass/fail).
  TEST_CLASSES=$(cd "$TESTSRC" && find . -name '*Test.java' \
    | sed 's|^\./||; s|\.java$||; s|/|.|g')
  echo "Running: $TEST_CLASSES"
  echo
  # EXPECTED NOISE, so it does not teach anyone to stop reading this output: one
  # 'MetaInfServicesLookup ... Cannot create class com.caversoft.log.LogController'
  # NullPointerException trace appears below. It is the platform Log bootstrap
  # firing once per JVM the first time any NMA domain class is loaded outside the
  # IDE (LogController.getCaverInfo has no platform context here). The lookup
  # swallows it and the run continues. It is not a test failure, and it is
  # unrelated to whichever test happens to appear in the trace.
  echo "NOTE: one MetaInfServicesLookup/LogController NPE trace below is expected"
  echo "      (platform Log bootstrap outside the IDE). It is not a failure."
  echo
  set +e
  "$JAVA_HOME/bin/java" -cp "${OUT_N}${CPSEP}${CP}" "${TEST_JVM_ARGS[@]+"${TEST_JVM_ARGS[@]}"}" \
    org.junit.runner.JUnitCore $TEST_CLASSES
  TEST_STATUS=$?
  set -e

  # 6) Say plainly whether chart values were compared. A green 'OK (N tests)' with
  #    no candidate means the golden regression skipped, which is easy to read as
  #    "the chart is unchanged" when nothing was read at all.
  echo
  if [ -n "${CANDIDATE_WORKSPACE:-}" ]; then
    echo "Golden chart comparison: RAN against workspace $CANDIDATE_WORKSPACE"
  elif [ -n "${CANDIDATE:-}" ]; then
    echo "Golden chart comparison: RAN against $CANDIDATE"
  else
    echo "################################################################################"
    echo "#  GOLDEN CHART COMPARISON DID NOT RUN — no candidate supplied.                 #"
    echo "#  The result above does NOT cover any NMA chart value.                         #"
    echo "#                                                                              #"
    echo "#    CANDIDATE=/abs/path/outp_combine-nma_tunnel_2.dat \\                        #"
    echo "#      MODULE=NMA bash build-nma.sh test                                        #"
    echo "#                                                                              #"
    echo "#  Add CANDIDATE_REQUIRED=1 to make a missing candidate a hard failure.         #"
    echo "################################################################################"
  fi
  exit $TEST_STATUS
fi

echo "JAVA_HOME:  $JAVA_HOME"
echo "Harness:    $HARNESS"
echo "Build file: $BUILD_FILE"
echo "Target(s):  $TARGET"
echo

"$ANT" -f "$BUILD_FILE" \
  -Dnbplatform.default.netbeans.dest.dir="$NB_DEST" \
  -Dnbplatform.default.harness.dir="$HARNESS" \
  $TARGET
