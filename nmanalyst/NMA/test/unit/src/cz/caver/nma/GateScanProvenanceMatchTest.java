package cz.caver.nma;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The read-time provenance check (R2): whether a held gate-scan table actually
 * describes the chart being drawn.
 *
 * <p>WHY THIS IS CHECKED AT READ TIME AND NOT CLEARED ON CHANGE. The controller
 * drops its table on the combinations lifecycle, not on mode change, so a user
 * who runs a scan and then edits the mode set still holds a table that no longer
 * describes the chart. Comparing at every read is strictly stronger than
 * clearing, because it also catches a mode set that changed without an event
 * firing.</p>
 *
 * <p>WHAT A FALSE ANSWER WOULD COST. The table's rows are keyed by signed mode
 * vector alone — {@code comb_p11_m33_…} says nothing about which structure or
 * tunnel produced it. A table from another structure would therefore RESOLVE
 * against a chart with the same mode numbers and rank its columns by another
 * protein's gate. No exception, no empty column: a confident, wrong ranking.
 * That is the failure this predicate exists to make impossible, so every field
 * it compares is tested for its own mismatch.</p>
 *
 * @author pierreb
 */
public class GateScanProvenanceMatchTest {

    private static final int[] MODES = {11, 33, 36, 61, 63, 69};
    private static final String STRUCTURE = "outp";
    private static final String TUNNEL = "tun_cl_025_1";
    private static final int CAVER_ID = 60;

    @Test
    public void matchingProvenanceIsAccepted() throws Exception {
        Fixture f = new Fixture();
        assertTrue(NMACombinationDataset.provenanceMatches(
                f.table(STRUCTURE, TUNNEL, CAVER_ID, MODES), f.structure, f.tunnel, f.combo));
    }

    /** A table from another structure must not rank this chart. */
    @Test
    public void aDifferentStructureIsRefused() throws Exception {
        Fixture f = new Fixture();
        assertFalse(NMACombinationDataset.provenanceMatches(
                f.table("someOtherProtein", TUNNEL, CAVER_ID, MODES), f.structure, f.tunnel, f.combo));
    }

    /** Same structure, different tunnel: a different gate, so a different ranking. */
    @Test
    public void aDifferentTunnelNameIsRefused() throws Exception {
        Fixture f = new Fixture();
        assertFalse(NMACombinationDataset.provenanceMatches(
                f.table(STRUCTURE, "tun_cl_001_1", CAVER_ID, MODES), f.structure, f.tunnel, f.combo));
    }

    /** Names can be edited; the CAVER id is the identity that travels. */
    @Test
    public void aDifferentCaverIdIsRefused() throws Exception {
        Fixture f = new Fixture();
        assertFalse(NMACombinationDataset.provenanceMatches(
                f.table(STRUCTURE, TUNNEL, 61, MODES), f.structure, f.tunnel, f.combo));
    }

    /** The same modes in another order are a different sign vector per column. */
    @Test
    public void modesInADifferentOrderAreRefused() throws Exception {
        Fixture f = new Fixture();
        int[] reordered = {33, 11, 36, 61, 63, 69};
        assertFalse(NMACombinationDataset.provenanceMatches(
                f.table(STRUCTURE, TUNNEL, CAVER_ID, reordered), f.structure, f.tunnel, f.combo));
    }

    /** One mode swapped out: same length, different chart. */
    @Test
    public void aDifferentModeIsRefused() throws Exception {
        Fixture f = new Fixture();
        int[] swapped = {11, 33, 36, 61, 63, 70};
        assertFalse(NMACombinationDataset.provenanceMatches(
                f.table(STRUCTURE, TUNNEL, CAVER_ID, swapped), f.structure, f.tunnel, f.combo));
    }

    /** Fewer modes: the chart is not the one that was scanned. */
    @Test
    public void aDifferentModeCountIsRefused() throws Exception {
        Fixture f = new Fixture();
        int[] shorter = {11, 33, 36, 61, 63};
        assertFalse(NMACombinationDataset.provenanceMatches(
                f.table(STRUCTURE, TUNNEL, CAVER_ID, shorter), f.structure, f.tunnel, f.combo));
    }

    /** No active tunnel to compare against: refuse rather than assume. */
    @Test
    public void aMissingTunnelIsRefused() throws Exception {
        Fixture f = new Fixture();
        assertFalse(NMACombinationDataset.provenanceMatches(
                f.table(STRUCTURE, TUNNEL, CAVER_ID, MODES), f.structure, null, f.combo));
    }

    /** No table and no combination are both simply "do not rank". */
    @Test
    public void absentInputsAreRefusedWithoutThrowing() throws Exception {
        Fixture f = new Fixture();
        assertFalse(NMACombinationDataset.provenanceMatches(null, f.structure, f.tunnel, f.combo));
        assertFalse(NMACombinationDataset.provenanceMatches(
                f.table(STRUCTURE, TUNNEL, CAVER_ID, MODES), f.structure, f.tunnel, null));
    }

    // =====================================================================
    // Fixture
    // =====================================================================
    private static final class Fixture {

        final Structure structure = new Structure();
        final Tunnel tunnel = new Tunnel(CAVER_ID);
        final NMACombination combo;

        Fixture() throws IncompleteDataException {
            structure.setName(STRUCTURE);
            tunnel.setName(TUNNEL);
            LinkedHashSet<NMA> modes = new LinkedHashSet<>();
            for (int i = 0; i < MODES.length; i++) {
                modes.add(new FixedStructureNMA(i, MODES[i] - 1, structure));
            }
            combo = new NMACombination(1, structure, modes, null);
            List<Float> phases = new ArrayList<>();
            for (int i = 0; i < MODES.length; i++) {
                phases.add(1f);
            }
            combo.setPhases(phases);
        }

        GateScanTable table(String structureName, String tunnelName, int caverId, int[] modes) {
            StorableGateScanProvenance prov = new StorableGateScanProvenance();
            prov.structure = structureName;
            prov.tunnelName = tunnelName;
            prov.tunnelCaverId = caverId;
            List<Integer> list = new ArrayList<>();
            for (int m : modes) {
                list.add(m);
            }
            prov.modes = list;
            prov.gateSphereIndex = 50;
            prov.refBaseR = 0.5578;
            return new GateScanTable(prov, Collections.<StorableGateScanRow>emptyList());
        }
    }

    private static final class FixedStructureNMA extends NMA {

        private final Structure fixedStructure;

        FixedStructureNMA(int id, int number, Structure structure) throws IncompleteDataException {
            super(id, number, null);
            this.fixedStructure = structure;
        }

        @Override
        public Structure getStructure() {
            return fixedStructure;
        }
    }
}
