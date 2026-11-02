package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMAArrowVectorfieldStrategy;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Who reads a vector per residue. Arrows: drawn on the nodes, each from its own vector. Their render needs GL, so what
 * they draw on is read through the test of which atom gets an arrow; the drawing itself is stage C's, in the application.
 * The other two readers by residue id are not reachable: NMAVectorfieldStrategy is registered and never activated, and the
 * mass-weighted branch of the overlap (NMAController around 15395) runs only under a flag that is frozen off.
 */
public class VectorReadersNodeRuleTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static void assertArrowsOnNodes(java.io.File pdb, String name, String... chains) throws Exception {
        Structure s = NetworkFixture.open(pdb, name, chains);
        try {
            NMAResult result = NetworkFixture.modes(s);
            Method draws;
            try {
                draws = NMAArrowVectorfieldStrategy.class.getDeclaredMethod("drawsArrow", Atom.class, NMAResult.class);
            } catch (NoSuchMethodException ex) {
                fail("the arrows' test of an atom is not a method of its own yet: NMAArrowVectorfieldStrategy.drawsArrow(Atom, NMAResult)");
                return;
            }
            draws.setAccessible(true);
            Set<Atom> arrows = new HashSet<>();
            for (Atom a : s.getAtoms()) {
                if ((Boolean) draws.invoke(null, a, result)) {
                    arrows.add(a);
                }
            }
            assertEquals(new HashSet<>(NetworkFixture.nodes(s)), arrows);
            Map<Atom, Vector3f> vectors = NetworkFixture.mode(result, 7).getModeAtomMap();
            assertTrue("a node with no vector would stop the render", arrows.stream().allMatch(vectors::containsKey));
        } finally {
            NetworkFixture.close(s);
        }
    }

    @Test
    public void raw4tpoArrowsAreOnItsNodes() throws Exception {
        assertArrowsOnNodes(NetworkFixture.raw4tpo(), "ar4tpo", "A");
    }

    @Test
    public void bl8ChainCArrowsAreOnItsNodes() throws Exception {
        assertArrowsOnNodes(NetworkFixture.bl8(), "arbl8c", "C");
    }

    @Test
    public void insertionCopyArrowsAreOnItsNodes() throws Exception {
        assertArrowsOnNodes(NetworkFixture.outpWithInsertionCode(), "arins");
    }
}
