import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.internal.TextListener;
import org.junit.runner.Description;
import org.junit.runner.JUnitCore;
import org.junit.runner.Request;
import org.junit.runner.Result;
import org.junit.runner.manipulation.Filter;
import org.junit.runner.notification.RunListener;

/**
 * build-nma.sh's test runner: JUnitCore's own console output (its TextListener, so the "OK (N tests)" and
 * "Tests run: N" lines read as before), on one tier of the suite, with each class's wall time written to a report.
 * <p>
 * Arguments: {@code [--list] tiersFile tier reportFile class...}; tier is fast, slow, timing or all. The classes are
 * loaded and initialised in the order given, as JUnitCore does, so SuiteBootstrapTest's static initialiser runs in the
 * same place in every tier even when none of its tests is selected. With {@code --list} the selected tests are printed,
 * one {@code class#method} per line, and nothing runs.
 * <p>
 * WHY (Pierre's decision H1, 3 November 2026). fast is the default check and must stay under 5 minutes; slow holds
 * the long classes, StopWorkTest's sweeps and golden data; timing holds every test that asserts an elapsed time
 * against a bound, which is only trustworthy with no other test JVM running. The tiers file maps a class, or a
 * {@code class#method}, to slow or timing; a method's line wins over its class's line; an unlisted class is fast.
 * A tiers line that names nothing in the suite stops the run, so a renamed test cannot drop into fast unseen.
 */
public final class TierRunner {

    private TierRunner() {
    }

