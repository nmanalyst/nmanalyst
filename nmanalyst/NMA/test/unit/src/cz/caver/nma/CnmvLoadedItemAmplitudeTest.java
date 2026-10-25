package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.model.ModeType;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.nma.properties.AmplitudeProperty;
import java.awt.Color;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A CNMV chart loaded from a workspace gives each item the per-mode amplitude, the chart amplitude over the square root
 * of the combination's mode count, as the CNMV computation gives a computed item. The binary chart stores no amplitude,
 * so the loader takes the mode count from the file. The item amplitude is what the cell tooltip, the CSV exports and
 * the AMPLITUDE property range show.
 * <p>
 * Each chart here is written by the real save and read back by the real loader, at the chart amplitude 5.0. A chart of
 * one mode cannot be built: an {@link NMACombination} holds at least two.
 */
public class CnmvLoadedItemAmplitudeTest {

    /**
     * The amplitude of every item in ae353c5c's COMBINE.csv, saved after a computation of the six modes at 5.0.
     */
    private static final double SIX_MODE_ITEM_AMPLITUDE = 2.041241407394409;

    private CnmvWindowFixture f;
    private File folder;
    private NMAController controller;

    @BeforeClass
    public static void installServices() throws Exception {
        CnmvWindowFixture.install();
    }

    @Before
    public void structureWithModes() throws Exception {
        f = new CnmvWindowFixture();
        controller = CnmvWindowFixture.controller;
        folder = Files.createTempDirectory("cnmv-amplitude-test").toFile();
    }

    @After
    public void dispose() {
        latestResults().remove(f.structure);
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
        folder.delete();
        f.dispose();
    }

    /**
     * The value the CNMV computation gives a six-mode item at 5.0 (NMAController, {@code scaledAmplitude}) is the one
     * ae353c5c's computed chart exported.
     */
    @Test
    public void theComputedSixModeAmplitudeIsTheExportedOne() {
        float scaledAmplitude = (float) (5.0f / Math.sqrt(6));
        assertEquals(SIX_MODE_ITEM_AMPLITUDE, scaledAmplitude, 0.0);
    }

    @Test
    public void aLoadedSixModeChartCarriesThePerModeAmplitude() throws Exception {
        List<NMADataItem> items = saveAndLoad(CnmvWindowFixture.SIX);

        assertEquals(64 * 3, items.size());
        AmplitudeProperty column = new AmplitudeProperty();
        for (NMADataItem item : items) {
            assertEquals(SIX_MODE_ITEM_AMPLITUDE, item.getAmplitude(), 0.0);
            assertEquals(SIX_MODE_ITEM_AMPLITUDE, column.computeValue(item), 0.0);
        }
    }

    /**
     * Two modes, the fewest a CNMV combination holds: the divisor is the file's own mode count.
     */
    @Test
    public void aLoadedTwoModeChartCarriesItsOwnPerModeAmplitude() throws Exception {
        List<NMADataItem> items = saveAndLoad(11, 33);

        assertEquals(4 * 3, items.size());
        float scaledAmplitude = (float) (5.0f / Math.sqrt(2));
        for (NMADataItem item : items) {
            assertEquals(scaledAmplitude, item.getAmplitude(), 0.0);
        }
    }

    /**
     * A chart of every sign combination of the modes (64 for six, 4 for two) over three spheres, saved, then loaded at
     * the chart amplitude 5.0.
     */
    private List<NMADataItem> saveAndLoad(int... modeNumbers) throws Exception {
        NMAResult result = new NMAResult(1, f.structure);
        NMAs nmas = new NMAs(1, result, ModeType.COMPUTED);
        result.setNMAs(nmas);
        LinkedHashSet<NMA> modes = new LinkedHashSet<>();
        for (int i = 0; i < modeNumbers.length; i++) {
            NMA mode = new NMA(i, modeNumbers[i], nmas);
            nmas.add(mode);
            modes.add(mode);
        }
        latestResults().put(f.structure, result);

        List<NMADataItem> items = new ArrayList<>();
        int combinations = 1 << modeNumbers.length;
        for (int c = 0; c < combinations; c++) {
            NMACombination combination = new NMACombination(500 + c, f.structure, modes, Color.CYAN);
            List<Float> phases = new ArrayList<>();
            for (int i = 0; i < modeNumbers.length; i++) {
                phases.add(((c >> i) & 1) == 0 ? 1f : -1f);
            }
            combination.setPhases(phases);
            for (int s = 0; s < 3; s++) {
                Vector4f sphere = new Vector4f(s, 0f, 0f, 1f);
                NMADataItem item
                        = new NMADataItem(0.0, new HashMap<>(), 99.0, sphere, new HashMap<>(), new HashMap<>());
                item.setModeCombination(combination);
                item.setSphereO(new SimpleEntry<>(sphere, 0.1));
                item.setSphereR(new SimpleEntry<>(sphere, 1.0));
                item.setSphereD(new SimpleEntry<>(sphere, 0.01));
                item.setSphereF(new SimpleEntry<>(sphere, 0.5));
                items.add(item);
            }
        }
        NMACombinationDataset saved = new NMACombinationDataset();
        saved.addDataItems(items);
        File file = new File(folder, "chart.dat");
        CombineNMAChartExport.saveCombineNMAChart(file.getPath(), saved, "test");

        NMACombinationDataset loaded = CombineNMAChartExport.loadCombineNMAChart(file.getPath(), f.structure, 5.0f,
                CnmvWindowFixture.CAVER_ID, controller);
        return loaded.getDataItems();
    }

    @SuppressWarnings("unchecked")
    private Map<Structure, NMAResult> latestResults() {
        try {
            Field field = NMAController.class.getDeclaredField("latestCompletedNMAResultMap");
            field.setAccessible(true);
            return (Map<Structure, NMAResult>) field.get(controller);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
