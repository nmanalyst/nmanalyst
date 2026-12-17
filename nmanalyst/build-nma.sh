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
# The 4TPO batch ORACLE (AllAtomGateEstimatorOracleTest) and CorpusAndSiFilesTest skip, announced, when their data is
# absent; with NMA_CORPUS_REQUIRED=1 (or BATCH_REQUIRED=1) a missing corpus fails instead.
# Machine settings: build-nma.local.sh beside this script is read first if present. It is never tracked (keep it out
# of git with .git/info/exclude). It may set NMA_TEST_HOMES (the folder test homes are made in), NMA_FIXTURES (a folder
# holding read-only copies of the corpus under nmanalyst/, linked into each test home), NMA_LEDGER (a file that gets a
# row per test run), NMA_CORPUS_REQUIRED and NMA_ROUND (the ledger row's label). Without it: test homes in the
# system's temporary folder, no corpus, no ledger, and the corpus tests skip, so any clone builds and tests.
# Each test home is a fresh mktemp folder outside the tree, removed when the script ends, failed or not, its links
# first, never following a link. Before a test run or a clean the script refuses while a symbolic link under the tree
# points outside it (other than into NMA_FIXTURES); a clean is also refused while any link is under a build folder.
# Every test run also reconciles the runner's executed count against the @Test count
# in the sources, because a class-level skip removes tests from the count silently.
# The release gate for the development windows reads a packaged artifact's own cluster
# (RELEASING.md 3.5) instead of build/cluster plus release-config/:
#   RELEASE_CLUSTER=/abs/path/nmanalyst.app/Contents/Resources/nmanalyst/nmanalyst MODULE=NMA bash build-nma.sh test
# List what a workspace holds before choosing:
#   MODULE=NMA bash build-nma.sh list-charts /abs/path/saved.cws
# Test tiers, from NMA/test/unit/tiers.tsv; an unlisted class is fast:
#   NMA_TEST_TIER=fast MODULE=NMA bash build-nma.sh test     # the default check, under 5 minutes
#   NMA_TEST_TIER=slow ...                                   # long classes, StopWorkTest's sweeps, golden data
#   NMA_TEST_TIER=timing ...                                 # elapsed-time bounds; refused while another test JVM runs
#   NMA_TEST_TIER=all (the default) runs the whole suite, as before.
# Named test classes instead of a tier, run after SuiteBootstrapTest with the same guards, count check and ledger row:
#   NMA_TEST_CLASSES="StatisticsTableSortingTest cz.caver.nma.workspace.CorpusAndSiFilesTest" MODULE=NMA bash build-nma.sh test
# A class named in the timing tier then runs alone, as the timing tier does.
# NMA_SI_WORKSPACES names the folder holding the three Supporting Information workspaces that CorpusAndSiFilesTest
# reads; unset, that test skips, or fails under NMA_CORPUS_REQUIRED.
# NMA_FROZEN_WORKSPACE names the frozen workspace file that WorkspaceOpensTest copies into its test home and opens;
# unset, that test skips, or fails under NMA_CORPUS_REQUIRED.
# No test runs unless the module build and the test-source compile both exit 0 and no NMA class file is older
# than its source. Every run that starts tests appends a row (commit, JDK, tier, tests, failures, date, label,
# clean or dirty tree) to the ledger NMA_LEDGER when it is set and that file exists; NMA_ROUND names the label in
# the row. The tree is clean when git status --porcelain prints nothing: an untracked file that is not ignored makes
# it dirty, ignored build output does not, and a git failure counts as dirty.
#
# Place at the suite root (caver_analyst/).
set -euo pipefail

SUITE_DIR="$(cd "$(dirname "$0")" && pwd)"

# --- Machine settings (optional, untracked) ---------------------------------------
if [ -f "$SUITE_DIR/build-nma.local.sh" ]; then
  # shellcheck source=/dev/null
  . "$SUITE_DIR/build-nma.local.sh"
  echo "Settings:   build-nma.local.sh"
fi

