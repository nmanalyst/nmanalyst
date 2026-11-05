package cz.caver.nma.workspace;

import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.color.ColorSchemeListener;
import com.caversoft.color.ColorSchemeManager;
import com.caversoft.configuration.Configuration;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.util.CrossPlatformWorkspaceManager;
import cz.caver.workspace.impl.StructureDirectoryRegistry;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

/**
 * A workspace load leaves the CAVER run folder the workspace recorded as its computation left it: the load reads the
 * run from the copy it extracted from the workspace's data, as a load on a machine without the recorded folder does.
 * <p>
 * The run is the case study's frozen CAVER run (out_20260815230618_outp, 21 files, 85 tunnels) with its structure
 * file, copied from the data repository (property nma.data.repo, else NMA_DATA_REPO, else ~/nmanalyst-data) into this
 * test's own home; the data repository is only read. The folder the workspace records sits in the test's caver3
 * folder under the run's name, as a run computed on this machine does. The test records that folder's sha256 list
 * before and after a load, the folder the loaded result reads, and the loaded tunnels (count, and each tunnel's id,
 * name and length, the length as that folder's tunnel_characteristics.csv gives it), against the run's own and those
 * of a second load made without the recorded folder. The workspace stores the run's tunnels as CAVER's reload builds
 * them (cluster id, rank, CAVER's name), so the comparison holds whichever way the load got its tunnels. Without the data repository the test is skipped (it fails
 * instead under nma.batch.required).
 * <p>
 * Each load runs CAVER's full reload of the run (its recompute writes warnings.txt, data/times.txt and log_loading.txt
 * into the folder it reloads): the colour services it colours the tunnels with are set up as the colour module's
 * installer sets them up at each start, so the reload completes whether the test runs alone or after others, and the
 * test fails if a reload stops (the tunnel controller would then restore the tunnels from the stored state).
 *
 * @author Pierre Bedoucha
 */
public class LoadLeavesRecordedRunFolderTest {

    private static final String RUN = "out_20260815230618_outp";
    private static final String PDB = "output(1)_4tpo-2-2.pdb";
    private static final String STRUCTURE = "outp";
    private static final String CHARACTERISTICS = "analysis/tunnel_characteristics.csv";
    private static final String IDS = "analysis/ids_and_clusters.csv";

    private static TunnelController tunnels;

    /**
     * The session's colour schemes, which CAVER's reload colours the tunnels with, set up as the colour module's
     * installer sets them up at each start: the folder of user schemes in the caver3 home, given before the schemes are
     * read (the loader, built while the controllers install, asks for them before a test could give it). A test has no
     * colour window, so no colouring panel listens to the schemes (a panel the stand-in window manager builds at once,
     * before its controller's strategies, would fail on each scheme added).
     */
    public static final class ColoursOfATest extends ColorSchemeManager {

        static {
            Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
            configuration.introduceParameter("CAVER_COLORS_DIR",
                    new File((String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR), "colors").toString());
        }

        @Override
        public void addListener(ColorSchemeListener listener) {
        }
    }

    @BeforeClass
    public static void installTheControllers() throws Exception {
        RoundTrip.install(TunnelController.class, ColoursOfATest.class, CaverRunFoldersRoundTripTest.AnsweringDialogs.class,
                FailedSaveIsNotSavedTest.RecordingLifecycleManager.class);
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
        assertNotNull(tunnels);
        // CAVER's own files (its bin folder, config.txt) in the test's caver3 folder, as the tunnel module's installer
        // puts them in the user's at each start: a reload reads them
        Caver3.init();
    }

    @AfterClass
    public static void putBack() {
        RoundTrip.uninstall();
    }

    @After
    public void emptyTheSession() throws Exception {
        forgetTheTunnels();
        RoundTrip.clearSession();
    }

