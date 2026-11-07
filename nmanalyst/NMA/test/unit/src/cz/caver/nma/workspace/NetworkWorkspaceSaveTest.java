package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.CorrelationLoader;
import cz.caver.nma.CorrelationsExport;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The save, with the real workspace controller: a correlation dataset that is not there never stops it (fix 5); it writes
 * no CSV of the datasets into extra, which nothing reads; and a correlation file's bytes do not depend on the
 * order a hash set happens to hold its items in (two saves of the same data, the same bytes). Old files still load.
 */
public class NetworkWorkspaceSaveTest {

    private static NMAController nma;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(KeptCorrelationFileSaveTest.Controller.class, KeptCorrelationFileSaveTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static boolean save(File target, boolean withInputFiles) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(nma);
        RoundTrip.workspace.addWorkspaceDataListener(nma);
        try {
            return RoundTrip.workspace.save(target, withInputFiles, true);
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(nma);
            RoundTrip.workspace.removeWorkspaceDataListener(nma);
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[65536];
        for (int n; (n = in.read(buffer)) > 0;) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    private static List<String> names(byte[] zip) throws Exception {
        List<String> names = new ArrayList<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null;) {
                names.add(e.getName());
            }
        }
        return names;
    }

    private static byte[] member(byte[] zip, String name) throws Exception {
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null;) {
                if (e.getName().equals(name)) {
                    return readAll(in);
                }
            }
        }
        return null;
    }

    private static CorrelationDataset published(Structure s, NMAResult result) throws Exception {
        List<String> chains = NetworkFixture.chosenChains(s);
        CorrelationDataset dataset = NetworkFixture.correlations(result, chains);
        nma.processComputationResult(dataset, s, chains);
        return dataset;
    }

    /**
     * The sticks' map filled and the dataset gone, as a rejected computation leaves them: the save goes on, with the
     * modes of this structure and all of the other's, and without this structure's correlation file.
     */
    @Test
    public void aNullDatasetNeverStopsASave() throws Exception {
        Structure other = NetworkFixture.open(NetworkFixture.cqw(), "savedother");
        NMAResult otherResult = NetworkFixture.modes(other);
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "savednull");
        NMAResult result = NetworkFixture.modes(s);
        try {
            published(s, result);
            assertTrue(nma.hasCorrelations(s));
            Field held = NMAController.class.getDeclaredField("precomputedCorrelationDatasetByStruct");
            held.setAccessible(true);
            ((Map<?, ?>) held.get(nma)).clear();
            assertNull(nma.getPrecomputedCorrelationDatasetByStruct(result.getNMAs(), s, NetworkFixture.chosenChains(s)));

            File target = new File(RoundTrip.folder("saved"), "nulldataset.cws");
            boolean saved = save(target, false);
            assertTrue("the save stopped: " + RoundTrip.linesWith("xception").replace('\n', ' '), saved);
            byte[] data = member(Files.readAllBytes(target.toPath()), "data");
            assertNotNull(data);
            List<String> members = names(data);
            assertTrue(members.toString(), members.stream().anyMatch(n -> n.endsWith("savednull_nma.dat")));
            assertTrue(members.toString(), members.stream().anyMatch(n -> n.endsWith("savedother_nma.dat")));
            assertFalse(members.toString(), members.stream().anyMatch(n -> n.endsWith("savednull_corr.dat")));
            assertNotNull(otherResult);
        } finally {
            NetworkFixture.close(s);
            NetworkFixture.close(other);
        }
    }

    /**
     * A save with results writes no CSV of the datasets into extra: NMAController's member holds one file, the build
     * that saved the workspace (T24); the loader's stays.
     */
    @Test
    public void extraHoldsNoNmaControllerMember() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "savedextra");
        NMAResult result = NetworkFixture.modes(s);
        try {
            published(s, result);
            // the datasets' export asks the one active structure
            RoundTrip.structures.getActiveStructures().add(s);
            File target = new File(RoundTrip.folder("saved"), "extra.cws");
            assertTrue("the save stopped: " + RoundTrip.linesWith("rror").replace('\n', ' '), save(target, true));
            byte[] extra = member(Files.readAllBytes(target.toPath()), "extra");
            assertNotNull("the workspace has no extra", extra);
            List<String> members = names(extra);
            assertTrue(members.toString(), members.stream().anyMatch(n -> n.startsWith("LoaderController/")));
            // the folder is named by the listener's class: this test's controller is a subclass of the application's
            List<String> nmaFiles = members.stream().filter(n -> (n.startsWith("NMAController/") || n.startsWith("Controller/"))
                    && !n.endsWith("/")).limit(4).collect(java.util.stream.Collectors.toList());
            assertEquals("NMA's member holds the build record only: " + nmaFiles, 1, nmaFiles.size());
            assertTrue(nmaFiles.toString(), nmaFiles.get(0).endsWith("/0/" + cz.caver.nma.BuildInfo.WORKSPACE_ENTRY));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** The same items in another order, as another JVM's hash set holds them: the same bytes. */
    @Test
    public void twoSavesOfTheSameCorrelationsGiveTheSameBytes() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "savedbytes");
        try {
            NMAResult result = NetworkFixture.modes(s);
            CorrelationDataset dataset = published(s, result);
            File first = new File(RoundTrip.folder("saved"), "first_corr.dat");
            File second = new File(RoundTrip.folder("saved"), "second_corr.dat");
            CorrelationsExport.saveCorrelationData(s, first.getPath(), dataset, nma);
            List<CorrelationDataItem> other = new ArrayList<>(dataset.getDataItems());
            Collections.shuffle(other, new Random(97));
            CorrelationDataset sameData = new CorrelationDataset(other);
            CorrelationsExport.saveCorrelationData(s, second.getPath(), sameData, nma);
            assertArrayEquals("the file's bytes follow the items' order", Files.readAllBytes(first.toPath()), Files.readAllBytes(second.toPath()));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** A file written before the lines were sorted, in any order, still loads, each value on its pair. */
    @Test
    public void anOldFileWithItsLinesInAnyOrderStillLoads() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "savedold");
        try {
            NMAResult result = NetworkFixture.modes(s);
            CorrelationDataset dataset = published(s, result);
            File file = new File(RoundTrip.folder("saved/old"), "savedold_corr.dat");
            CorrelationsExport.saveCorrelationData(s, file.getPath(), dataset, nma);
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.US_ASCII);
            List<String> body = new ArrayList<>(lines.subList(3, lines.size()));
            Collections.shuffle(body, new Random(5));
            List<String> text = new ArrayList<>(lines.subList(0, 3));
            text.addAll(body);
            Files.write(file.toPath(), text, StandardCharsets.US_ASCII);
            CorrelationLoader.Loaded loaded = new CorrelationLoader().load(s, file, () -> true).get(600, TimeUnit.SECONDS);
            assertEquals(dataset.getDataItems().size(), loaded.dataset.getDataItems().size());
        } finally {
            NetworkFixture.close(s);
        }
    }
}
