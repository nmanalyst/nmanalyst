package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataset;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * The lines and files the case study's scripts read are written the same under every default locale (round BZ apply 102
 * B2c-2, step 7): the TRAJ_FRAME, TRAJ_GATE, TRAJ_GATE_SPHERE, RANK_DUMP and [CONFORMER_PROVENANCE] lines, the SNMV
 * chart's .dat.debug.txt and the charts' .sphere.debug-2.txt. Each is produced under en_US, nb_NO and cs_CZ (whose
 * decimal separator is a comma) by the application's own writer: the formatters directly, the TRAJ_GATE lines and the
 * provenance lines from a real trajectory on outp with the case study's tunnel, the debug files from a real SNMV chart.
 * Every output under nb_NO and cs_CZ must equal the en_US one, the debug-2 file's creation-time lines aside; and NMA's
 * start pins the default locale to en_US. With LOCALE_OUT set, the en_US outputs are written there, to compare them
 * with another commit's.
 *
 * @author Pierre Bedoucha
 */
public class LocaleWritersTest {

    private static final Locale NB_NO = new Locale("nb", "NO");
    private static final Locale CS_CZ = new Locale("cs", "CZ");
    private static Locale before;
    private static Locale beforeFormat;
    private static Locale beforeDisplay;
    private static Structure structure;
    private static NMAResult result;
    private static Tunnel tunnel;
    private static NMADataset snmv;