    @Test
    public void aLoadReadsItsOwnCopyAndLeavesTheRecordedFolderUnchanged() throws Exception {
        String repository = System.getProperty("nma.data.repo", System.getenv("NMA_DATA_REPO"));
        File data = new File(repository != null ? repository : System.getenv("HOME") + "/nmanalyst-data");
        File frozenRun = new File(data, "nmanalyst/caver3/" + RUN);
        File frozenPdb = new File(data, "nmanalyst/" + PDB);
        String missing = "the frozen run and its structure are not in the data repository " + data;
        if (Boolean.getBoolean("nma.batch.required")) {
            assertTrue(missing, frozenRun.isDirectory() && frozenPdb.isFile());
        } else {
            Assume.assumeTrue(missing, frozenRun.isDirectory() && frozenPdb.isFile());
        }

        File pdb = new File(RoundTrip.folder("structures"), PDB);
        Files.copy(frozenPdb.toPath(), pdb.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
        Structure structure = RoundTrip.open(pdb, STRUCTURE);

        // the run's tunnels as CAVER's reload builds them from its output (cluster id, rank, and the name CAVER gives
        // by rank), stored in the workspace; the workspace records the run's folder in the caver3 folder, as a
        // computation on this machine leaves it
        File recorded = copyOf(frozenRun, new File(caver3(), RUN));
        TunnelResult result = new TunnelResult(1, new Site(structure, SiteSource.PDB), new HashSet<String>());
        result.setName("Tunnels 1");
        for (Map.Entry<Integer, Integer> cluster : clusters(frozenRun).entrySet()) {
            Tunnel tunnel = new Tunnel(cluster.getValue());
            tunnel.setPriority(cluster.getKey());
            tunnel.setName(String.format(Locale.ROOT, "tun_cl_%03d_1", cluster.getKey()));
            result.addTunnel(tunnel);
        }
        result.setComputationDirectory(recorded);
        tunnels.addTunnelResult(structure, result);
        List<String> expected = tunnelsOf(result, frozenRun);
        File cws = new File(RoundTrip.folder("saved"), "run.cws");
        members();
        assertTrue("the save failed", RoundTrip.workspace.save(cws, false, true));

        Map<String, String> before = sha256s(recorded);
        Map<String, Long> timesBefore = modified(recorded);
        int reloadsStopped = stoppedReloads();
        String firstLoad = load(cws);
        Map<String, String> after = sha256s(recorded);
        Map<String, Long> timesAfter = modified(recorded);
        TunnelResult loaded = tunnels.getTunnelResults(RoundTrip.structure(STRUCTURE)).get(0);
        File firstFolder = loaded.getComputationDirectory();
        List<String> first = tunnelsOf(loaded, firstFolder);

        // a second load without the recorded folder, as on a machine that has only the workspace
        File away = new File(RoundTrip.folder("away"), RUN);
        Files.move(recorded.toPath(), away.toPath());
        String secondLoad = load(cws);
        TunnelResult second = tunnels.getTunnelResults(RoundTrip.structure(STRUCTURE)).get(0);
        File secondFolder = second.getComputationDirectory();
        List<String> secondTunnels = tunnelsOf(second, secondFolder);
        Files.move(away.toPath(), recorded.toPath());

        List<String> changed = new ArrayList<>();
        List<String> written = new ArrayList<>();
        for (String file : before.keySet()) {
            if (!before.get(file).equals(after.get(file))) {
                changed.add(file);
            }
            if (!timesBefore.get(file).equals(timesAfter.get(file))) {
                written.add(file);
            }
        }
        System.out.println("LoadLeavesRecordedRunFolderTest: recorded folder " + before.size() + " files before the "
                + "load, " + after.size() + " after; changed by the load (sha256): " + changed + "; written (time): "
                + written);
        System.out.println("LoadLeavesRecordedRunFolderTest: the first load read " + firstFolder + " (its own copy is "
                + RUN + "_" + firstLoad + "); the second load read " + secondFolder.getName());
        System.out.println("LoadLeavesRecordedRunFolderTest: tunnels " + expected.size() + " in the run, " + first.size()
                + " first load, " + secondTunnels.size() + " second load; CAVER reloads stopped, tunnels restored from "
                + "the stored state: " + (stoppedReloads() - reloadsStopped) + " (0: CAVER reloaded the tunnels)");
        System.out.println("LoadLeavesRecordedRunFolderTest: first load's tunnels: " + first);

        assertEquals("the files of the recorded run folder", before.keySet(), after.keySet());
        assertEquals("the load changed the recorded run folder", Collections.emptyList(), changed);
        assertEquals("the load wrote into the recorded run folder", Collections.emptyList(), written);
        assertEquals("the load did not read its own copy", new File(caver3(), RUN + "_" + firstLoad), firstFolder);
        assertEquals("the second load did not read its own copy", new File(caver3(), RUN + "_" + secondLoad),
                secondFolder);
        assertEquals("the first load's tunnels", expected, first);
        assertEquals("the second load's tunnels", expected, secondTunnels);
        assertEquals("CAVER's reload stopped and the tunnels came from the stored state:\n"
                + RoundTrip.linesWith("Could not reload CAVER 3 results"), reloadsStopped, stoppedReloads());
    }

    /** The log's lines so far saying a CAVER reload stopped, its tunnels then restored from the stored state. */
    private static int stoppedReloads() {
        int count = 0;
        for (String line : RoundTrip.log.lines) {
            if (line.contains("Could not reload CAVER 3 results")) {
                count++;
            }
        }
        return count;
    }

    /**
     * Each tunnel as "rank id name length", by rank: its length in Angstrom to three decimals as the folder's CAVER
     * output gives it for that rank. The same whether CAVER reloaded the tunnels or they came from the stored state.
     */
    private static List<String> tunnelsOf(TunnelResult result, File folder) throws IOException {
        Map<Integer, String> lengths = lengths(folder);
        Map<Integer, String> lines = new TreeMap<>();
        for (Tunnel t : result) {
            lines.put(t.getPriority(), t.getPriority() + " " + t.getId() + " " + t.getName() + " "
                    + lengths.getOrDefault(t.getPriority(), "no length"));
        }
        return new ArrayList<>(lines.values());
    }

    /** Each tunnel cluster's id in the run folder's ids_and_clusters.csv, by its rank (cluster priority). */
    private static Map<Integer, Integer> clusters(File folder) throws IOException {
        Map<Integer, Integer> ids = new TreeMap<>();
        List<String> lines = Files.readAllLines(new File(folder, IDS).toPath(), StandardCharsets.US_ASCII);
        for (String line : lines.subList(1, lines.size())) {
            String[] cells = line.split(",");
            ids.put(Integer.parseInt(cells[1].trim()), Integer.parseInt(cells[2].trim()));
        }
        return ids;
    }

    /** Each tunnel cluster's length in the run folder's tunnel_characteristics.csv, by its rank (one snapshot). */
    private static Map<Integer, String> lengths(File folder) throws IOException {
        Map<Integer, String> lengths = new TreeMap<>();
        File csv = new File(folder, CHARACTERISTICS);
        if (!csv.isFile()) {
            return lengths;
        }
        List<String> lines = Files.readAllLines(csv.toPath(), StandardCharsets.US_ASCII);
        for (String line : lines.subList(1, lines.size())) {
            String[] cells = line.split(",");
            lengths.put(Integer.parseInt(cells[1].trim()),
                    String.format(Locale.ROOT, "%.3f", Double.parseDouble(cells[7].trim())));
        }
        return lengths;
    }

    private static File caver3() {
        return new File(RoundTrip.home, "caver3");
    }

    /** A copy of the folder at the target, every file with its time. */
    private static File copyOf(File folder, File target) throws IOException {
        Path from = folder.toPath();
        try (Stream<Path> paths = Files.walk(from)) {
            for (Path p : paths.collect(Collectors.toList())) {
                Path to = target.toPath().resolve(from.relativize(p).toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(to);
                } else {
                    Files.copy(p, to, StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        }
        return target;
    }

    /** The sha256 of every file under the folder, by its path in the folder. */
    private static Map<String, String> sha256s(File folder) throws Exception {
        Map<String, String> sums = new TreeMap<>();
        Path root = folder.toPath();
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path p : paths.filter(Files::isRegularFile).collect(Collectors.toList())) {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream in = Files.newInputStream(p)) {
                    byte[] buffer = new byte[65536];
                    for (int n = in.read(buffer); n > 0; n = in.read(buffer)) {
                        digest.update(buffer, 0, n);
                    }
                }
                StringBuilder hex = new StringBuilder();
                for (byte b : digest.digest()) {
                    hex.append(String.format("%02x", b));
                }
                sums.put(root.relativize(p).toString(), hex.toString());
            }
        }
        return sums;
    }

    /** The modification time of every file under the folder, by its path in the folder. */
    private static Map<String, Long> modified(File folder) throws IOException {
        Map<String, Long> times = new TreeMap<>();
        Path root = folder.toPath();
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path p : paths.filter(Files::isRegularFile).collect(Collectors.toList())) {
                times.put(root.relativize(p).toString(), Files.getLastModifiedTime(p).toMillis());
            }
        }
        return times;
    }

    /** The members of a save or a load in the application's order, without what a test JVM cannot build. */
    private static void members() throws Exception {
        RoundTrip.isolate();
        Field listeners = TunnelController.class.getDeclaredField("tunnelEventListeners");
        listeners.setAccessible(true);
        ((List<?>) listeners.get(tunnels)).clear();
        RoundTrip.workspace.addWorkspaceListener(tunnels);
    }

    /** Opens the workspace into an emptied session, a second after any earlier load, and returns its time suffix. */
    private static String load(File cws) throws Exception {
        forgetTheTunnels();
        RoundTrip.clearSession();
        SimpleDateFormat second = new SimpleDateFormat("yyyyMMddHHmmss");
        String earlier = second.format(new Date());
        while (second.format(new Date()).equals(earlier)) {
            Thread.sleep(50);
        }
        members();
        assertTrue("the load failed", RoundTrip.workspace.load(cws));
        return ((CrossPlatformWorkspaceManager) Lookup.getDefault().lookup(StructureDirectoryRegistry.class))
                .getCurrentWorkspaceTimestamp();
    }

    /** The tunnel controller forgets the session's tunnel results, as the removal of their structures makes it do. */
    @SuppressWarnings("unchecked")
    private static void forgetTheTunnels() throws Exception {
        Field results = TunnelController.class.getDeclaredField("tunnelResults");
        results.setAccessible(true);
        ((Map<Structure, List<TunnelResult>>) results.get(tunnels)).clear();
    }
}
