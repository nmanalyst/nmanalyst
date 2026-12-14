package cz.caver.nma;

import cz.caver.nma.model.NMA;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

/**
 * The Figure-2 workspace's SNMV chart, read a thousand times in one JVM by the workspace load's own reader and added
 * one item at a time as the load adds them, holds its 6,944 items every time. With ids taken from identity hashes a
 * load refused an item about once in 90 loads (the first at load 118 in a fresh JVM). The workspace comes from the
 * folder NMA_SI_WORKSPACES names (unset: the class skips, or fails under NMA_CORPUS_REQUIRED, as WorkspaceOpensTest),
 * copied into the test's temp folder, which is removed at the end.
 */
public class SnmvLoadHoldsEveryItemTest {

    private static final int LOADS = 1000;
    private static final int ITEMS = 6944;
    private static final String MEMBER = "outp/outp_single-nma_tunnel_60.dat";

    private static File folder;

    @BeforeClass
    public static void extractTheChart() throws Exception {
        String named = System.getProperty("nma.si.workspaces", System.getenv("NMA_SI_WORKSPACES"));
        File si = named == null || named.isEmpty() ? null : new File(named);
        File[] files = si == null ? null : si.listFiles((d, n) -> n.startsWith("NMAnalyst_Figure-2") && n.endsWith(".cws"));
        boolean present = files != null && files.length == 1;
        String absent = si == null ? "NMA_SI_WORKSPACES is not set" : "no Figure-2 workspace in " + si;
        if (Boolean.getBoolean("nma.batch.required")) {
            assertTrue(absent, present);
        }
        assumeTrue(absent, present);
        folder = Files.createTempDirectory("snmv-load-holds").toFile();
        File copy = new File(folder, "figure-2.cws");
        Files.copy(files[0].toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
        int found = 0;
        try (ZipFile cws = new ZipFile(copy)) {
            ZipEntry data = cws.getEntry("data");
            assertTrue("the workspace has a data member", data != null);
            try (InputStream in = cws.getInputStream(data); ZipInputStream z = new ZipInputStream(in)) {
                for (ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry()) {
                    if (e.getName().equals(MEMBER) || e.getName().equals(MEMBER + ".sphere")) {
                        String name = e.getName().substring(e.getName().lastIndexOf('/') + 1);
                        Files.copy(z, new File(folder, name).toPath());
                        found++;
                    }
                }
            }
        }
        assertEquals("the SNMV chart's two files in the data member", 2, found);
    }

    @AfterClass
    public static void removeTheFolder() {
        if (folder == null) {
            return;
        }
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
        folder.delete();
    }

    @Test
    @SuppressWarnings("unchecked")
    public void theChartHoldsEveryItemAtEachOfAThousandLoads() throws Exception {
        File main = new File(folder, "outp_single-nma_tunnel_60.dat");
        File sphere = new File(folder, "outp_single-nma_tunnel_60.dat.sphere");
        Map<Double, NMA> modeMap = new HashMap<>();
        for (int n = 0; n < 1221; n++) {
            modeMap.put((double) n, new NMA(n + 1, n, null));
        }
        Method read = SingleNMAChartExport.class.getDeclaredMethod("loadBinaryDataWithValidationDebug",
                File.class, File.class, double.class, Map.class, List.class, int.class);
        Method validate = SingleNMAChartExport.class.getDeclaredMethod("preValidateDataItems", List.class);
        read.setAccessible(true);
        validate.setAccessible(true);
        List<String> shortLoads = new ArrayList<>();
        for (int load = 1; load <= LOADS; load++) {
            List<NMADataItem> items = new ArrayList<>();
            assertTrue("load " + load + " read the chart", (Boolean) read.invoke(null, main, sphere, 5.0, modeMap, items, 373));
            List<NMADataItem> valid = (List<NMADataItem>) validate.invoke(null, items);
            assertEquals("load " + load + " validated items", ITEMS, valid.size());
            NMADataset dataset = new KeyedNMADataset();
            for (NMADataItem item : valid) {
                dataset.addDataItemWithoutLookup(item);
            }
            if (dataset.getDataItems().size() != ITEMS) {
                shortLoads.add("load " + load + " held " + dataset.getDataItems().size());
            }
        }
        assertEquals("loads that held fewer than " + ITEMS + " items: " + shortLoads, 0, shortLoads.size());
    }
}
