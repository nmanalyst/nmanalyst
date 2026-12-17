package cz.caver.nma;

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
 * already in the format's columns comes out as it went in, line endings aside: the rewrite ends its lines as the
 * platform does (CRLF on Windows), and Mustang reads either the same way.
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

    /** The file's text with its line endings ignored (CRLF read as LF). */
    private static String text(File f) throws Exception {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.ISO_8859_1).replace("\r\n", "\n");
    }

    private void unchanged(String path) throws Exception {
        File f = copyOf(path);
        String before = text(f);
        MustangWrapper.fixPdbFileSpacing(f.getAbsolutePath());
        assertEquals(path + " as it went in, line endings aside", before, text(f));
    }

    @Test
    public void aFileInTheFormatsColumnsIsLeftAsItWas() throws Exception {
        unchanged("NMA/test/unit/data/structures/1t3r.pdb.gz");
        unchanged("NMA/test/unit/data/structures/1z8o_A.pdb.gz");
    }

    /** The file with every line longer than the length cut to it, as a new file of the test's folder. */
    private File cut(File f, int length) throws Exception {
        List<String> out = new ArrayList<>();
        for (String l : Files.readAllLines(f.toPath(), StandardCharsets.ISO_8859_1)) {
            out.add(l.length() > length ? l.substring(0, length) : l);
        }
        File to = tmp.newFile(f.getName().replace(".pdb", "_cut" + length + ".pdb"));
        Files.write(to.toPath(), out, StandardCharsets.ISO_8859_1);
        return to;
    }

    @Test
    public void linesCutShortAreLeftAsTheyWereWithoutAnException() throws Exception {
        File z8o = copyOf("NMA/test/unit/data/structures/1z8o_A.pdb.gz");
        for (int length : new int[] {66, 54}) {
            File f = cut(z8o, length);
            String before = text(f);
            MustangWrapper.fixPdbFileSpacing(f.getAbsolutePath());
            assertEquals("1Z8O with every line cut to " + length + " characters, line endings aside", before, text(f));
        }
    }

    @Test
    public void hetatmRecordsComeOutAsWritten() throws Exception {
        File z8o = copyOf("NMA/test/unit/data/structures/1z8o_A.pdb.gz");
        // the same file with each HETATM record's element in columns 77 to 78, where most files write it
        List<String> withElements = new ArrayList<>();
        for (String l : Files.readAllLines(z8o.toPath(), StandardCharsets.ISO_8859_1)) {
            String name = l.startsWith("HETATM") ? l.substring(12, 16).trim() : "";
            withElements.add(name.isEmpty() ? l : l.substring(0, 76) + String.format("%2s", name.startsWith("FE") ? "FE" : name.substring(0, 1))
                    + l.substring(78));
        }
        File elements = tmp.newFile("1z8o_hetatm_elements.pdb");
        Files.write(elements.toPath(), withElements, StandardCharsets.ISO_8859_1);
        for (File f : new File[] {z8o, elements}) {
            List<String> before = Files.readAllLines(f.toPath(), StandardCharsets.ISO_8859_1);
            MustangWrapper.fixPdbFileSpacing(f.getAbsolutePath());
            List<String> after = Files.readAllLines(f.toPath(), StandardCharsets.ISO_8859_1);
            assertEquals(f.getName() + ": lines", before.size(), after.size());
            int records = 0;
            List<String> changed = new ArrayList<>();
            for (int i = 0; i < before.size(); i++) {
                if (before.get(i).startsWith("HETATM")) {
                    records++;
                    if (!before.get(i).equals(after.get(i))) {
                        changed.add("line " + (i + 1) + ": [" + before.get(i) + "] became [" + after.get(i) + "]");
                    }
                }
            }
            System.out.println("SPACING|" + f.getName() + "|HETATM records " + records + "|changed " + changed.size());
            assertTrue(f.getName() + ": HETATM records " + records, records > 300);
            assertTrue(f.getName() + ": " + changed.size() + " HETATM records changed, the first: " + changed.subList(0, Math.min(2, changed.size())),
                    changed.isEmpty());
        }
    }

    @Test
    public void withNoElementAStandardAminoAcidsNameFromColumn13MovesInsideItsField() throws Exception {
        File model = copyOf("NMA/test/txte_case_study/data/reference/output(1)_4tpo-2-2.pdb");
        List<String> lines = Files.readAllLines(model.toPath(), StandardCharsets.ISO_8859_1);
        List<String> blank = new ArrayList<>();
        for (String l : lines) {
            blank.add(record(l) && l.length() >= 78 ? l.substring(0, 76) + "  " + l.substring(78) : l);
        }
        File noElement = tmp.newFile("4tpo_model_no_element.pdb");
        Files.write(noElement.toPath(), blank, StandardCharsets.ISO_8859_1);
        for (File f : new File[] {noElement, cut(model, 66)}) {
            List<String> before = Files.readAllLines(f.toPath(), StandardCharsets.ISO_8859_1);
            MustangWrapper.fixPdbFileSpacing(f.getAbsolutePath());
            List<String> after = Files.readAllLines(f.toPath(), StandardCharsets.ISO_8859_1);
            assertEquals(f.getName() + ": lines", before.size(), after.size());
            int moved = 0;
            List<String> wrong = new ArrayList<>();
            for (int i = 0; i < before.size(); i++) {
                String b = before.get(i);
                // an amino acid's name of one to three characters from column 13: one place right, nothing else moves
                boolean move = b.startsWith("ATOM") && b.charAt(12) != ' ' && b.charAt(15) == ' ';
                String expected = move ? b.substring(0, 12) + " " + b.substring(12, 15) + b.substring(16) : b;
                moved += move ? 1 : 0;
                if (!after.get(i).equals(expected)) {
                    wrong.add("line " + (i + 1) + ": [" + b + "] became [" + after.get(i) + "]");
                }
            }
            System.out.println("SPACING|" + f.getName() + "|names moved " + moved + "|wrong " + wrong.size());
            assertTrue(f.getName() + ": names from column 13 " + moved, moved > 3000);
            assertTrue(f.getName() + ": " + wrong.size() + " lines not as the format puts them, the first: " + wrong.subList(0, Math.min(2, wrong.size())),
                    wrong.isEmpty());
        }
    }
}