    public static void main(String[] args) throws Exception {
        boolean list = args.length > 0 && "--list".equals(args[0]);
        int a = list ? 1 : 0;
        if (args.length - a < 3) {
            System.err.println("usage: TierRunner [--list] tiersFile fast|slow|timing|all reportFile class...");
            System.exit(2);
        }
        final String tier = args[a + 1];
        if (!Arrays.asList("fast", "slow", "timing", "all").contains(tier)) {
            fail("unknown tier '" + tier + "': fast, slow, timing or all");
        }
        final Map<String, String> entries = readTiers(Paths.get(args[a]));
        Path report = Paths.get(args[a + 2]);

        List<Class<?>> classes = new ArrayList<>();
        final Set<String> classNames = new HashSet<>();
        for (int i = a + 3; i < args.length; i++) {
            classes.add(Class.forName(args[i]));
            classNames.add(args[i]);
        }
        Request all = Request.classes(classes.toArray(new Class<?>[0]));
        List<Description> tests = new ArrayList<>();
        leaves(all.getRunner().getDescription(), tests);

        // NMA_TEST_METHODS (B2e-2): a commit's check runs the methods it adds or changes. A class named there runs only
        // its named methods; a class it does not name runs in full. Each name must match a test of the given classes.
        final Map<String, Set<String>> methodsByClass = new HashMap<>();
        String methods = System.getenv("NMA_TEST_METHODS");
        if (methods != null && !methods.trim().isEmpty()) {
            for (String m : methods.trim().split("[,\\s]+")) {
                int hash = m.indexOf('#');
                if (hash <= 0 || hash == m.length() - 1) {
                    fail("NMA_TEST_METHODS: '" + m + "' is not Class#method");
                }
                String cls = m.substring(0, hash);
                String method = m.substring(hash + 1);
                String full = null;
                for (Description d : tests) {
                    if ((d.getClassName().equals(cls) || d.getClassName().endsWith("." + cls))
                            && method.equals(baseMethod(d.getMethodName()))) {
                        full = d.getClassName();
                    }
                }
                if (full == null) {
                    fail("NMA_TEST_METHODS names " + m + ", which is not a test of the given classes");
                }
                methodsByClass.computeIfAbsent(full, k -> new HashSet<>()).add(method);
            }
            System.out.println("Methods: " + methodsByClass);
        }

        for (String name : entries.keySet()) {
            int hash = name.indexOf('#');
            boolean found = false;
            if (hash < 0) {
                found = classNames.contains(name);
            } else {
                for (Description d : tests) {
                    if (name.equals(d.getClassName() + "#" + baseMethod(d.getMethodName()))) {
                        found = true;
                        break;
                    }
                }
            }
            if (!found) {
                fail("the tiers file names " + name + ", which is not a test class or a test of this suite");
            }
        }

        int selected = 0;
        Set<String> selectedClasses = new HashSet<>();
        for (Description d : tests) {
            if (wanted(d, tier, entries, methodsByClass)) {
                selected++;
                selectedClasses.add(d.getClassName());
                if (list) {
                    System.out.println(d.getClassName() + "#" + d.getMethodName() + "\t" + tierOf(d, entries));
                }
            }
        }
        if (list) {
            System.exit(0);
        }

        System.out.println("JUnit version " + junit.runner.Version.id());
        System.out.println("Tier " + tier + ": " + selected + " of " + tests.size() + " tests selected, in "
                + selectedClasses.size() + " classes.");
        JUnitCore core = new JUnitCore();
        core.addListener(new TextListener(System.out));
        Watchdog.start(core, report.toAbsolutePath().getParent()); // a test JVM that stops moving names its threads
        final Map<String, long[]> perClass = new LinkedHashMap<>();
        core.addListener(new RunListener() {
            @Override
            public void testSuiteStarted(Description d) {
                if (classNames.contains(d.getClassName()) && !perClass.containsKey(d.getClassName())) {
                    perClass.put(d.getClassName(), new long[] {System.nanoTime(), -1, 0});
                }
            }

            @Override
            public void testSuiteFinished(Description d) {
                long[] t = perClass.get(d.getClassName());
                if (t != null && classNames.contains(d.getClassName())) {
                    t[1] = System.nanoTime() - t[0];
                }
            }

            @Override
            public void testFinished(Description d) {
                long[] t = perClass.get(d.getClassName());
                if (t != null) {
                    t[2]++;
                }
            }
        });
        Request request = "all".equals(tier) && methodsByClass.isEmpty() ? all : all.filterWith(new Filter() {
            @Override
            public boolean shouldRun(Description d) {
                if (d.isTest()) {
                    return wanted(d, tier, entries, methodsByClass);
                }
                for (Description child : d.getChildren()) {
                    if (shouldRun(child)) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public String describe() {
                return "tier " + tier;
            }
        });
        long t0 = System.nanoTime();
        Result r = core.run(request);
        long seconds = (System.nanoTime() - t0) / 1000000000L;
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(report, StandardCharsets.UTF_8))) {
            w.println("#run\ttier " + tier + "\ttests " + r.getRunCount() + "\tfailures " + r.getFailureCount()
                    + "\tignored " + r.getIgnoreCount() + "\tseconds " + seconds);
            w.println("#class\tseconds (wall, with its @BeforeClass and @AfterClass)\ttests run");
            for (Map.Entry<String, long[]> e : perClass.entrySet()) {
                long[] t = e.getValue();
                w.println(e.getKey() + "\t" + String.format(java.util.Locale.ROOT, "%.1f", t[1] / 1e9) + "\t" + t[2]);
            }
        }
        System.exit(r.wasSuccessful() ? 0 : 1);
    }

    /** Whether a test runs: in the tier, and, when its class has named methods (NMA_TEST_METHODS), one of them. */
    static boolean wanted(Description d, String tier, Map<String, String> entries, Map<String, Set<String>> methodsByClass) {
        if (!"all".equals(tier) && !tier.equals(tierOf(d, entries))) {
            return false;
        }
        Set<String> named = methodsByClass.get(d.getClassName());
        return named == null || named.contains(baseMethod(d.getMethodName()));
    }

