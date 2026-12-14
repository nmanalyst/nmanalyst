package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.log.LogController;
import com.caversoft.log.SeverityLevel;
import cz.caver.nma.model.NMA;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The SNMV chart file is read back as modes x spheres in the order written, each item's sphere row taken from its
 * position. A chart that is not complete (6,943 items of 124 modes x 56 spheres) would be read back with every row
 * after the gap shifted, so the save leaves it out and says so in one line on the NMAnalyst log, which a release
 * keeps (ReasonLog). A complete chart is written and reads back with every item in its mode and sphere.
 */
public class SnmvSaveLeavesIncompleteChartTest {

    private static final int MODES = 124;
    private static final int SPHERES = 56;

    /** Keeps every line with its logger's name; made without its constructor, which needs the platform. */
    public static class Lines extends LogController {

        List<String> lines;

        @Override
        public void log(String source, SeverityLevel level, String msg) {
            lines.add(source + "|" + level + "|" + msg);
        }
    }

    private File folder;
    private Field held;
    private Object before;
    private Lines log;

    @Before
    public void captureTheLog() throws Exception {
        folder = Files.createTempDirectory("snmv-save-incomplete").toFile();
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        log = (Lines) ((sun.misc.Unsafe) uf.get(null)).allocateInstance(Lines.class);
        log.lines = new ArrayList<>();
        Field level = LogController.class.getDeclaredField("level");
        level.setAccessible(true);
        level.set(log, SeverityLevel.ALL);
        held = Log.class.getDeclaredField("logController");
        held.setAccessible(true);
        before = held.get(null);
        held.set(null, log);
    }

    @After
    public void putTheLogBack() throws Exception {
        held.set(null, before);
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
        folder.delete();
    }

    /** Modes 7 to 130, each over the same 56 spheres, mode after mode, as a computed chart holds them. */
    private static List<NMADataItem> chart(Map<Double, NMA> modeMap) throws Exception {
        List<NMADataItem> items = new ArrayList<>();
        for (int m = 0; m < MODES; m++) {
            NMA mode = new NMA(m + 1, 7 + m, null);
            modeMap.put((double) mode.getNumber(), mode);
            for (int s = 0; s < SPHERES; s++) {
                Vector4f sphere = new Vector4f(s, 0.5f * s, -s, 1f + 0.01f * s);
                NMADataItem item = new NMADataItem(0.0, new HashMap<>(), 5.0, sphere, new HashMap<>(), new HashMap<>());
                item.setMode(mode);
                item.setComputedSphereIdentity(s, 60);
                item.setSphereO(new SimpleEntry<>(sphere, 0.001 * (m + 1) + s));
                item.setSphereR(new SimpleEntry<>(sphere, 1.0 + s));
                item.setSphereD(new SimpleEntry<>(sphere, 0.01 * m));
                item.setSphereF(new SimpleEntry<>(sphere, 0.5));
                items.add(item);
            }
        }
        return items;
    }

    private List<String> reasonLines() {
        List<String> found = new ArrayList<>();
        for (String line : log.lines) {
            if (line.startsWith("[" + ReasonLog.LOGGER + "]|")) {
                found.add(line);
            }
        }
        return found;
    }

    @Test
    public void anIncompleteChartIsNotWrittenAndOneLineSaysSo() throws Exception {
        List<NMADataItem> items = chart(new HashMap<>());
        items.remove(29 * SPHERES + 38);
        NMADataset dataset = new KeyedNMADataset();
        for (NMADataItem item : items) {
            dataset.addDataItemWithoutLookup(item);
        }
        assertEquals(MODES * SPHERES - 1, dataset.getDataItems().size());
        File file = new File(folder, "outp_single-nma_tunnel_60.dat");

        List<File> written = SingleNMAChartExport.saveSingleNMAChart(file.getPath(), dataset, "");

        assertTrue("files written: " + written, written.isEmpty());
        assertFalse("the chart file", file.exists());
        assertFalse("the sphere file", new File(file.getPath() + ".sphere").exists());
        List<String> lines = reasonLines();
        assertEquals("lines on the NMAnalyst log: " + lines, 1, lines.size());
        String line = lines.get(0);
        assertTrue(line, line.startsWith("[" + ReasonLog.LOGGER + "]|WARN|"));
        assertTrue("names the structure and the chart: " + line, line.contains("outp") && line.contains(file.getName()));
        assertTrue("gives the counts: " + line, line.contains("6943") && line.contains("124") && line.contains("56"));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void aCompleteChartIsWrittenAndReadsBackInItsModesAndSpheres() throws Exception {
        Map<Double, NMA> modeMap = new HashMap<>();
        List<NMADataItem> items = chart(modeMap);
        NMADataset dataset = new KeyedNMADataset();
        for (NMADataItem item : items) {
            dataset.addDataItemWithoutLookup(item);
        }
        File file = new File(folder, "outp_single-nma_tunnel_60.dat");

        List<File> written = SingleNMAChartExport.saveSingleNMAChart(file.getPath(), dataset, "");

        assertTrue("the chart file", written.contains(file) && file.length() > 0);
        assertEquals("lines on the NMAnalyst log: " + reasonLines(), 0, reasonLines().size());
        Method read = SingleNMAChartExport.class.getDeclaredMethod("loadBinaryDataWithValidationDebug",
                File.class, File.class, double.class, Map.class, List.class, int.class);
        read.setAccessible(true);
        List<NMADataItem> back = new ArrayList<>();
        assertTrue("read back", (Boolean) read.invoke(null, file, new File(file.getPath() + ".sphere"), 5.0, modeMap, back, 60));
        List<NMADataItem> saved = dataset.getDataItems();
        assertEquals(MODES * SPHERES, back.size());
        for (int i = 0; i < back.size(); i++) {
            NMADataItem a = saved.get(i);
            NMADataItem b = back.get(i);
            assertEquals("item " + i + " mode", a.getMode().getNumber(), b.getMode().getNumber());
            assertEquals("item " + i + " sphere", a.getSphere(), b.getSphere());
            assertEquals("item " + i + " sphere row", a.getSphereId(), b.getSphereId());
            assertEquals("item " + i + " overlap", a.getSphereOverlap(), b.getSphereOverlap(), 0.0);
        }
    }
}
