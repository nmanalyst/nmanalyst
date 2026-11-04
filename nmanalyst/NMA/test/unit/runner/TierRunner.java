import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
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
            if ("all".equals(tier) || tier.equals(tierOf(d, entries))) {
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
        Request request = "all".equals(tier) ? all : all.filterWith(new Filter() {
            @Override
            public boolean shouldRun(Description d) {
                if (d.isTest()) {
                    return tier.equals(tierOf(d, entries));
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
}