# --- Symbolic links under the tree that point outside it --------------------------
# A clean deletes what a link to a folder points at, and a test may write through one, so no link under the tree
# may point outside it, except into the configured fixtures. Prints each offending link with its target.
outside_links() {
  local root fxroot="" l t abs d
  root="$(cd "$SUITE_DIR" && pwd -P)"
  if [ -n "${NMA_FIXTURES:-}" ] && [ -d "$NMA_FIXTURES" ]; then fxroot="$(cd "$NMA_FIXTURES" && pwd -P)"; fi
  find -P "$SUITE_DIR" -name .git -prune -o -type l -print 2>/dev/null | while IFS= read -r l; do
    t="$(readlink "$l")"
    case "$t" in /*) abs="$t" ;; *) abs="$(dirname "$l")/$t" ;; esac
    if d="$(cd "$(dirname "$abs")" 2>/dev/null && pwd -P)"; then abs="$d/$(basename "$abs")"; fi
    case "$abs/" in "$root/"*) continue ;; esac
    if [ -n "$fxroot" ]; then case "$abs/" in "$fxroot/"*) continue ;; esac; fi
    printf '%s -> %s\n' "$l" "$t"
  done
}
refuse_outside_links() {
  local found
  found="$(outside_links)"
  if [ -n "$found" ]; then
    echo "ERROR: $1 refused: symbolic links under the tree point outside it:" >&2
    printf '%s\n' "$found" | sed 's/^/  /' >&2
    echo "Remove each link with unlink (which never follows it), then try again." >&2
    exit 8
  fi
}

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

# Every ant run goes through run_ant: it ends with ant's status, or 1 when ant ended with 0 but printed BUILD
# FAILED, so no mode reports success on a failed build. Ant's output is teed to a temporary file to read it back.
run_ant() {
  local log status=0
  log="$(mktemp "${TMPDIR:-/tmp}/build-nma-ant.XXXXXX")"
  "$ANT" "$@" 2>&1 | tee "$log" || status=$?
  if [ "$status" -eq 0 ] && grep -q 'BUILD FAILED' "$log"; then status=1; fi
  rm -f "$log"
  return "$status"
}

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
# number). Every package NMA imports from the three is a public one, and
# asymmetric bundles no library, so no package access needs it; the dependency
# is kept as declared. The harness `test` target rejects build-number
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
  TIER="${NMA_TEST_TIER:-all}"
  case "$TIER" in
    fast|slow|timing|all) echo "Tier:       $TIER" ;;
    *) echo "ERROR: NMA_TEST_TIER must be fast, slow, timing or all, not '$TIER'." >&2; exit 2 ;;
  esac
  if [ -n "${NMA_TEST_CLASSES:-}" ]; then
    [ "$TIER" = "all" ] || { echo "ERROR: NMA_TEST_CLASSES and NMA_TEST_TIER=$TIER together: name classes or a tier, not both." >&2; exit 2; }
    echo "Classes:    $NMA_TEST_CLASSES (after SuiteBootstrapTest)"
  fi
  echo
  refuse_outside_links "test run"

  # 1) Refresh the module's compiled classes against the current sources. Its exit code is checked here, not left
  #    to set -e: a failed build must never be followed by tests on the classes of an earlier one.
  set +e
  run_ant -f "$SUITE_DIR/NMA/build.xml" \
    -Dnbplatform.default.netbeans.dest.dir="$NB_DEST" \
    -Dnbplatform.default.harness.dir="$HARNESS" \
    compile
  BUILD_STATUS=$?
  set -e
  if [ "$BUILD_STATUS" -ne 0 ]; then
    echo "ERROR: the NMA module's build failed (exit $BUILD_STATUS): no test runs." >&2
    exit "$BUILD_STATUS"
  fi

  JUNIT="$NB_DEST/platform/modules/ext/junit-4.13.1.jar"
  HAMCREST="$NB_DEST/platform/modules/ext/hamcrest-core-1.3.jar"
  [ -f "$JUNIT" ] || {
    echo "ERROR: junit jar not found at $JUNIT" >&2
    echo "       The tests need the NetBeans of the README's first step, Apache NetBeans 12.4 from its binary zip" >&2
    echo "       (netbeans-12.4-bin.zip), which holds this jar: set NB_HARNESS to its harness folder and run again." >&2
    exit 1; }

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

  #    nbjunit, for MockServices. SuiteBootstrapTest, named on the JUnitCore line
  #    like every *Test class, calls MockServices.setServices(StandInModules) in
  #    its static initializer, before anything touches the default Lookup: the
  #    platform's Lookup is never created, the NetBeans module system never boots,
  #    and StandInModules answers Chemistry's Modules.ownerOf from the manifest.
  #    Were the platform's Lookup created first, the first lookup of Modules
  #    (Chemistry's static initializer) would boot the module system, whose
  #    Installers write to user.home (the tunnel Installer replaces
  #    nmanalyst/caver3/config.txt and bin/*). Lives under the harness, not the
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
  # The tier runner is compiled with the tests; it lives outside src/, so it is neither a test nor counted as one.
  TIER_RUNNER_SRC="$SUITE_DIR/NMA/test/unit/runner/TierRunner.java"
  printf '"%s"\n' "$(topath "$TIER_RUNNER_SRC")" >> "$SOURCES_FILE"
  echo "Compiling test sources..."
  # -proc:none: the classpath includes NB modules that register annotation
  # processors; we don't want javac auto-running them while compiling tests.
  # -encoding UTF-8: the test sources are UTF-8, as the harness compiles the modules; without it javac reads them in
  # the system's encoding (Cp1252 on a Windows PC), and their non-ASCII text comes out wrong in the classes.
  set +e
  "$JAVA_HOME/bin/javac" -proc:none -encoding UTF-8 -source 1.8 -target 1.8 -nowarn \
    -cp "$CP" -d "$OUT_N" "@$(topath "$SOURCES_FILE")"
  JAVAC_STATUS=$?
  set -e
  if [ "$JAVAC_STATUS" -ne 0 ]; then
    echo "ERROR: the test sources did not compile (javac exit $JAVAC_STATUS): no test runs." >&2
    exit "$JAVAC_STATUS"
  fi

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
  # The platform's own unit-test flag: should the module system boot anyway, it
  # suppresses the modal "could not install some modules" dialog that would wait
  # for a click. It does not prevent the boot or the Installers' writes to
  # user.home; SuiteBootstrapTest prevents the boot (see the nbjunit note above).
  TEST_JVM_ARGS+=("-Dnetbeans.full.hack=true")
  # The heap of the one JVM every test class shares: the JVM's own default (a quarter of the machine's memory; the
  # whole suite passes at 4 GB), unless NMA_TEST_XMX sets one (a java -Xmx value, e.g. 6g).
  if [ -n "${NMA_TEST_XMX:-}" ]; then
    TEST_JVM_ARGS+=("-Xmx${NMA_TEST_XMX}")
  fi
  # The test JVM's home folder, so that no test writes into the real one: a fresh mktemp folder in NMA_TEST_HOMES, by
  # default the system's temporary folder, never inside the tree, unless NMA_TEST_HOME names another. It is removed when
  # this script ends, failed or not, its links first, by find -P, which never follows a link. When NMA_FIXTURES is set,
  # the corpus entries link to its read-only copies (NMA_FIXTURES/nmanalyst/<item>, the layout of ~/nmanalyst);
  # NMA_FIXTURE_ITEMS ('|' between items) replaces the corpus list. Under Git Bash the links may be copies.
  if [ -n "${NMA_TEST_HOME:-}" ]; then
    TEST_HOME="$NMA_TEST_HOME"
  else
    TEST_HOMES="${NMA_TEST_HOMES:-${TMPDIR:-/tmp}}"
    mkdir -p "$TEST_HOMES"
    TEST_HOMES="$(cd "$TEST_HOMES" && pwd -P)"
    case "$TEST_HOMES/" in
      "$(cd "$SUITE_DIR" && pwd -P)/"*)
        echo "ERROR: the test homes' folder $TEST_HOMES is inside the tree: it must stay outside every build folder." >&2
        exit 7 ;;
    esac
    TEST_HOME="$(mktemp -d "$TEST_HOMES/nma-test-home.XXXXXX")"
    TEST_HOME_MADE="$TEST_HOME"
    mkdir -p "$TEST_HOME/nmanalyst/caver3"
    remove_test_home() {
      [ -n "${TEST_HOME_MADE:-}" ] && [ -d "$TEST_HOME_MADE" ] || return 0
      find -P "$TEST_HOME_MADE" -type l -delete
      find -P "$TEST_HOME_MADE" -depth -delete 2>/dev/null \
        || echo "WARNING: the test home $TEST_HOME_MADE was not removed in full (a read-only folder?)." >&2
    }
    trap remove_test_home EXIT
    trap 'exit 130' INT TERM HUP
    IFS='|' read -r -a FIXTURE_LIST <<< "${NMA_FIXTURE_ITEMS:-4tpo_sing-scan_batch|output(1)_4tpo-2-2.pdb|caver3/out_20260815230618_outp|b2b6a-saved}"
    [ -n "${NMA_FIXTURES:-}" ] || { FIXTURE_LIST=(); echo "Fixtures:   none configured (the corpus tests skip unless NMA_CORPUS_REQUIRED is set)."; }
    for item in ${FIXTURE_LIST[@]+"${FIXTURE_LIST[@]}"}; do
      fx="$NMA_FIXTURES/nmanalyst/$item"
      if [ -L "$fx" ] || { [ -e "$fx" ] && [ -n "$(find -P "$fx" -type l -print 2>/dev/null | head -1)" ]; }; then
        echo "ERROR: the fixture $fx is or holds a symbolic link: a fixture must be a real, read-only copy." >&2
        exit 7
      fi
      if [ ! -e "$fx" ]; then
        echo "Fixture:    $fx is absent: a test that needs it skips, or fails under NMA_CORPUS_REQUIRED."
        continue
      fi
      case "$(cd "$(dirname "$fx")" && pwd -P)/" in
        "$HOME/nmanalyst/"*)
          echo "ERROR: the fixture $fx resolves into ~/nmanalyst: a test home never links real data." >&2
          exit 7 ;;
      esac
      if [ -n "$(find -P "$fx" -perm -0200 -print 2>/dev/null | head -1)" ]; then
        echo "ERROR: the fixture $fx is writable (e.g. $(find -P "$fx" -perm -0200 -print | head -1)):" \
          "make it read-only (chmod -R a-w) before a test run." >&2
        exit 7
      fi
      mkdir -p "$(dirname "$TEST_HOME/nmanalyst/$item")"
      ln -s "$fx" "$TEST_HOME/nmanalyst/$item"
      echo "Fixture:    $fx (read-only), linked in the test home."
    done
    echo "Test home:  $TEST_HOME (removed at the end)"
  fi
  mkdir -p "$TEST_HOME/prefs" "$TEST_HOME/tmp"
  TEST_JVM_ARGS+=("-Duser.home=$(topath "$TEST_HOME")" "-Djava.util.prefs.userRoot=$(topath "$TEST_HOME/prefs")" \
    "-Djava.io.tmpdir=$(topath "$TEST_HOME/tmp")")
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
  # The 4TPO batch corpus is not committed, so AllAtomGateEstimatorOracleTest and CorpusAndSiFilesTest skip, announced,
  # when it is absent. NMA_CORPUS_REQUIRED=1 (or BATCH_REQUIRED=1) makes the absence a failure, for a machine that holds
  # the corpus. AllAtomGateEstimatorOracleGateTest sets and restores the flag for its own checks.
  if [ -n "${NMA_CORPUS_REQUIRED:-}" ] || [ -n "${BATCH_REQUIRED:-}" ]; then
    TEST_JVM_ARGS+=("-Dnma.batch.required=true")
  fi
  # CorpusAndSiFilesTest reads the Supporting Information workspaces only from the folder NMA_SI_WORKSPACES names.
  if [ -n "${NMA_SI_WORKSPACES:-}" ]; then
    TEST_JVM_ARGS+=("-Dnma.si.workspaces=$(topath "$NMA_SI_WORKSPACES")")
  fi
  # WorkspaceOpensTest copies the frozen workspace only from the file NMA_FROZEN_WORKSPACE names.
  if [ -n "${NMA_FROZEN_WORKSPACE:-}" ]; then
    TEST_JVM_ARGS+=("-Dnma.frozen.workspace=$(topath "$NMA_FROZEN_WORKSPACE")")
  fi
  # ReleaseSystemFilesystemTest reads build/cluster with release-config/ laid over it, as
  # build-zip and build-mac lay it out. RELEASE_CLUSTER points it at a packaged artifact's
  # own cluster instead, masks and all, which is the release gate of RELEASING.md 3.5.
  if [ -n "${RELEASE_CLUSTER:-}" ]; then
    TEST_JVM_ARGS+=("-Dnma.release.cluster=$(topath "$RELEASE_CLUSTER")")
  fi

  # 5) Run every *Test class via JUnit (exit code reflects pass/fail).
  #    Output is teed to a log so step 6 can read the runner's own count back out
  #    of it; the terminal still sees everything, in order.
  #    Sorted: the file system's order differs per machine, and the classes share one JVM.
  TEST_CLASSES=$(cd "$TESTSRC" && find . -name '*Test.java' | LC_ALL=C sort \
    | sed 's|^\./||; s|\.java$||; s|/|.|g')
  #    Named classes (NMA_TEST_CLASSES, spaces or commas between them, simple or full names): SuiteBootstrapTest first,
  #    then each named class once; a name that matches no test class, or more than one, stops the run.
  NAMED_FILES=("$TESTSRC/cz/caver/nma/SuiteBootstrapTest.java")
  NAMED_TIMING=""
  if [ -n "${NMA_TEST_CLASSES:-}" ]; then
    NAMED="cz.caver.nma.SuiteBootstrapTest"
    for name in $(printf '%s' "$NMA_TEST_CLASSES" | tr ',' ' '); do
      MATCHES="$(printf '%s\n' $TEST_CLASSES | grep -E "(^|\.)${name//./\\.}\$" || true)"
      if [ "$(printf '%s' "$MATCHES" | grep -c .)" -ne 1 ]; then
        echo "ERROR: NMA_TEST_CLASSES: '$name' matches $(printf '%s' "$MATCHES" | grep -c .) test classes, not one: no test runs." >&2
        exit 2
      fi
      case " $NAMED " in *" $MATCHES "*) continue ;; esac
      NAMED="$NAMED $MATCHES"
      NAMED_FILES+=("$TESTSRC/${MATCHES//.//}.java")
      if grep -qE "^${MATCHES//./\\.}(#[^[:space:]]+)?[[:space:]]+timing" "$SUITE_DIR/NMA/test/unit/tiers.tsv"; then
        NAMED_TIMING="$NAMED_TIMING $MATCHES"
      fi
    done
    TEST_CLASSES="$NAMED"
  fi
  echo "Running: $TEST_CLASSES"
  echo
  # EXPECTED NOISE, so it does not teach anyone to stop reading this output:
  # 'MetaInfServicesLookup ... INFO: Cannot create class ...' NullPointerException
  # traces appear below: a group of them for each test class that builds an
  # NMAController, so their number grows with the suite. SuiteBootstrapTest
  # installs a plain MockServices Lookup before any test runs, so the NetBeans
  # module system never starts in this JVM, and services that need the platform
  # cannot be built here:
  # com.caversoft.log.LogController (LogController.getCaverInfo has no platform
  # context), and the render and colour services a test reaches when it builds an
  # NMAController (RenderManager, ColorSchemeManager, StructureColorController,
  # TunnelColorController, StructureColorCache). Each lookup swallows its exception
  # and answers null, and no test asserts on those services. None of these traces
  # is a test failure, and each is unrelated to whichever test appears in it.
  echo "NOTE: 'Cannot create class' NPE traces below are expected (platform services"
  echo "      looked up outside the NetBeans platform, a group for each test class that"
  echo "      builds an NMAController). They are not failures."
  echo
  TEST_LOG="$SUITE_DIR/NMA/build/test-standalone/junit-output.txt"
  TIER_REPORT="$SUITE_DIR/NMA/build/test-standalone/tier-report.tsv"
  TIERS_FILE="$SUITE_DIR/NMA/test/unit/tiers.tsv"
  rm -f "$TIER_REPORT"
  #    Named classes: the runner reads only their lines of the tiers file, since it stops on a line naming a class it
  #    was not given.
  if [ -n "${NMA_TEST_CLASSES:-}" ]; then
    NAMED_TIERS="$SUITE_DIR/NMA/build/test-standalone/tiers-named.tsv"
    : > "$NAMED_TIERS"
    while IFS= read -r line; do
      case "$line" in "#"*|"") continue ;; esac
      cls="${line%%[[:space:]]*}"; cls="${cls%%#*}"
      case " $TEST_CLASSES " in *" $cls "*) printf '%s\n' "$line" >> "$NAMED_TIERS" ;; esac
    done < "$TIERS_FILE"
    TIERS_FILE="$NAMED_TIERS"
  fi

  # 5a) No test runs on a class file older than its source, or missing for it (package-info aside). Ant recompiles
  #     what it sees as changed, so after a good build this finds what Ant cannot see: a source dated in the future
  #     (a copy from a machine with another clock) or a build that left a class out.
  stale_classes() {
    (cd "$1" && find . -name '*.java' -print) | while IFS= read -r f; do
      c="$2/${f%.java}.class"
      case "$f" in */package-info.java) [ -e "$c" ] || continue ;; esac
      if [ ! -e "$c" ] || [ "$1/$f" -nt "$c" ]; then echo "    ${f#./}"; fi
    done
  }
  STALE_APP="$(stale_classes "$SUITE_DIR/NMA/src" "$SUITE_DIR/NMA/build/classes")"
  STALE_TESTS="$(stale_classes "$TESTSRC" "$OUT")"
  if [ -n "$STALE_APP$STALE_TESTS" ]; then
    echo "ERROR: class files older than their sources, or missing: no test runs." >&2
    [ -z "$STALE_APP" ] || { echo "  NMA/src:" >&2; echo "$STALE_APP" >&2; }
    [ -z "$STALE_TESTS" ] || { echo "  NMA/test/unit/src:" >&2; echo "$STALE_TESTS" >&2; }
    exit 4
  fi

  # 5b) The timing tier asserts elapsed times, and the fast and slow tiers measure each class's time (its tier follows
  #     it), so each runs alone: it refuses while another test JVM runs. The
  #     timing tier's load average at its start goes into the log and the ledger row.
  LOAD_NOTE=""
  if [ "$TIER" = "timing" ] || [ "$TIER" = "fast" ] || [ "$TIER" = "slow" ] || [ -n "$NAMED_TIMING" ]; then
    if command -v pgrep >/dev/null 2>&1; then
      OTHER_TEST_JVMS="$(pgrep -f 'java.*(org\.junit|TierRunner|TimedRunner|JUnitTestRunner)' || true)"
      if [ -n "$OTHER_TEST_JVMS" ]; then
        echo "ERROR: the $TIER tier runs alone, and another test JVM is running (pid $(echo $OTHER_TEST_JVMS)): no test runs." >&2
        exit 5
      fi
    else
      echo "WARNING: pgrep is missing here, so the $TIER tier cannot check that no other test JVM runs." >&2
    fi
  fi
  if [ "$TIER" = "timing" ] || [ -n "$NAMED_TIMING" ]; then
    LOAD_NOTE="$( { sysctl -n vm.loadavg 2>/dev/null || cat /proc/loadavg 2>/dev/null || echo unknown; } \
      | tr -d '{}' | awk '{print $1, $2, $3}')"
    echo "Load average at the timing tier's start: $LOAD_NOTE"
  fi

  set +e
  "$JAVA_HOME/bin/java" -cp "${OUT_N}${CPSEP}${CP}" "${TEST_JVM_ARGS[@]+"${TEST_JVM_ARGS[@]}"}" \
    TierRunner "$(topath "$TIERS_FILE")" "$TIER" "$(topath "$TIER_REPORT")" $TEST_CLASSES 2>&1 | tee "$TEST_LOG"
  TEST_STATUS=${PIPESTATUS[0]}
  set -e

  # 6) Reconcile the executed count against the @Test count declared in the sources.
  #    WHY THIS IS DONE HERE. JUnit4 counts a METHOD-level assumption-skip inside its
  #    'OK (N tests)' line, so a skip there leaves the total unchanged. A CLASS-level
  #    one -- an Assume in @BeforeClass -- fires before any test method begins, so the
  #    entire class drops OUT of the count and JUnit prints nothing whatsoever: no
  #    banner, no skip notice, not even an ignored count. @Ignore behaves the same.
  #    The only trace either leaves is that N is smaller than the number of @Test
  #    methods in the tree, and that comparison used to be made by hand -- so a reader
  #    who did not happen to make it saw a green suite. It is made here, every run.
  #    The declared count is a grep anchored at the start of the line, so a
  #    commented-out or javadoc '@Test' is not counted.
  DECLARED_TESTS=$(grep -rhE '^[[:space:]]*@Test\b' "$TESTSRC" --include='*.java' \
    | wc -l | tr -d '[:space:]')
  DECLARED_FILES=$(grep -rlE '^[[:space:]]*@Test\b' "$TESTSRC" --include='*.java' \
    | wc -l | tr -d '[:space:]')
  EXECUTED_TESTS=$(sed -nE 's/^OK \(([0-9]+) tests?\)$/\1/p; s/^Tests run: ([0-9]+),.*/\1/p' \
    "$TEST_LOG" | tail -1)
  #    Named classes: the declared count is their own @Test methods, SuiteBootstrapTest's included.
  if [ -n "${NMA_TEST_CLASSES:-}" ]; then
    DECLARED_TESTS=$(grep -hE '^[[:space:]]*@Test\b' "${NAMED_FILES[@]}" | wc -l | tr -d '[:space:]')
    DECLARED_FILES=$(grep -lE '^[[:space:]]*@Test\b' "${NAMED_FILES[@]}" | wc -l | tr -d '[:space:]')
    echo
    echo "Named classes: the declared count below is theirs ($DECLARED_TESTS tests in $DECLARED_FILES classes)."
  fi
  #    One tier: the declared count is the tier's own selection of those @Test methods, as the runner printed it.
  if [ "$TIER" != "all" ]; then
    DECLARED_TESTS=$(sed -nE 's/^Tier [a-z]+: ([0-9]+) of [0-9]+ tests selected, in [0-9]+ classes\.$/\1/p' "$TEST_LOG" | tail -1)
    DECLARED_FILES=$(sed -nE 's/^Tier [a-z]+: [0-9]+ of [0-9]+ tests selected, in ([0-9]+) classes\.$/\1/p' "$TEST_LOG" | tail -1)
    DECLARED_TESTS=${DECLARED_TESTS:-0}; DECLARED_FILES=${DECLARED_FILES:-0}
    echo
    echo "Tier $TIER: the declared count below is this tier's selection ($DECLARED_TESTS tests in $DECLARED_FILES classes)."
  fi
  echo
  if [ -z "$EXECUTED_TESTS" ]; then
    echo "################################################################################"
    printf '#  %-76s#\n' "NO TEST COUNT IN THE RUNNER OUTPUT - TREAT THIS RUN AS ZERO TESTS"
    printf '#  %-76s#\n' ""
    printf '#  %-76s#\n' "$DECLARED_TESTS @Test methods are declared in $DECLARED_FILES files, but neither an"
    printf '#  %-76s#\n' "'OK (N tests)' nor a 'Tests run: N' line was printed above. Whatever else"
    printf '#  %-76s#\n' "the exit status says, nothing was verified."
    echo "################################################################################"
  elif [ "$EXECUTED_TESTS" -eq "$DECLARED_TESTS" ]; then
    echo "Test count: $EXECUTED_TESTS executed = $DECLARED_TESTS @Test methods declared in $DECLARED_FILES files."
  elif [ "$EXECUTED_TESTS" -gt "$DECLARED_TESTS" ]; then
    echo "Test count: $EXECUTED_TESTS executed, MORE than the $DECLARED_TESTS @Test methods declared in"
    echo "            $DECLARED_FILES files. Expected only if a runner multiplies cases (parameterised"
    echo "            or repeated tests); otherwise the grep and the runner disagree."
  else
    NEVER_STARTED=$((DECLARED_TESTS - EXECUTED_TESTS))
    echo "################################################################################"
    printf '#  %-76s#\n' "TEST COUNT MISMATCH - $NEVER_STARTED TESTS NEVER STARTED"
    printf '#  %-76s#\n' ""
    printf '#  %-76s#\n' "declared @Test methods: $DECLARED_TESTS (in $DECLARED_FILES files)"
    printf '#  %-76s#\n' "executed by the runner: $EXECUTED_TESTS"
    printf '#  %-76s#\n' "never started:          $NEVER_STARTED"
    printf '#  %-76s#\n' ""
    printf '#  %-76s#\n' "A class-level Assume (one in @BeforeClass) skips the whole class before"
    printf '#  %-76s#\n' "any test method begins, so those tests are never counted and JUnit says"
    printf '#  %-76s#\n' "nothing about them. @Ignore has the same effect. A green result above"
    printf '#  %-76s#\n' "therefore does NOT cover them."
    printf '#  %-76s#\n' ""
    printf '#  %-76s#\n' "Classes with a @BeforeClass gate - look for their banner further up:"
    echo "################################################################################"
    while IFS= read -r f; do
      if grep -q 'Assume\.' "$f"; then
        echo "    ${f#"$TESTSRC/"}"
      fi
    done < <(grep -rl '@BeforeClass' "$TESTSRC" --include='*.java')
    if [ -z "${BATCH_REQUIRED:-}" ]; then
      echo "  Add BATCH_REQUIRED=1 to make absent 4TPO batch data a hard failure."
    fi
  fi

  # 7) Say plainly whether chart values were compared. A green 'OK (N tests)' with
  #    no candidate means the golden regression skipped, which is easy to read as
  #    "the chart is unchanged" when nothing was read at all.
  echo
  if [ "$TIER" != "all" ] && ! grep -q "^cz\.caver\.nma\.verify\.NMAChartGoldenRegressionTest"$'\t' "$TIER_REPORT" 2>/dev/null; then
    echo "Golden chart comparison: NOT IN TIER $TIER (NMAChartGoldenRegressionTest did not run)."
  elif [ -n "${CANDIDATE_WORKSPACE:-}" ]; then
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

  # 8) The tier's totals, one ledger row for this run, and any fast-tier class over 30 s named last.
  RUN_LINE="$(grep '^#run' "$TIER_REPORT" 2>/dev/null | tail -1 || true)"
  RUN_TESTS="$(printf '%s\n' "$RUN_LINE" | sed -nE 's/.*[[:space:]]tests ([0-9]+).*/\1/p')"
  RUN_FAILURES="$(printf '%s\n' "$RUN_LINE" | sed -nE 's/.*[[:space:]]failures ([0-9]+).*/\1/p')"
  RUN_SECONDS="$(printf '%s\n' "$RUN_LINE" | sed -nE 's/.*[[:space:]]seconds ([0-9]+).*/\1/p')"
  echo
  echo "Tier $TIER: ${RUN_TESTS:-no count} tests, ${RUN_FAILURES:-no count} failures, ${RUN_SECONDS:-?} s (per class: $TIER_REPORT)."
  LEDGER="${NMA_LEDGER:-}"
  if [ -z "$LEDGER" ]; then
    echo "Ledger: not configured (NMA_LEDGER); no row written."
  elif [ -f "$LEDGER" ]; then
    LEDGER_COMMIT="$(git -C "$SUITE_DIR" rev-parse --short=9 HEAD 2>/dev/null || echo unknown)"
    if LEDGER_STATUS="$(git -C "$SUITE_DIR" status --porcelain --untracked-files=normal 2>/dev/null)" \
        && [ -z "$LEDGER_STATUS" ]; then
      LEDGER_TREE=clean
    else
      LEDGER_TREE=dirty
    fi
    LEDGER_JDK_IMPL="$(sed -nE 's/^IMPLEMENTOR="(.*)"$/\1/p' "$JAVA_HOME/release" 2>/dev/null | head -1)"
    case "$LEDGER_JDK_IMPL" in *Azul*) LEDGER_JDK_IMPL=Zulu ;; *Adoptium*) LEDGER_JDK_IMPL=Temurin ;; "") LEDGER_JDK_IMPL=JDK ;; esac
    LEDGER_JDK_VER="$(sed -nE 's/^JAVA_VERSION="1\.8\.0_([0-9]+)"$/8u\1/p' "$JAVA_HOME/release" 2>/dev/null | head -1)"
    LEDGER_SCOPE="tier $TIER, build-nma.sh${LOAD_NOTE:+, load $LOAD_NOTE}"
    if [ -n "${NMA_TEST_CLASSES:-}" ]; then
      LEDGER_SCOPE="classes $(printf '%s\n' $TEST_CLASSES | sed 's/.*\.//' | tr '\n' ' ' | sed 's/ $//'), build-nma.sh${LOAD_NOTE:+, load $LOAD_NOTE}"
    fi
    printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$LEDGER_COMMIT" "$LEDGER_JDK_IMPL ${LEDGER_JDK_VER:-unknown}" \
      "$LEDGER_SCOPE" "${RUN_TESTS:--}" "${RUN_FAILURES:-no count}" "$(date '+%Y-%m-%d %H:%M')" \
      "${NMA_ROUND:--}" "$LEDGER_TREE" >> "$LEDGER"
    echo "Ledger: a row for $LEDGER_COMMIT ($LEDGER_TREE tree) appended to $LEDGER."
  else
    echo "Ledger: none at $LEDGER (set NMA_LEDGER to keep one); no row written."
  fi
  if [ "$TIER" = "fast" ] && [ -f "$TIER_REPORT" ]; then
    # a time measured beside another test run says nothing of the class's own: such a warning counts for nothing
    BESIDE=""
    if command -v pgrep >/dev/null 2>&1 && [ -n "$(pgrep -f 'java.*(org\.junit|TierRunner|TimedRunner|JUnitTestRunner)' || true)" ]; then
      BESIDE=" [another test JVM is running now: this time counts for nothing]"
    fi
    awk -F'\t' -v beside="$BESIDE" '!/^#/ && $2 + 0 > 30 { printf "WARNING: the fast-tier class %s took %s s (over 30 s): move it to slow in NMA/test/unit/tiers.tsv?%s\n", $1, $2, beside }' "$TIER_REPORT"
  fi
  exit $TEST_STATUS
