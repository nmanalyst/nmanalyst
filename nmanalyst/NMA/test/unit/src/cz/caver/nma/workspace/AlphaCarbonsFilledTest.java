package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import cz.caver.nma.model.ModeTrajectory;
import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Chain.getAlphaCarbons assigns its list, then fills it, with no lock, and the ranking's workers reach it. NMA fills it
 * once on the calling thread before any workers start; the structure module is not changed. Without that fill, a run met a
 * NullPointerException once and one mode's score 12% off once in a JVM where nothing had drawn the structure.
 */
public class AlphaCarbonsFilledTest {

    private static final int RUNS = 10;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static Field filled() throws Exception {
        Field f = Chain.class.getDeclaredField("alphaCarbons");
        f.setAccessible(true);
        return f;
    }

    /** The one place every trajectory and exploration passes on its caller's thread: the chains' lists are full after it. */
    @Test
    public void aTrajectoryFillsTheChainsAlphaCarbonsWhereItIsBuilt() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "alpha");
        try {
            Field list = filled();
            for (Chain c : s.getChains()) {
                list.set(c, null);
            }
            List<String> chains = NetworkFixture.chosenChains(s);
            new ModeTrajectory.Builder(s, null).chains(s.getChains().stream().filter(c -> chains.contains(c.getIdentifier())).collect(Collectors.toList())).amplitude(5f).build();
            for (Chain c : s.getChains()) {
                assertNotNull("chain " + c.getIdentifier() + " unfilled after the trajectory was built", list.get(c));
            }
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** Ten fresh JVMs with nothing drawn, in parallel so that they crowd each other: each the reference's scores, in order. */
    @Test
    public void theRankingInFreshJvmsGivesTheReferencesScores() throws Exception {
        Properties data = new Properties();
        try (FileInputStream in = new FileInputStream(ReferenceNetData.dataFile())) {
            data.load(in);
        }
        String wanted = data.getProperty("outp.ranking_top20");
        assertNotNull(wanted);
        String java = new File(System.getProperty("java.home"), "bin/java").getPath();
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)));
        List<Future<String>> runs = new ArrayList<>();
        for (int i = 0; i < RUNS; i++) {
            final int run = i;
            runs.add(pool.submit(() -> {
                File dir = RoundTrip.folder("fresh/" + run);
                File home = new File(dir, "home");
                new File(home, "prefs").mkdirs();
                File tmp = new File(dir, "tmp");
                tmp.mkdirs();
                File answer = new File(dir, "answer.txt");
                Process p = new ProcessBuilder(java, "-Xmx2g", "-Dnetbeans.full.hack=true", "-Duser.home=" + home, "-Djava.util.prefs.userRoot=" + home + "/prefs",
                        "-Djava.io.tmpdir=" + tmp, "-cp", System.getProperty("java.class.path"), AlphaCarbonsFreshJvm.class.getName(), answer.getPath())
                        .directory(NetworkFixture.suite()).redirectErrorStream(true).redirectOutput(new File(dir, "out.txt")).start();
                if (!p.waitFor(600, TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                    return "TIMED OUT";
                }
                return answer.isFile() ? new String(Files.readAllBytes(answer.toPath()), StandardCharsets.UTF_8) : "NO ANSWER, exit " + p.exitValue();
            }));
        }
        pool.shutdown();
        List<String> wrong = new ArrayList<>();
        for (Future<String> run : runs) {
            String got = run.get();
            if (!wanted.equals(got)) {
                wrong.add(got.length() > 200 ? got.substring(0, 200) : got);
            }
        }
        assertEquals("runs of " + RUNS + " off the reference", new ArrayList<String>(), wrong);
        assertTrue(RUNS > 0);
    }
}
