package cz.caver.nma;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * What {@link MustangWrapper#fixPdbFileSpacing(String)} does to a structure file before Mustang reads it.
 * <p>
 * The case study's 4TPO model (NMA/test/txte_case_study/data/reference/output(1)_4tpo-2-2.pdb) writes its atom names
 * from column 13 ("CA  "), where the PDB format puts a name of one-letter element from column 14 (" CA "). The rewrite
 * once added a space to every such line: every field after the name moved one column right, Mustang read wrong
 * coordinates and still reported success. It may move the name inside its own field (columns 13 to 16) only; a file
 * already in the format's columns comes out byte for byte as it went in.
 */
public class MustangSpacingTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static File suite() {
        for (File dir = new File(System.getProperty("user.dir")).getAbsoluteFile(); dir != null; dir = dir.getParentFile()) {
            if (new File(dir, "NMA/test/unit/data/structures").isDirectory()) {
                return dir;
            }
        }
        throw new AssertionError("no NMA/test/unit/data/structures at or above " + System.getProperty("user.dir"));
    }

    private File copyOf(String path) throws Exception {
        File from = new File(suite(), path);
        File to = tmp.newFile(from.getName().replace(".gz", ""));
        try (InputStream in = path.endsWith(".gz") ? new GZIPInputStream(new FileInputStream(from)) : new FileInputStream(from)) {
            Files.copy(in, to.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return to;
    }

    private static boolean record(String line) {
        return line.startsWith("ATOM") || line.startsWith("HETATM");
    }

    /** Every field of a record but its name, read from its PDB columns: serial, residue, chain, number, x y z, occupancy, B, element. */
    private static String fields(String l) {
        return l.substring(6, 11) + "|" + l.substring(17, 20) + "|" + l.charAt(21) + "|" + l.substring(22, 26) + "|"
                + l.substring(30, 54) + "|" + l.substring(54, 60) + "|" + l.substring(60, 66) + "|" + l.substring(76, 78);
    }

    @Test
    public void namesFromColumn13MoveInsideTheirFieldAndNothingElseMoves() throws Exception {
        File f = copyOf("NMA/test/txte_case_study/data/reference/output(1)_4tpo-2-2.pdb");
        List<String> before = Files.readAllLines(f.toPath(), StandardCharsets.ISO_8859_1);
        MustangWrapper.fixPdbFileSpacing(f.getAbsolutePath());
        List<String> after = Files.readAllLines(f.toPath(), StandardCharsets.ISO_8859_1);
        assertEquals("lines", before.size(), after.size());
        int records = 0;
        int fromColumn13 = 0;
        List<String> wrong = new ArrayList<>();
        for (int i = 0; i < before.size(); i++) {
            String b = before.get(i);
            String a = after.get(i);
            if (!record(b)) {
                continue;
            }
            records++;
            String name = b.substring(12, 16).trim();
            if (a.length() != b.length()) {
                wrong.add("line " + (i + 1) + ": length " + b.length() + " became " + a.length());
            } else if (!fields(a).equals(fields(b))) {
                wrong.add("line " + (i + 1) + ": fields [" + fields(b) + "] became [" + fields(a) + "]");
            } else if (name.length() == 4 && !a.substring(12, 16).equals(b.substring(12, 16))) {
                wrong.add("line " + (i + 1) + ": four-character name [" + b.substring(12, 16) + "] became [" + a.substring(12, 16) + "]");
            } else if (name.length() < 4 && b.charAt(12) != ' ' && b.substring(76, 78).trim().length() == 1
                    && !a.substring(12, 16).equals(" " + b.substring(12, 15))) {
                wrong.add("line " + (i + 1) + ": name [" + b.substring(12, 16) + "] became [" + a.substring(12, 16) + "], not ["
                        + " " + b.substring(12, 15) + "]");
            }
            fromColumn13 += b.charAt(12) != ' ' ? 1 : 0;
        }
        System.out.println("SPACING|4tpo model|records " + records + "|names from column 13 " + fromColumn13 + "|wrong " + wrong.size());
        assertEquals("records of the 4TPO model", 3173, records);
        assertTrue(wrong.size() + " records whose fields moved or whose name is not where the format puts it, the first: "
                + wrong.subList(0, Math.min(3, wrong.size())), wrong.isEmpty());
    }

    private void unchanged(String path) throws Exception {
        File f = copyOf(path);
        byte[] before = Files.readAllBytes(f.toPath());
        MustangWrapper.fixPdbFileSpacing(f.getAbsolutePath());
        assertArrayEquals(path + " byte for byte", before, Files.readAllBytes(f.toPath()));
    }

    @Test
    public void aFileInTheFormatsColumnsIsLeftByteForByte() throws Exception {
        unchanged("NMA/test/unit/data/structures/1t3r.pdb.gz");
        unchanged("NMA/test/unit/data/structures/1z8o_A.pdb.gz");
    }
}
