package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.CorrelationSticksFlow;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationPanel;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import cz.caver.nma.gui.correlation.CorrelationRenderingManager;
import cz.caver.nma.gui.correlation.StructureRenderingState;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import org.jfree.data.Range;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The full correlation matrix's kept picture belongs to the data it was drawn from (round BZ apply 165): it is painted
 * only when it was rendered from the dataset the controller holds now for the structure's present modes and chains,
 * and it is reused, from memory or from its copy on disk, exactly when the data are the same. Read on a plot built as
 * the Correlation window's and painted through its own drawContent: what a paint drew is told by the plot's own line
 * when it draws its kept picture; the colour of every cell of 1T3R chain A (99 x 99) is compared with the colour the
 * present dataset gives it; renders and loads from disk are counted from the rendering state's own lines.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class KeptMatrixPictureTest {

    private static final String PICTURE = "a matrix picture", MESSAGE = "no picture";
    private static final List<Structure> OPENED = new ArrayList<>();
    private static final Set<File> PICTURES_BEFORE = new HashSet<>();
    private static final List<String> LINES = Collections.synchronizedList(new ArrayList<>());
    private static final Logger[] LOGGERS = {Logger.getLogger(StructureRenderingState.class.getName()),
        Logger.getLogger(CorrelationPlot.class.getName())};
    private static final Level[] LEVELS = new Level[LOGGERS.length];
    private static final Handler COUNTER = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getMessage() != null) {
                LINES.add(r.getMessage());
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };
    private static CorrelationPlot plot;
    private static File pictures;
    private static Object sourceBefore;
    private static boolean sourceSet;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        pictures = new File(System.getProperty("java.io.tmpdir"), "correlation_buffers");
        File[] old = pictures.listFiles();
        int leftover = 0;
        for (File f : old == null ? new File[0] : old) {
            if (f.getName().startsWith("kmp_") && f.delete()) {
                leftover++; // this class's own pictures, left by a run that did not reach its end
            } else {
                PICTURES_BEFORE.add(f);
            }
        }
        COUNTER.setLevel(Level.ALL);
        for (int i = 0; i < LOGGERS.length; i++) {
            LEVELS[i] = LOGGERS[i].getLevel();
            LOGGERS[i].setLevel(Level.INFO);
            LOGGERS[i].addHandler(COUNTER);
        }
        System.out.println("KEPT|setup|pictures folder held " + PICTURES_BEFORE.size() + " files; this class's leftovers removed " + leftover);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
            removeSelections();
            for (Structure s : OPENED) {
                if (RoundTrip.structures.getStructures().contains(s)) {
                    NetworkFixture.close(s);
                }
                renderables().remove(s);
            }
            if (sourceSet) {
                Field source = NMAController.class.getDeclaredField("correlationPlotSource");
                source.setAccessible(true);
                source.set(NetworkFixture.nma, sourceBefore);
            }
            File[] now = pictures.listFiles();
            for (File f : now == null ? new File[0] : now) {
                if (!PICTURES_BEFORE.contains(f)) {
                    f.delete(); // the pictures this class's renders and copies left
                }
            }
        } finally {
            for (int i = 0; i < LOGGERS.length; i++) {
                LOGGERS[i].removeHandler(COUNTER);
                LOGGERS[i].setLevel(LEVELS[i]);
            }
            NetworkFixture.uninstall();
        }
    }

    // ------------------------------------------------------------------ counts

    private static int count(String start, String holding) {
        int n = 0;
        synchronized (LINES) {
            for (String l : LINES) {
                n += l.startsWith(start) && l.contains(holding) ? 1 : 0;
            }
        }
        return n;
    }

    /** Renders begun for structures of this name (the state's transition to RENDERING). */
    private static int renders(String name) {
        return count("State for " + name + " transitioned to RENDERING", "");
    }

    /** Pictures read from the disk for this name. */
    private static int diskLoads(String name) {
        return count("Loaded validated correlation buffer from disk", File.separator + name + "_");
    }

    // ------------------------------------------------------------------ structures, modes, correlations

    private static Structure open(File pdb, String name, String... chains) throws Exception {
        Structure s = NetworkFixture.open(pdb, name, chains);
        OPENED.add(s);
        if (!renderables().containsKey(s)) {
            renderables().put(s, new cz.caver.renderer.renderable.RenderableStructure(s));
        }
        SelectionController sc = SelectionController.getDefault();
        if (sc.getStructureSelections(s) == null) {
            sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(KeptMatrixPictureTest.class, s));
        }
        return s;
    }

    @SuppressWarnings("unchecked")
    private static Map<Structure, cz.caver.renderer.renderable.RenderableStructure> renderables() throws Exception {
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        Field f = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
        f.setAccessible(true);
        return (Map<Structure, cz.caver.renderer.renderable.RenderableStructure>) f.get(rm);
    }

    private static void close(Structure s) throws Exception {
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
        if (RoundTrip.structures.getStructures().contains(s)) {
            NetworkFixture.close(s);
        }
        renderables().remove(s);
        drain();
    }

    private static void drain() throws Exception {
        for (int i = 0; i < 5; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    private static void waitQuiet(Structure s) throws Exception {
        long end = System.currentTimeMillis() + 300_000L;
        while (System.currentTimeMillis() < end && NetworkFixture.nma.isCorrelationComputationActive(s)) {
            Thread.sleep(200);
        }
        drain();
        Thread.sleep(500);
        drain();
    }

    /** The structure made the only active one, then the Correlations press. */
    private static void press(Structure s) throws Exception {
        Set<Structure> one = Collections.singleton(s);
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(s);
            new CorrelationSticksFlow(NetworkFixture.nma).apply(one, true, () -> {
            });
        });
        waitQuiet(s);
        if (NetworkFixture.nma.getComputedChainsForStructure(s) != null) {
            // as a computation's end does for the Correlation window's plot (NMAController, the chains' sync): its
            // rendering state learns the computed chains; this class's plot stands for that window's
            plot().getRenderingManager().getState(s).setComputedChains(NetworkFixture.nma.getComputedChainsForStructure(s));
        }
    }

    private static NMAResult importInto(Structure s, File modes) throws Exception {
        NMAResult[] loaded = new NMAResult[1];
        CountDownLatch done = new CountDownLatch(1);
        NetworkFixture.nma.loadNormalModesAsync(s, modes, r -> {
            loaded[0] = r;
            done.countDown();
        });
        assertTrue("the import of " + modes.getName() + " ended", done.await(180, TimeUnit.SECONDS));
        assertNotNull("the import gave a result", loaded[0]);
        NetworkFixture.latest().put(s, loaded[0]);
        drain();
        waitQuiet(s);
        return loaded[0];
    }

    /** 1T3R stretched by 10 % along x: the same residues and chains, other coordinates, other modes. */
    private static File stretched(String name) throws Exception {
        File dir = RoundTrip.folder("kmp/" + name);
        File pdb = new File(dir, name + ".pdb");
        List<String> out = new ArrayList<>();
        for (String line : Files.readAllLines(NetworkFixture.t3r().toPath(), StandardCharsets.ISO_8859_1)) {
            if ((line.startsWith("ATOM  ") || line.startsWith("HETATM")) && line.length() >= 54) {
                double x = Double.parseDouble(line.substring(30, 38).trim()) * 1.10;
                line = line.substring(0, 30) + String.format(Locale.ROOT, "%8.3f", x) + line.substring(38);
            }
            out.add(line);
        }
        Files.write(pdb.toPath(), out, StandardCharsets.ISO_8859_1);
        return pdb;
    }

    /** The modes of a stretched copy for these chains, written to a mode file. */
    private static File otherModes(String name, String... chains) throws Exception {
        Structure copy = NetworkFixture.open(stretched(name), name, chains);
        File modes = new File(RoundTrip.folder("kmp/" + name), name + "_nma.dat");
        try {
            cz.caver.nma.NMAExport.exportNMAResult(NetworkFixture.modes(copy), modes);
        } finally {
            NetworkFixture.close(copy);
        }
        return modes;
    }

    /** The dataset the controller holds for the structure's present modes and chains, or null. */
    private static CorrelationDataset present(Structure s) throws Exception {
        NMAResult latest = NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).orElse(null);
        if (latest == null) {
            return null;
        }
        List<String> chains = NetworkFixture.nma.getComputedChainsForStructure(s);
        Method m = NMAController.class.getDeclaredMethod("getNMAsCorrelationChartResult", NMAs.class, Structure.class, List.class);
        m.setAccessible(true);
        Object chart = m.invoke(NetworkFixture.nma, latest.getNMAs(), s, chains);
        return chart == null ? null : NetworkFixture.nma.getPrecomputedCorrelationDatasetMap().get(chart);
    }

    // ------------------------------------------------------------------ painting and reading

    private static CorrelationPlot plot() throws Exception {
        if (plot == null) {
            AtomicReference<CorrelationPanel> panel = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> panel.set(new CorrelationPanel()));
            plot = panel.get().getPlotFromPanel();
            Field source = NMAController.class.getDeclaredField("correlationPlotSource");
            source.setAccessible(true);
            sourceBefore = source.get(NetworkFixture.nma);
            sourceSet = true;
            source.set(NetworkFixture.nma, (java.util.function.Supplier<CorrelationPlot>) () -> plot);
        }
        return plot;
    }

    /** No picture or state in the plot's memory, as in a later session's plot. */
    private static void forgetPlotStates() throws Exception {
        Field f = CorrelationRenderingManager.class.getDeclaredField("renderingStates");
        f.setAccessible(true);
        ((Map<?, ?>) f.get(plot().getRenderingManager())).clear();
    }

    private static final class Reading {

        String kind;
        int cells, present;

        String says() {
            return kind + (kind.equals(PICTURE) ? "; " + (cells > 0 && present == cells ? "every cell" : present + " of " + cells
                    + " cells") + " the present dataset's" : "");
        }
    }

    /** One paint of the plot for the structure, the only active one, at cell size px; what it drew. */
    private static Reading paint(Structure s, int px) throws Exception {
        CorrelationPlot p = plot();
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(s);
        });
        CorrelationDataset now = present(s);
        Object slot = NetworkFixture.nma.getDataset(NMADataType.CORRELATION);
        if (slot instanceof CorrelationDataset && p.getDataset() != slot) {
            p.setDataset((CorrelationDataset) slot);
        }
        int n = Math.max(50, s.getResidues().size());
        BufferedImage img = new BufferedImage(px * n + 160, px * n + 80, BufferedImage.TYPE_INT_RGB);
        Method draw = CorrelationPlot.class.getDeclaredMethod("drawContent", Graphics2D.class, Rectangle2D.class);
        draw.setAccessible(true);
        AtomicReference<Exception> failed = new AtomicReference<>();
        int drawnBefore = count("Drawing buffer", "");
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D g = img.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, img.getWidth(), img.getHeight());
            try {
                draw.invoke(p, g, new Rectangle2D.Double(0, 0, img.getWidth(), img.getHeight()));
            } catch (Exception e) {
                failed.set(e);
            }
            g.dispose();
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        Reading r = new Reading();
        r.kind = count("Drawing buffer", "") > drawnBefore ? PICTURE : MESSAGE;
        if (r.kind.equals(PICTURE)) {
            Map<String, Color> want = colours(now);
            List<Residue> axis = new ArrayList<>(p.getAllResidues());
            Rectangle2D da = p.getDataArea();
            int m = axis.size();
            double sx = da.getWidth() / m, sy = da.getHeight() / m;
            for (int i = 0; i < m; i++) {
                for (int j = 0; j < m; j++) {
                    Color got = new Color(img.getRGB((int) (da.getX() + (i + 0.5) * sx), (int) (da.getMaxY() - (j + 0.5) * sy)));
                    r.cells++;
                    r.present += near(got, want.get(key(axis.get(j)) + "|" + key(axis.get(i)))) ? 1 : 0;
                }
            }
        }
        return r;
    }

    /** Paints until the paint draws a picture (a render it asked for has ended) or 180 s have passed. */
    private static Reading settled(Structure s) throws Exception {
        long end = System.currentTimeMillis() + 180_000L;
        Reading r = paint(s, 3);
        while (!r.kind.equals(PICTURE) && System.currentTimeMillis() < end) {
            Thread.sleep(200);
            r = paint(s, 3);
        }
        return r;
    }

    private static String key(Residue r) {
        return r.getChain().getIdentifier() + ":" + r.getSequenceNumber();
    }

    private static Map<String, Color> colours(CorrelationDataset d) {
        Map<String, Color> m = new HashMap<>();
        if (d == null) {
            return m;
        }
        QuantitativeProperty_OLD z = (QuantitativeProperty_OLD) d.getZProperty();
        for (CorrelationDataItem item : d.getDataItems()) {
            m.put(key(item.getRowResidue().getResidue()) + "|" + key(item.getColumnResidue().getResidue()),
                    item.getColor(z, new Range(-1d, 1d)).toColor());
        }
        return m;
    }

    private static boolean near(Color a, Color b) {
        return b != null && Math.abs(a.getRed() - b.getRed()) + Math.abs(a.getGreen() - b.getGreen()) + Math.abs(a.getBlue() - b.getBlue()) <= 6;
    }

    /** What did not read as expected in the running case; each case reports them all at its end. */
    private static final List<String> WRONG = new ArrayList<>();

    private static void check(String c, Reading r, String expected, String name) {
        System.out.println("KEPT|" + c + "|" + r.says() + "|renders " + renders(name) + "|loads from disk " + diskLoads(name));
        same(c, expected, r.says());
    }

    private static void same(String what, Object expected, Object read) {
        if (!expected.equals(read)) {
            WRONG.add(what + ": expected <" + expected + "> but read <" + read + ">");
        }
    }

    private static void allAsExpected() {
        assertEquals("the readings that differ", "", String.join("\n", WRONG));
    }

    private static final String EVERY_CELL = PICTURE + "; every cell the present dataset's";

    private static void removeSelections() throws Exception {
        SelectionController sc = SelectionController.getDefault();
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection g : new ArrayList<>(sc.getSelections())) {
                sc.removeSelection(g);
            }
        });
    }

    // ------------------------------------------------------------------ the cases

    /**
     * a: the matrix rendered, painted again and again (ten paints, a selection dragged, the window resized: no render
     * after the first); then other modes imported for the same chains (no correlations held: no picture), then one press
     * (the imported modes' correlations: their own picture, rendered).
     */
    @Test
    public void a_otherModesImportedThenAPress() throws Exception {
        WRONG.clear();
        Structure s = open(NetworkFixture.t3r(), "kmp_a", "A");
        NetworkFixture.modes(s);
        press(s);
        check("a1 correlations pressed, rendered", settled(s), EVERY_CELL, "kmp_a");
        same("a1 one render", 1, renders("kmp_a"));
        for (int i = 0; i < 10; i++) {
            same("a1 paint " + i, EVERY_CELL, paint(s, 3).says());
        }
        List<Residue> axis = new ArrayList<>(plot().getAllResidues());
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection dragged = null;
        for (int k = 1; k <= 6; k++) { // a selection dragged over the matrix: it grows at each step
            GlobalSelection g = new GlobalSelection(sc.generateSelectionId(), "kmp drag " + k);
            for (int i = 10; i < 10 + 8 * k; i++) {
                g.select(axis.get(i));
            }
            GlobalSelection before = dragged;
            dragged = g;
            SwingUtilities.invokeAndWait(() -> {
                if (before != null) {
                    sc.removeSelection(before);
                }
                sc.addSelection(g.getName(), g, true);
            });
            same("a1 drag step " + k, EVERY_CELL, paint(s, 3).says());
        }
        removeSelections();
        for (int px : new int[]{2, 4, 6, 3}) { // the window resized
            same("a1 at " + px + " pixels a cell", EVERY_CELL, paint(s, px).says());
        }
        check("a1 after 10 paints, a dragged selection, 4 sizes", paint(s, 3), EVERY_CELL, "kmp_a");
        same("a1 no render after the first", 1, renders("kmp_a"));

        importInto(s, otherModes("kmp_a_other", "A"));
        assertTrue("a2 no correlations held for the imported modes", present(s) == null);
        check("a2 other modes imported, at once", paint(s, 3), MESSAGE, "kmp_a");
        Thread.sleep(2000);
        check("a3 the same 2 s later", paint(s, 3), MESSAGE, "kmp_a");
        press(s);
        check("a4 after one press", settled(s), EVERY_CELL, "kmp_a");
        same("a4 the imported modes' picture rendered", 2, renders("kmp_a"));
        close(s);
        allAsExpected();
    }

    /**
     * b: kmp_b chain A rendered; the same file opened again (its picture from the disk, no render), also with no
     * picture or state in the plot's memory (a later session); chains A and B (other data: one render more);
     * ANOTHER file opened under the name (its own picture, rendered), with a copy of kmp_b's picture under the old
     * naming beside it, never read.
     */
    @Test
    public void b_theSameFileAgainAndAnotherUnderTheName() throws Exception {
        WRONG.clear();
        Structure s = open(NetworkFixture.t3r(), "kmp_b", "A");
        NetworkFixture.modes(s);
        press(s);
        check("b0 kmp_b chain A rendered", settled(s), EVERY_CELL, "kmp_b");
        same("b0 one render", 1, renders("kmp_b"));
        Thread.sleep(500);
        File[] mine = pictures.listFiles((d, n) -> n.startsWith("kmp_b_A"));
        assertTrue("b0 its picture on disk", mine != null && mine.length == 1);
        File oldNaming = new File(pictures, "kmp_b_A.png");
        if (!oldNaming.exists()) {
            Files.copy(mine[0].toPath(), oldNaming.toPath()); // kmp_b's picture under the naming before apply 165
        }
        System.out.println("KEPT|b0|pictures on disk " + Arrays.toString(pictures.list((d, n) -> n.startsWith("kmp_b"))));
        close(s);

        Structure b1 = open(NetworkFixture.t3r(), "kmp_b", "A");
        NetworkFixture.modes(b1);
        check("b1 the same file again, modes, no correlations", paint(b1, 3), MESSAGE, "kmp_b");
        int loads = diskLoads("kmp_b");
        press(b1);
        check("b2 the same file again, its correlations pressed", settled(b1), EVERY_CELL, "kmp_b");
        same("b2 no render: the picture from the disk", 1, renders("kmp_b"));
        same("b2 one load from the disk", loads + 1, diskLoads("kmp_b"));
        close(b1);

        forgetPlotStates();
        Structure b2 = open(NetworkFixture.t3r(), "kmp_b", "A");
        NetworkFixture.modes(b2);
        press(b2);
        check("b2' the same, no picture or state in the plot's memory", settled(b2), EVERY_CELL, "kmp_b");
        same("b2' no render: the picture from the disk", 1, renders("kmp_b"));
        same("b2' one load from the disk more", loads + 2, diskLoads("kmp_b"));
        close(b2);

        Structure b3 = open(NetworkFixture.t3r(), "kmp_b", "A", "B");
        NetworkFixture.modes(b3);
        check("b3 the same name, chains A and B, no correlations", paint(b3, 3), MESSAGE, "kmp_b");
        int rendersBeforeB3 = renders("kmp_b");
        press(b3);
        check("b3 the same name, chains A and B, pressed", settled(b3), EVERY_CELL, "kmp_b");
        same("b3 one render more: the data changed, drawn once", rendersBeforeB3 + 1, renders("kmp_b"));
        close(b3);

        Structure b4 = open(stretched("kmp_b_conf"), "kmp_b", "A");
        NetworkFixture.modes(b4);
        check("b4 another file under the name, no correlations", paint(b4, 3), MESSAGE, "kmp_b");
        int before = renders("kmp_b");
        press(b4);
        check("b4 another file under the name, its own correlations pressed", settled(b4), EVERY_CELL, "kmp_b");
        same("b4 its own picture rendered", before + 1, renders("kmp_b"));
        Thread.sleep(2000);
        check("b4 the same 2 s later", paint(b4, 3), EVERY_CELL, "kmp_b");
        close(b4);
        allAsExpected();
    }

    /**
     * g: Compute Modes again (the picture kept in memory: no render, no load from the disk), then the structure's own
     * modes exported and imported back (the picture read once from the disk, no render). Asserted at the end, as in
     * cases a and b.
     */
    @Test
    public void g_computeModesAgainAndOwnModesBack() throws Exception {
        WRONG.clear();
        Structure s = open(NetworkFixture.t3r(), "kmp_g", "A");
        NMAResult m1 = NetworkFixture.modes(s);
        press(s);
        check("g1 correlations pressed, rendered", settled(s), EVERY_CELL, "kmp_g");
        same("g1 one render", 1, renders("kmp_g"));
        int loads = diskLoads("kmp_g");
        NetworkFixture.modes(s);
        drain();
        waitQuiet(s);
        check("g2 Compute Modes again", settled(s), EVERY_CELL, "kmp_g");
        same("g2 no render after the first", 1, renders("kmp_g"));
        same("g2 no load from the disk", loads, diskLoads("kmp_g"));
        File file = new File(RoundTrip.folder("kmp/kmp_g"), "kmp_g_nma.dat");
        cz.caver.nma.NMAExport.exportNMAResult(m1, file);
        importInto(s, file);
        check("g3 its own modes exported and imported back", settled(s), EVERY_CELL, "kmp_g");
        same("g3 no render after the first", 1, renders("kmp_g"));
        same("g3 one load from the disk", loads + 1, diskLoads("kmp_g"));
        close(s);
        allAsExpected();
    }

    /**
     * h (apply 226, card R233): two render requests back to back, the second while the first render's task has ended
     * but its end has not yet reached the screen's thread, its state still RENDERING. The request's own check let the
     * second one through, started its task and only then was refused by the state; that task overwrote the first
     * render's progress, and the first render ended cancelled, its matrix not kept (apply 225, case b3). Both requests
     * are sent from one task of the screen's thread, which holds the first render's end back until both are sent. The
     * first render must end COMPLETED, with its matrix kept, and no second render may begin.
     */
    @Test
    public void h_aSecondRequestAsTheFirstRenderEndsLeavesTheFirstMatrixDrawn() throws Exception {
        Structure s = open(NetworkFixture.t3r(), "kmp_h", "A");
        NetworkFixture.modes(s);
        press(s);
        settled(s); // the press's own render ended: nothing of it still works
        forgetPlotStates(); // a fresh state: the requests below render (a request does not read the disk)
        CorrelationDataset dataset = present(s);
        assertNotNull("the present dataset", dataset);
        CorrelationRenderingManager manager = plot().getRenderingManager();
        StructureRenderingState state = manager.getState(s);
        state.setComputedChains(NetworkFixture.nma.getComputedChainsForStructure(s));
        int linesBefore = LINES.size(), rendersBefore = renders("kmp_h");
        AtomicReference<String> between = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            NetworkFixture.nma.requestCorrelationRender(s, dataset, manager);
            long end = System.currentTimeMillis() + 120_000L;
            while (state.isRendering() && System.currentTimeMillis() < end) {
                pause(5);
            }
            between.set(state.getStatus() + " " + state.getCompletionPercentage() + " %");
            NetworkFixture.nma.requestCorrelationRender(s, dataset, manager);
            long until = System.currentTimeMillis() + 2_000L;
            while (state.getCompletionPercentage() == 100 && System.currentTimeMillis() < until) {
                pause(5); // a second task, if one was started, sets its first progress here
            }
        });
        drain();
        waitQuiet(s);
        String firstEnd = null;
        synchronized (LINES) {
            for (String l : LINES.subList(linesBefore, LINES.size())) {
                if (l.startsWith("State for kmp_h transitioned to ") && !l.contains("RENDERING")) {
                    firstEnd = l;
                    break;
                }
            }
        }
        System.out.println("KEPT|h|between the requests " + between.get() + "|first end " + firstEnd + "|renders "
                + (renders("kmp_h") - rendersBefore));
        assertEquals("between the requests, the first render's task had ended and its state was still RENDERING",
                "RENDERING 100 %", between.get());
        assertEquals("the first render's end", "State for kmp_h transitioned to COMPLETED.", firstEnd);
        assertTrue("the first render's matrix is kept", state.hasCompletedBuffer());
        assertEquals("renders begun by the two requests", 1, renders("kmp_h") - rendersBefore);
        close(s);
    }

    /**
     * i (apply 226's review, R2): a request whose task cannot be started (here the controller's pool refuses it) frees
     * the rendering state and ends the drawing work it registered, so that the next request renders. The work stayed
     * registered and never ended, and every later request waited for that drawing's end: the structure never rendered
     * again.
     */
    @Test
    public void i_aRequestWhoseTaskCannotStartLeavesTheNextOneToRender() throws Exception {
        Structure s = open(NetworkFixture.t3r(), "kmp_i", "A");
        NetworkFixture.modes(s);
        press(s);
        settled(s);
        forgetPlotStates();
        CorrelationDataset dataset = present(s);
        assertNotNull("the present dataset", dataset);
        CorrelationRenderingManager manager = plot().getRenderingManager();
        StructureRenderingState state = manager.getState(s);
        state.setComputedChains(NetworkFixture.nma.getComputedChainsForStructure(s));
        Field pool = null;
        for (Class<?> c = NMAController.class; c != null && pool == null; c = c.getSuperclass()) {
            try {
                pool = c.getDeclaredField("executorService");
            } catch (NoSuchFieldException e) {
                // the field is the core controller's
            }
        }
        assertNotNull("the controller's pool", pool);
        pool.setAccessible(true);
        Object own = pool.get(NetworkFixture.nma);
        java.util.concurrent.ExecutorService refusing = java.util.concurrent.Executors.newSingleThreadExecutor();
        refusing.shutdown();
        AtomicReference<Throwable> first = new AtomicReference<>();
        try {
            pool.set(NetworkFixture.nma, refusing);
            SwingUtilities.invokeAndWait(() -> {
                try {
                    NetworkFixture.nma.requestCorrelationRender(s, dataset, manager);
                } catch (RuntimeException e) {
                    first.set(e);
                }
            });
        } finally {
            pool.set(NetworkFixture.nma, own);
        }
        int rendersBefore = renders("kmp_i");
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.requestCorrelationRender(s, dataset, manager));
        long end = System.currentTimeMillis() + 30_000L;
        while (state.getStatus() != StructureRenderingState.RenderingStatus.COMPLETED && System.currentTimeMillis() < end) {
            Thread.sleep(100);
        }
        drain();
        System.out.println("KEPT|i|first request " + first.get() + "|then " + state.getStatus() + "|renders "
                + (renders("kmp_i") - rendersBefore));
        assertTrue("the first request's task could not start: " + first.get(),
                first.get() instanceof java.util.concurrent.RejectedExecutionException);
        assertEquals("renders begun by the next request", 1, renders("kmp_i") - rendersBefore);
        assertEquals("the next request's render", StructureRenderingState.RenderingStatus.COMPLETED, state.getStatus());
        assertTrue("its matrix is kept", state.hasCompletedBuffer());
        close(s);
    }

    /**
     * j (apply 239, card R253): Compute Modes again as its button does it, through the application's own task, so
     * that the new modes go through the new-modes handler (case g's helper puts them in place without it), with the
     * matrix shown: no render after the first, at most one load from the disk, every cell the present dataset's.
     */
    @Test
    public void j_computeModesAgainThroughTheApplicationsTask() throws Exception {
        WRONG.clear();
        Structure s = open(NetworkFixture.t3r(), "kmp_j", "A");
        NMAResult m1 = NetworkFixture.modes(s);
        press(s);
        check("j1 correlations pressed, rendered", settled(s), EVERY_CELL, "kmp_j");
        same("j1 one render", 1, renders("kmp_j"));
        int loads = diskLoads("kmp_j");
        String notice = "Correlation computation completed for active structure: kmp_j";
        int notices = count(notice, "");
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<NMAResult> computed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.computeNormalModesAsync(s, r -> {
            computed.set(r);
            done.countDown();
        }));
        assertTrue("j2 the application's task ended", done.await(180, TimeUnit.SECONDS));
        drain();
        waitQuiet(s);
        NMAResult latest = NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).orElse(null);
        assertTrue("j2 the task's modes are the structure's latest, new ones",
                latest != null && latest == computed.get() && latest != m1);
        Reading r = settled(s);
        System.out.println("KEPT|j2|notices of the new-modes handler " + (count(notice, "") - notices));
        check("j2 Compute Modes again through the application's task", r, EVERY_CELL, "kmp_j");
        same("j2 no render after the first", 1, renders("kmp_j"));
        int more = diskLoads("kmp_j") - loads;
        same("j2 at most one load from the disk (read " + more + ")", true, more <= 1);
        close(s);
        allAsExpected();
    }

    private static void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
