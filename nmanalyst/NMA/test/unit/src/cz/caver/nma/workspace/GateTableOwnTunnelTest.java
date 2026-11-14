package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.GateScanTable;
import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.NMAController;
import cz.caver.nma.batch.SignScanBatch;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * A gate-scan table made at run time by a ranking (SignScanBatch's stamp) is read for the tunnel it was ranked for,
 * not for a tunnel of another tunnel set with the same name and CAVER id (two sets of one structure share CAVER ids;
 * the table is held per structure). Lines start with "GATETUN|".
 */
public class GateTableOwnTunnelTest {

    private static final int[] MODES = {7, 8, 9, 10, 11, 12};
    private static Structure structure;
    private static NMAResult result;
    private static NMACombination combination;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
        structure = NetworkFixture.open(NetworkFixture.t3r(), "gatetun");
        result = NetworkFixture.modes(structure);
        LinkedHashSet<NMA> modes = new LinkedHashSet<>();
        for (int m : MODES) {
            modes.add(NetworkFixture.mode(result, m));
        }
        combination = new NMACombination(1, structure, modes, null);
        List<Float> phases = new ArrayList<>();
        for (int i = 0; i < MODES.length; i++) {
            phases.add(1f);
        }
        combination.setPhases(phases);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    static boolean matches(GateScanTable table, Tunnel tunnel) throws Exception {
        Method m = NMACombinationDataset.class.getDeclaredMethod("provenanceMatches", GateScanTable.class, Structure.class,
                Tunnel.class, NMACombination.class);
        m.setAccessible(true);
        return (Boolean) m.invoke(null, table, structure, tunnel, combination);
    }

    @Test
    public void aRankedTableIsReadForItsOwnTunnelOnly() throws Exception {
        // two tunnels of one name and CAVER id, as two tunnel sets of one structure hold them
        Tunnel ranked = NetworkFixture.tunnel(structure, "tun_cl_025_1", new ArrayList<>(Arrays.asList(new Vector4f(1f, 2f, 3f, 1f))));
        Tunnel other = NetworkFixture.tunnel(structure, "tun_cl_025_1", new ArrayList<>(Arrays.asList(new Vector4f(4f, 5f, 6f, 1f))));
        List<NMA> swept = new ArrayList<>(combination.getNmaSet());
        Method stamp = SignScanBatch.class.getDeclaredMethod("stampGateScanTable", NMAController.class, Structure.class,
                Tunnel.class, List.class, int[].class, int.class, double.class, Map.class, Map.class);
        stamp.setAccessible(true);
        stamp.invoke(null, NetworkFixture.nma, structure, ranked, swept, MODES, 0, 0.5,
                new HashMap<String, Object>(), new HashMap<String, List<Integer>>());
        GateScanTable table = NetworkFixture.nma.getGateScanTableByStruct(structure);
        boolean own = matches(table, ranked);
        boolean another = matches(table, other);
        System.out.println("GATETUN|ids " + ranked.getId() + " and " + other.getId() + "; the table read for the tunnel it was ranked "
                + "for " + own + ", for the other set's tunnel of the same name and id " + another);
        assertEquals("read for the tunnel it was ranked for", true, own);
        assertEquals("read for another set's tunnel of the same name and CAVER id", false, another);
    }

    /**
     * A workspace saved before a table was kept to its own tunnel can hold the table of one tunnel beside the CNMV chart
     * of another: at the reopen its tunnel cannot be told, so it is not shown, and that is said once.
     */
    @Test
    public void aTableSavedBesideAnotherTunnelsChartIsNotShown() throws Exception {
        Tunnel chartTunnel = NetworkFixture.tunnel(structure, "tun_cl_002_1", new ArrayList<>(Arrays.asList(new Vector4f(7f, 8f, 9f, 1f))));
        cz.caver.nma.StorableGateScanProvenance prov = new cz.caver.nma.StorableGateScanProvenance();
        prov.structure = structure.getName();
        prov.tunnelName = "tun_cl_001_1";
        prov.tunnelCaverId = chartTunnel.getId();
        prov.modes = new ArrayList<>(Arrays.asList(7, 8, 9, 10, 11, 12));
        prov.gateSphereIndex = 0;
        cz.caver.nma.StorableCombineNMAChart chart = new cz.caver.nma.StorableCombineNMAChart();
        chart.gateScanProvenance = prov;
        chart.gateScanRows = new ArrayList<>(Arrays.asList(new cz.caver.nma.StorableGateScanRow()));
        NetworkFixture.nma.setGateScanTableByStruct(structure, null);
        String said = "not shown: saved beside another tunnel's chart";
        int before = RoundTrip.linesWith(said).isEmpty() ? 0 : RoundTrip.linesWith(said).split("\n").length;
        Method restore = NMAController.class.getDeclaredMethod("restoreGateScanTable",
                cz.caver.nma.StorableCombineNMAChart.class, Structure.class, Tunnel.class);
        restore.setAccessible(true);
        restore.invoke(NetworkFixture.nma, chart, structure, chartTunnel);
        GateScanTable back = NetworkFixture.nma.getGateScanTableByStruct(structure);
        int after = RoundTrip.linesWith(said).isEmpty() ? 0 : RoundTrip.linesWith(said).split("\n").length;
        System.out.println("GATETUN|a table naming tun_cl_001_1 restored beside tun_cl_002_1's chart: shown " + (back != null)
                + (back != null ? ", read for the chart's tunnel " + matches(back, chartTunnel) : "") + "; lines saying so " + (after - before));
        assertEquals("a table of another tunnel is not shown beside this chart", null, back);
        assertEquals("one line says so", 1, after - before);
    }
}