    /** The tier of one test: its class#method line, else its class's line, else fast. */
    static String tierOf(Description d, Map<String, String> entries) {
        String byMethod = entries.get(d.getClassName() + "#" + baseMethod(d.getMethodName()));
        if (byMethod != null) {
            return byMethod;
        }
        String byClass = entries.get(d.getClassName());
        return byClass != null ? byClass : "fast";
    }

    /** A parameterised test's name without its "[index]" suffix. */
    static String baseMethod(String method) {
        if (method == null) {
            return "";
        }
        int bracket = method.indexOf('[');
        return bracket < 0 ? method : method.substring(0, bracket);
    }

    static void leaves(Description d, List<Description> out) {
        if (d.isTest()) {
            out.add(d);
        }
        for (Description child : d.getChildren()) {
            leaves(child, out);
        }
    }

    /** Lines "name TAB tier"; '#' starts a comment line; tiers slow, timing (or fast, to say it outright). */
    static Map<String, String> readTiers(Path file) throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        int n = 0;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            n++;
            String s = line.trim();
            if (s.isEmpty() || s.startsWith("#")) {
                continue;
            }
            String[] p = s.split("\\s+");
            if (p.length != 2 || !Arrays.asList("fast", "slow", "timing").contains(p[1])) {
                fail(file + " line " + n + ": expected 'class[#method] slow|timing|fast', read '" + s + "'");
            }
            if (entries.put(p[0], p[1]) != null) {
                fail(file + " line " + n + ": " + p[0] + " is listed twice");
            }
        }
        return entries;
    }

    static void fail(String message) {
        System.out.println("ERROR (TierRunner): " + message);
        System.exit(2);
    }

    /**
     * When no test has ended for NMA_TEST_WATCHDOG_MINUTES (default 5; 0 switches it off), every thread's stack, with
     * the monitors and locks it holds and the one it waits for, and its CPU time, is written to a file in
     * NMA_TEST_WATCHDOG_DIR (default the report's folder), and the JVM ends itself with status 97. A JVM whose threads
     * cannot be read (one that never reaches a safepoint) writes nothing: the file's absence says so.
     * <p>
     * A check (every 10 s at most) that comes more than 30 s after its time prints one line with the time and how long
     * the test JVM did not run: a whole-process stop (a paused JVM, a machine short of memory) holds back every
     * thread, this one too, so the dump written after it cannot name it. The limits, the dump and the status are as
     * without it.
     */
    static final class Watchdog extends RunListener implements Runnable {
        private final long limit;
        private final Path dir;
        private volatile long lastEnd = System.nanoTime();
        private volatile String running = "(none started)";
        private volatile String ended = "(none ended)";

        private Watchdog(long limit, Path dir) {
            this.limit = limit;
            this.dir = dir;
        }

        static void start(JUnitCore core, Path reportDir) {
            String m = System.getenv("NMA_TEST_WATCHDOG_MINUTES");
            double minutes = m == null || m.trim().isEmpty() ? 5 : Double.parseDouble(m.trim());
            if (minutes <= 0) {
                return;
            }
            String d = System.getenv("NMA_TEST_WATCHDOG_DIR");
            Watchdog w = new Watchdog((long) (minutes * 60e9), d == null || d.trim().isEmpty() ? reportDir : Paths.get(d.trim()));
            core.addListener(w);
            Thread t = new Thread(w, "nma-test-watchdog");
            t.setDaemon(true);
            t.start();
            System.out.println("Watchdog: a dump of every thread after " + minutes + " min with no test ended, in " + w.dir);
        }

        @Override
        public void testStarted(Description d) {
            running = d.getDisplayName();
        }

        @Override
        public void testFinished(Description d) {
            ended = d.getDisplayName();
            lastEnd = System.nanoTime();
        }

        /** A check later than this after its time says how long the JVM did not run. */
        static final long LATE_NANOS = 30000000000L;

        /**
         * The line a check prints when it came more than 30 s after its time, else null: its sleep of stepMillis began
         * at checked and it ran at now (both System.nanoTime). The JVM did not run for at least the lateness and at most
         * one step more, as the stop may have begun anywhere in the sleep.
         */
        static String lateLine(long checked, long now, long stepMillis, java.util.Date at) {
            long late = now - checked - stepMillis * 1000000L;
            if (late <= LATE_NANOS) {
                return null;
            }
            long most = (late + stepMillis * 1000000L + 999999999L) / 1000000000L;
            return "Watchdog " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(at) + ": a check came "
                    + late / 1000000000L + " s after its time; the test JVM did not run for " + late / 1000000000L
                    + " to " + most + " s";
        }

        @Override
        public void run() {
            long step = Math.min(10000L, Math.max(1000L, limit / 6000000L));
            long checked = 0;
            boolean slept = false;
            while (true) {
                long now = System.nanoTime();
                boolean due = now - lastEnd >= limit;
                String late = slept ? lateLine(checked, now, step, new java.util.Date()) : null;
                if (late != null) {
                    System.out.println("\n" + late);
                }
                if (due) {
                    break;
                }
                checked = System.nanoTime();
                slept = true;
                try {
                    Thread.sleep(step);
                } catch (InterruptedException e) {
                    return;
                }
            }
            java.lang.management.ThreadMXBean mx = java.lang.management.ManagementFactory.getThreadMXBean();
            String pid = java.lang.management.ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
            StringBuilder s = new StringBuilder("Watchdog dump " + new java.util.Date() + ", JVM " + pid + ", "
                    + System.getProperty("os.arch") + " " + System.getProperty("java.vm.version") + "\nno test ended for "
                    + (System.nanoTime() - lastEnd) / 1000000000L + " s; running: " + running + "; last ended: " + ended
                    + "\nheap used " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576
                    + " of " + Runtime.getRuntime().maxMemory() / 1048576 + " MB\n");
            long[] dead = mx.findDeadlockedThreads();
            s.append("deadlocked threads: ").append(dead == null ? "none" : Arrays.toString(dead)).append("\n\n");
            for (java.lang.management.ThreadInfo t : mx.dumpAllThreads(mx.isObjectMonitorUsageSupported(), mx.isSynchronizerUsageSupported())) {
                s.append('"').append(t.getThreadName()).append("\" id=").append(t.getThreadId()).append(' ').append(t.getThreadState())
                        .append(" cpu ").append(mx.isThreadCpuTimeSupported() ? mx.getThreadCpuTime(t.getThreadId()) / 1000000L + " ms" : "?");
                if (t.getLockName() != null) {
                    s.append(" waits for ").append(t.getLockName()).append(t.getLockOwnerName() == null ? ""
                            : " held by \"" + t.getLockOwnerName() + "\" id=" + t.getLockOwnerId());
                }
                s.append('\n');
                StackTraceElement[] frames = t.getStackTrace();
                for (int i = 0; i < frames.length; i++) {
                    s.append("    at ").append(frames[i]).append('\n');
                    for (java.lang.management.MonitorInfo mi : t.getLockedMonitors()) {
                        if (mi.getLockedStackDepth() == i) {
                            s.append("      - holds ").append(mi).append('\n');
                        }
                    }
                }
                for (java.lang.management.LockInfo li : t.getLockedSynchronizers()) {
                    s.append("    holds lock ").append(li).append('\n');
                }
                s.append('\n');
            }
            Path f = dir.resolve("watchdog-" + pid + ".txt");
            try {
                Files.createDirectories(dir);
                Files.write(f, s.toString().getBytes(StandardCharsets.UTF_8));
                System.out.println("\nWATCHDOG: no test ended for " + limit / 60000000000.0 + " min; running: " + running
                        + "; every thread written to " + f + "; the JVM ends (97).");
            } catch (IOException e) {
                System.out.println("\nWATCHDOG: no test ended; the dump could not be written (" + e + "):\n" + s);
            }
            System.out.flush();
            Runtime.getRuntime().halt(97);
        }
    }
}