fi

# --- No clean while a symbolic link remains under a build folder ----------------
# Ant's clean deletes what a link to a folder points at, so a clean is refused while any symbolic link under the tree
# points outside it, and while any symbolic link exists under a build or dist folder (or is one); each is named.
case " $TARGET " in
  *clean*)
    refuse_outside_links "clean"
    LINKS_IN_BUILD="$( { find -P "$SUITE_DIR" -name .git -prune -o \( -name build -o -name dist \) -type l -print
      find -P "$SUITE_DIR" -name .git -prune -o \( -name build -o -name dist \) -type d -prune -print \
        | while IFS= read -r d; do find -P "$d" -type l -print; done; } 2>/dev/null || true)"
    if [ -n "$LINKS_IN_BUILD" ]; then
      echo "ERROR: clean refused: symbolic links remain under build folders, and a clean would delete what they point at:" >&2
      printf '%s\n' "$LINKS_IN_BUILD" | while IFS= read -r l; do echo "  $l -> $(readlink "$l")" >&2; done
      echo "Remove each link with unlink (which never follows it), then clean again." >&2
      exit 6
    fi ;;
esac

echo "JAVA_HOME:  $JAVA_HOME"
echo "Harness:    $HARNESS"
echo "Build file: $BUILD_FILE"
echo "Target(s):  $TARGET"
echo

run_ant -f "$BUILD_FILE" \
  -Dnbplatform.default.netbeans.dest.dir="$NB_DEST" \
  -Dnbplatform.default.harness.dir="$HARNESS" \
  $TARGET
