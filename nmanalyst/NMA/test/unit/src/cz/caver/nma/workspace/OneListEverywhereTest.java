package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.correlation.CorrelationDatasetValidator;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.ResidueKey;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import static org.junit.Assert.assertEquals;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * One list everywhere: the saved row, the masses, the residues with a fluctuation, the correlation list and the
 * validator's count all equal the node list. Each test names every list that differs, not only the first.
 */
public class OneListEverywhereTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static void compare(List<String> problems, String what, List<String> wanted, List<String> got) {
        if (!wanted.equals(got)) {
            List<String> missing = new ArrayList<>(wanted);
            missing.removeAll(got);
            List<String> extra = new ArrayList<>(got);
            extra.removeAll(wanted);
            problems.add(what + ": " + got.size() + " against " + wanted.size() + " nodes; missing "
                    + missing.stream().limit(4).collect(Collectors.toList()) + ", extra " + extra.stream().limit(4).collect(Collectors.toList()));
        }
    }

    /** A token of the saved row, "A.His1 ", as chain:NAMEnumber. */
    private static String fromRow(String token) {
        String t = token.trim();
        int digits = 2;
        while (digits < t.length() && !Character.isDigit(t.charAt(digits))) {
            digits++;
        }
        return t.charAt(0) + ":" + t.substring(2, digits).toUpperCase(Locale.ROOT) + t.substring(digits);
    }

    private static void assertOneList(File pdb, String name, int nodes, String... chains) throws Exception {
        Structure s = NetworkFixture.open(pdb, name, chains);
        try {
            NMAController nma = NetworkFixture.nma;
            List<Residue> rule = NetworkFixture.ruleResidues(s);
            List<String> wanted = NetworkFixture.ids(rule);
            assertEquals(name + ": the rule's own count", nodes, wanted.size());
            List<String> problems = new ArrayList<>();
            compare(problems, "node list", wanted, NetworkFixture.sortedIds(NetworkFixture.nodeResidues(s)));
            NMAResult result = NetworkFixture.modes(s);
            NMA mode7 = NetworkFixture.mode(result, 7);
            if (mode7.getModeArrayList().size() != wanted.size()) {
                problems.add("vector rows: " + mode7.getModeArrayList().size() + " against " + wanted.size() + " nodes");
            }
            compare(problems, "saved row", wanted, result.getNMAs().getAaLetters().stream().map(OneListEverywhereTest::fromRow).collect(Collectors.toList()));
            compare(problems, "controller's masses", wanted, NetworkFixture.sortedIds(nma.getMassesDataByStruct(s).keySet()));
            List<String> resultMasses = new ArrayList<>();
            for (Residue r : s.getResidues()) {
                if (result.getNMAs().getResidueMassHashMap().containsKey(new ResidueKey(r))) {
                    resultMasses.add(NetworkFixture.id(r));
                }
            }
            compare(problems, "the result's masses", wanted, resultMasses);
            nma.computeFluctuationsSequentially(s, result);
            Map<Residue, Double> fluctuations = nma.getFluctMapRawByMode(s).get(mode7);
            compare(problems, "fluctuations", wanted, fluctuations == null ? new ArrayList<>() : NetworkFixture.sortedIds(fluctuations.keySet()));
            List<String> chosen = NetworkFixture.chosenChains(s);
            compare(problems, "correlation list", wanted, NetworkFixture.sortedIds(nma.getChainListResidues(s, chosen)));
            Method count = CorrelationDatasetValidator.class.getDeclaredMethod("calculateExpectedResidueCount", Structure.class, List.class);
            count.setAccessible(true);
            int validator = (Integer) count.invoke(null, s, chosen);
            if (validator != wanted.size()) {
                problems.add("validator's count: " + validator + " against " + wanted.size() + " nodes");
            }
            assertEquals(name + ": " + problems, new ArrayList<String>(), problems);
        } finally {
            NetworkFixture.close(s);
        }
    }

    @Test
    public void outpHasOneList() throws Exception {
        assertOneList(NetworkFixture.outp(), "outp", 407);
    }

    @Test
    public void z8oHasOneList() throws Exception {
        assertOneList(NetworkFixture.z8o(), "1Z8O", 402);
    }

    @Test
    public void t3rBothChainsHasOneList() throws Exception {
        assertOneList(NetworkFixture.t3r(), "1t3r", 198);
    }

    @Test
    public void theMseCopyHasOneList() throws Exception {
        assertOneList(NetworkFixture.outpWithMse(), "outp_mse", 406);
    }

    @Test
    public void raw4tpoHasOneList() throws Exception {
        assertOneList(NetworkFixture.raw4tpo(), "4tpo_raw", 398, "A");
    }

    @Test
    public void bl8ChainCHasOneList() throws Exception {
        assertOneList(NetworkFixture.bl8(), "1BL8_c", 97, "C");
    }

    @Test
    public void bl8AllChainsHasOneList() throws Exception {
        assertOneList(NetworkFixture.bl8(), "1BL8", 388);
    }

    @Test
    public void t3rChainAHasOneList() throws Exception {
        assertOneList(NetworkFixture.t3r(), "1t3r_a", 99, "A");
    }

    @Test
    public void theInsertionCopyHasOneList() throws Exception {
        assertOneList(NetworkFixture.outpWithInsertionCode(), "outp_ins", 406);
    }

    @Test
    public void aResidueWithoutItsCaLeavesEveryList() throws Exception {
        assertOneList(NetworkFixture.cqwWithoutACa(), "1cqw_noca", 294);
    }
}
