package cz.caver.nma;

import static org.junit.Assert.assertEquals;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The message after an alignment gives what Mustang reported, with no judgment: the residue pairs (its .afasta's columns
 * where the first two structures both have a residue) and the RMSD its .rms_rot gives for the two, as Mustang wrote it.
 */
public class MustangNumbersTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private String numbers(String afasta, String rmsRot) throws Exception {
        File base = new File(tmp.getRoot(), "testMustang");
        Files.write(new File(base.getPath() + ".afasta").toPath(), afasta.getBytes(StandardCharsets.UTF_8));
        Files.write(new File(base.getPath() + ".rms_rot").toPath(), rmsRot.getBytes(StandardCharsets.UTF_8));
        return MustangWrapper.mustangNumbers(base.getPath());
    }

    @Test
    public void twoStructures() throws Exception {
        assertEquals("3 residue pairs, RMSD 2.6 A", numbers(">a.pdb\nAB-CD\n>b.pdb\nA-BCD\n",
                "RMSD matrix (based on multiple superpostion):\n       1    2  \n     ----------\n  1|  ---  2.6\n  2|  2.6  ---\n"));
    }

    @Test
    public void threeStructuresSayWhichTwo() throws Exception {
        assertEquals("2 residue pairs, RMSD 3.6 A between the first two structures", numbers(">a.pdb\nAB-C\n>b.pdb\nA-BC\n>c.pdb\nABCC\n",
                "RMSD matrix (based on multiple superpostion):\n       1    2    3\n  1|  ---  3.6  3.1\n  2|  3.6  ---  2.9\n  3|  3.1  2.9  ---\n"));
    }

    @Test
    public void filesThatCannotBeReadAreSaidSo() throws Exception {
        assertEquals("its numbers could not be read", MustangWrapper.mustangNumbers(new File(tmp.getRoot(), "none").getPath()));
    }
}
