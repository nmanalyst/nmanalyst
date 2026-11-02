package cz.caver.nma;

import com.caversoft.structure.Structure;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * A correlation file saved before the network's nodes had one rule holds a residue without a C-alpha, with 0.0, and
 * the values of the residues after it one residue early: that version's computation laid the chain's amino acids
 * over the modes' C-alpha atoms in order, and left the chain's last residue out. Such a file is refused, with a
 * message that says so, names the residue, and asks for the correlations to be computed again; the load hands
 * nothing over to publish.
 */
public class OldCorrelationFileRefusalTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    @BeforeClass
    public static void installServices() throws Exception {
        CorrelationPairsFixture.install();
    }

    @AfterClass
    public static void removeTheHome() {
        CorrelationPairsFixture.uninstall();
    }

    @Test
    public void aFileWithAResidueWithoutAnAlphaCarbonIsRefusedAndSaysWhy() throws Exception {
        // five alanines, the fourth (id 3, ALA 4) without a C-alpha: the nodes are ids 0, 1, 2 and 4
        Structure structure = CorrelationPairsFixture.structure(new Vector3f[]{
            new Vector3f(0f, 0f, 0f), new Vector3f(5f, 0f, 0f), new Vector3f(12f, 0f, 0f),
            new Vector3f(30f, 0f, 0f), new Vector3f(0f, 20f, 0f)}, Collections.singleton(3));
        try {
            CorrelationPairsFixture.modes(structure);
            // as the earlier version wrote it: ids 0 to 3, id 3's pairs at 0.0, id 4 left out
            List<String> lines = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                for (int j = 0; j < 4; j++) {
                    lines.add(i + " " + j + " " + (i == 3 || j == 3 ? "0.0" : i == j ? "1.0" : "0.5") + " true");
                }
            }
            File file = CorrelationPairsFixture.rawFile(folder.getRoot(), "old_corr.dat", 4, lines);
            long generation = CorrelationPairsFixture.controller.nextCorrelationGeneration(structure);
            try {
                new CorrelationLoader().load(structure, file,
                        () -> CorrelationPairsFixture.controller.isCurrentCorrelationGeneration(structure, generation))
                        .get(1800, TimeUnit.SECONDS); // it guards against a hang, not speed
                fail("a file of an earlier version with a residue without a C-alpha was loaded");
            } catch (ExecutionException refused) {
                assertTrue(String.valueOf(refused.getCause()), refused.getCause() instanceof CorrelationLoadException);
                CorrelationLoadException cause = (CorrelationLoadException) refused.getCause();
                assertEquals(CorrelationLoadException.Kind.FAILED, cause.getKind());
                assertEquals("The correlations of " + structure.getName() + " were not loaded: they were saved by an"
                        + " earlier version of NMAnalyst, which put the correlations that follow a residue without a"
                        + " CA on the wrong residues. Residues without a CA: ALA 4 (chain A). Please compute the"
                        + " correlations again.", cause.getMessage());
            }
        } finally {
            CorrelationPairsFixture.forget(structure);
        }
    }
}