    @BeforeClass
    public static void install() throws Exception {
        before = Locale.getDefault();
        beforeFormat = Locale.getDefault(Locale.Category.FORMAT);
        beforeDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        Locale.setDefault(Locale.US);
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        structure = NetworkFixture.open(NetworkFixture.outp(), "locale_w");
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, structure));
        result = NetworkFixture.modes(structure);
        NetworkFixture.nma.getInitialPositionMapByStruct(structure, 0);
        RoundTrip.structures.setActiveStructure(structure);
        tunnel = ReferenceNetData.caseStudyTunnel(structure);
        tunnel.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        NetworkFixture.nma.setActiveTunnel(tunnel, true);
        NetworkFixture.nma.setAmplitude2SliderValue(5f);
        NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        NetworkFixture.nma.testModeExploration(structure, false);
        ChartStopTest.settle(NetworkFixture.nma.computeLocalSpheresChart(result, tunnel, false, false, false, false, false));
        snmv = (NMADataset) NetworkFixture.nma.getDataset(cz.caver.nma.NMADataType.NMA);
        assertTrue("an SNMV chart to write", snmv != null && !snmv.getDataItems().isEmpty());
    }

    @AfterClass
    public static void uninstall() throws Exception {
        restore();
        try {
            ChartStopTest.waitForCharts();
            NetworkFixture.close(structure);
        } finally {
            NetworkFixture.nma.setDataset(cz.caver.nma.NMADataType.NMA, null);
            NetworkFixture.uninstall();
        }
    }

    private static void restore() {
        Locale.setDefault(before);
        Locale.setDefault(Locale.Category.FORMAT, beforeFormat);
        Locale.setDefault(Locale.Category.DISPLAY, beforeDisplay);
    }

    @Test
    public void theScriptsLinesAndFilesDoNotDependOnTheLocale() throws Exception {
        Map<String, String> english = outputs(Locale.US, "en_US");
        // B2c-3's two outputs carry numbers, or their comparison could not fail
        for (String key : new String[]{"[JUMP_DIAG] sphere parts of a trajectory", "load-time .dat.sphere.debug.txt"}) {
            assertTrue(key + " holds numbers under en_US: " + clip(english.get(key)),
                    english.get(key) != null && english.get(key).matches("(?s).*\\d\\.\\d.*"));
        }
        String out = System.getenv("LOCALE_OUT");
        if (out != null) {
            File folder = new File(out);
            folder.mkdirs();
            for (Map.Entry<String, String> e : english.entrySet()) {
                Files.write(new File(folder, e.getKey().replaceAll("[^A-Za-z0-9_.-]", "_") + ".txt").toPath(),
                        e.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        List<String> differ = new ArrayList<>();
        for (Locale locale : new Locale[]{NB_NO, CS_CZ}) {
            Map<String, String> other = outputs(locale, locale.toString());
            for (Map.Entry<String, String> e : english.entrySet()) {
                String o = other.get(e.getKey());
                if (!e.getValue().equals(o)) {
                    differ.add(locale + " " + e.getKey() + ": " + firstDifference(e.getValue(), o));
                }
            }
        }
        assertEquals("the outputs that depend on the default locale:\n" + String.join("\n", differ), new ArrayList<String>(), differ);
    }

    /** NMA's start pins the default locale to en_US, in every category, whatever the JVM started with. */
    @Test
    public void nmasStartPinsTheLocaleToEnUs() throws Exception {
        try {
            Locale.setDefault(NB_NO);
            Method pin;
            try {
                pin = cz.caver.nma.Installer.class.getDeclaredMethod("pinLocale");
            } catch (NoSuchMethodException absent) {
                fail("NMA's Installer has no pinLocale at this commit");
                return;
            }
            pin.setAccessible(true);
            pin.invoke(null);
            assertEquals("the default locale", Locale.US, Locale.getDefault());
            assertEquals("its format category", Locale.US, Locale.getDefault(Locale.Category.FORMAT));
            assertEquals("its display category", Locale.US, Locale.getDefault(Locale.Category.DISPLAY));
        } finally {
            restore();
        }
    }

    // ---------------------------------------------------------------- the outputs, under one locale

    private static Map<String, String> outputs(Locale locale, String label) throws Exception {
        Map<String, String> o = new LinkedHashMap<>();
        Locale.setDefault(locale);
        try {
            // RANK_DUMP: a row with and without its two directions, and the header
            Method row = declared(NMAController.class, "rankDumpRow");
            o.put("RANK_DUMP row", (String) row.invoke(null, 1, 11, 0.012345678, new double[]{0.5, -0.25}));
            o.put("RANK_DUMP row, no directions", (String) row.invoke(null, 3, 12, 0.125, null));
            o.put("RANK_DUMP header", call(NMAController.class, "rankDumpHeader", "outp", "tun_cl_025_1", 60, "FULL_SC", 5.0f,
                    0, 0, 124, "rule"));
            // TRAJ_FRAME: its head, its distance, gate and RMSD parts
            o.put("TRAJ_FRAME head", call(NMAController.class, "trajFrameHead", 4, 12.5, -12.4999, 1, tunnel, 56, 0, 0.5578f, 50, 0));
            o.put("TRAJ_FRAME distance part", (String) declared(NMAController.class, "trajFrameDistance")
                    .invoke(null, new Vector3f(1.25f, 2.5f, -3.75f), new Vector3f(4.5f, -1.125f, 0.5f)));
            Class<?> gateClass = Class.forName(NMAController.class.getName() + "$TrajFrameGate");
            Constructor<?> newGate = gateClass.getDeclaredConstructor(int.class, float.class, float.class);
            newGate.setAccessible(true);
            Object gate = newGate.newInstance(1, 1.2345f, 1.3456f);
            List<Vector4f> estimated = Arrays.asList(new Vector4f(1f, 2f, 3f, 1.5f), new Vector4f(1.5f, 2.5f, 3.5f, 1.2345f),
                    new Vector4f(2f, 3f, 4f, 1.75f));
            List<Vector4f> caver = Arrays.asList(new Vector4f(1f, 2f, 3f, 1.55f), new Vector4f(1.5f, 2.5f, 3.5f, 1.3456f),
                    new Vector4f(2f, 3f, 4f, 1.8f));
            Method gatePart = declared(NMAController.class, "trajFrameGatePart");
            o.put("TRAJ_FRAME gate part", (String) gatePart.invoke(null, gate, estimated, false));
            o.put("TRAJ_FRAME gate part, mid frame", (String) gatePart.invoke(null, gate, estimated, true));
            o.put("TRAJ_FRAME gate part, fewer spheres", (String) gatePart.invoke(null, gate, estimated.subList(0, 1), false));
            // the TRAJ_GATE_SPHERE lines, as the logger receives them
            List<String> logged = captured(() -> declared(NMAController.class, "logTrajGateSpheres").invoke(null,
                    NetworkFixture.tunnel(structure, "probe", caver), estimated, caver, 1));
            o.put("TRAJ_GATE_SPHERE lines", String.join("\n", logged));
            // a real trajectory: its TRAJ_GATE and TRAJ_GATE_SPHERE lines, its provenance lines, its RMSD part
            int from = RoundTrip.log.lines.size();
            ModeTrajectory[] made = new ModeTrajectory[1];
            List<String> sweep = captured(() -> made[0] = trajectory());
            o.put("TRAJ_GATE lines of a trajectory", sweep.stream().filter(l -> l.startsWith("TRAJ_GATE"))
                    .collect(Collectors.joining("\n")));
            List<String> all = new ArrayList<>(RoundTrip.log.lines);
            o.put("[CONFORMER_PROVENANCE] lines of a trajectory", all.subList(from, all.size()).stream()
                    .filter(l -> l.contains("[CONFORMER_PROVENANCE")).map(l -> l.replaceFirst("^[A-Z]+\\|", ""))
                    .collect(Collectors.joining("\n")));
            Map<Integer, Map<com.caversoft.structure.primary.Atom, Vector3f>> frames = made[0].getCurrSnapMapBySnapId();
            Integer first = frames == null || frames.isEmpty() ? null : new java.util.TreeSet<>(frames.keySet()).first();
            o.put("TRAJ_FRAME RMSD part", first == null ? "no frame" : (String) declared(NMAController.class, "trajFrameRmsdPart")
                    .invoke(null, made[0], frames.get(first)));
            // the [JUMP_DIAG] lines of the trajectory: the shapes of their formatted sphere parts, "(x,y,z,r=w)" with each
            // digit run as 9 (B2c-3, finding 9); their values, and the rest of those lines, follow the frames the previous
            // run left, so only the separators are compared
            java.util.regex.Matcher spheres = java.util.regex.Pattern.compile(
                    "\\(?-?\\d+[.,]\\d{3},-?\\d+[.,]\\d{3},-?\\d+[.,]\\d{3},r=-?\\d+[.,]\\d{3}\\)").matcher(
                    all.subList(from, all.size()).stream().filter(l -> l.contains("[JUMP_DIAG"))
                            .collect(Collectors.joining("\n")));
            java.util.Set<String> shapes = new java.util.TreeSet<>();
            while (spheres.find()) {
                shapes.add(spheres.group().replaceAll("\\d+", "9"));
            }
            o.put("[JUMP_DIAG] sphere parts of a trajectory", String.join("\n", shapes));
            // the SNMV chart's .dat.debug.txt, and the .sphere.debug-2.txt the save writes beside it
            // one folder for every locale: the debug-2 file names the chart file's path
            File folder = RoundTrip.folder("locale_writers/out");
            File dat = new File(folder, "outp_single-nma_tunnel_60.dat");
            cz.caver.nma.SingleNMAChartExport.saveSingleNMAChart(dat.getPath(), snmv, "locale");
            o.put("SNMV .dat.debug.txt", new String(Files.readAllBytes(new File(dat.getPath() + ".debug.txt").toPath()),
                    StandardCharsets.UTF_8));
            File debug2 = new File(dat.getPath() + ".sphere.debug-2.txt");
            declared(NMAController.class, "createSphereDebugFile").invoke(NetworkFixture.nma, dat, new File(dat.getPath() + ".sphere"), debug2);
            o.put(".sphere.debug-2.txt", new String(Files.readAllBytes(debug2.toPath()), StandardCharsets.UTF_8)
                    .replaceAll("(?m)^.*(created|Created|Modified|modified|Timestamp|timestamp).*$", "(a time line)"));
            // the .dat.sphere.debug.txt the chart's load writes (B2c-3, finding 9)
            cz.caver.nma.SingleNMAChartExport.loadSingleNMAChart(dat.getPath(), structure, 5.0, tunnel.getInternalId(),
                    NetworkFixture.nma);
            o.put("load-time .dat.sphere.debug.txt", new String(Files.readAllBytes(new File(dat.getPath() + ".sphere.debug.txt")
                    .toPath()), StandardCharsets.UTF_8)
                    .replaceAll("(?m)^.*(created|Created|Modified|modified|Timestamp|timestamp).*$", "(a time line)"));
        } finally {
            Locale.setDefault(Locale.US);
        }
        return o;
    }

    private interface Action {

        void run() throws Exception;
    }

    /** The lines the NMAnalyst.TrajFrame logger receives while the action runs. */
    private static List<String> captured(Action action) throws Exception {
        List<String> logged = new CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord r) {
                logged.add(r.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger trajFrame = Logger.getLogger("NMAnalyst.TrajFrame");
        trajFrame.addHandler(handler);
        try {
            action.run();
        } finally {
            trajFrame.removeHandler(handler);
        }
        return logged;
    }

    /** One mode-panel trajectory of mode 7 to its end, with the case study's tunnel active. */
    private static ModeTrajectory trajectory() throws Exception {
        List<String> names = NetworkFixture.chosenChains(structure);
        List<Chain> chains = structure.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                .collect(Collectors.toList());
        ModeTrajectory t = new ModeTrajectory.Builder(structure, tunnel).chains(chains).amplitude(5f).build();
        NetworkFixture.nma.addActiveModeTrajectorySet(structure, t);
        int ends = ChartStopTest.lines("Runnable execution finished", null);
        NetworkFixture.nma.setActiveModeByStruct(structure, NetworkFixture.mode(result, 7), false);
        NetworkFixture.nma.computeTraj(structure);
        long end = System.currentTimeMillis() + 300_000;
        while (ChartStopTest.lines("Runnable execution finished", null) <= ends && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        ChartStopTest.waitForCharts();
        return t;
    }

    private static String call(Class<?> owner, String name, Object... args) throws Exception {
        Method m;
        try {
            m = declared(owner, name);
        } catch (IllegalStateException absent) {
            return "(" + name + " absent at this commit)";
        }
        return (String) m.invoke(null, args);
    }

    /** The one method of the name the class declares, made accessible. */
    static Method declared(Class<?> owner, String name) {
        Method found = null;
        for (Method m : owner.getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                if (found != null) {
                    throw new IllegalStateException(owner.getName() + " declares more than one " + name);
                }
                found = m;
            }
        }
        if (found == null) {
            throw new IllegalStateException(owner.getName() + " declares no " + name);
        }
        found.setAccessible(true);
        return found;
    }

    private static String firstDifference(String a, String b) {
        if (b == null) {
            return "absent";
        }
        String[] x = a.split("\n", -1);
        String[] y = b.split("\n", -1);
        for (int i = 0; i < Math.min(x.length, y.length); i++) {
            if (!x[i].equals(y[i])) {
                return "line " + (i + 1) + ": '" + clip(x[i]) + "' against '" + clip(y[i]) + "'";
            }
        }
        return "lines " + x.length + " against " + y.length;
    }

    private static String clip(String s) {
        return s.length() > 160 ? s.substring(0, 160) + "..." : s;
    }
}
