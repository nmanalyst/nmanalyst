package cz.caver.nma.workspace;

import com.caversoft.loader.StructureFileFormat;
import com.caversoft.structure.Structure;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The log says what the node rule left out or could not tell: merged insertion-code residues, once per structure;
 * modified residues with a CA in the chosen chains, once per computation; a free amino acid from a loader that keeps no
 * HETATM flag, when it happens. Each line is absent where it does not apply.
 */
public class NodeRuleLogLinesTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @Before
    public void noLines() {
        RoundTrip.log.lines.clear();
    }

    private static List<String> linesWith(String... fragments) {
        List<String> found = new ArrayList<>();
        for (String line : RoundTrip.log.lines) {
            boolean all = true;
            for (String f : fragments) {
                all &= line.toLowerCase(Locale.ROOT).contains(f.toLowerCase(Locale.ROOT));
            }
            if (all) {
                found.add(line);
            }
        }
        return found;
    }

    private static int count(String... fragments) {
        return linesWith(fragments).size();
    }

    /** One line per structure, however many computations: the residue of number 99 holds what 99 and 99A wrote. */
    @Test
    public void mergedResiduesAreNamedOncePerStructure() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outpWithInsertionCode(), "lins");
        try {
            NetworkFixture.modes(s);
            NetworkFixture.modes(s);
            assertEquals(linesWith("insertion").toString(), 1, count("insertion", "A:ARG99"));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** One line per computation: the modified residues of the chosen chains that have a CA and are left out. */
    @Test
    public void modifiedResiduesAreNamedOncePerComputation() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outpWithMse(), "lmse");
        try {
            NetworkFixture.modes(s);
            assertEquals(1, count("modified", "A:MSE88"));
            NetworkFixture.modes(s);
            assertEquals(2, count("modified", "A:MSE88"));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** A modified residue of a chain not chosen is not this computation's: an MSE in B, A computed. */
    @Test
    public void aModifiedResidueOfAChainNotChosenIsNotNamed() throws Exception {
        File copy = NetworkFixture.edited(NetworkFixture.t3r(), "t3r_mse_b", lines -> {
            List<String> out = new ArrayList<>();
            for (String l : lines) {
                if (l.startsWith("ATOM") && l.charAt(21) == 'B' && NetworkFixture.sequenceNumber(l) == 50) {
                    out.add("HETATM" + l.substring(6, 17) + "MSE" + l.substring(20));
                } else {
                    out.add(l);
                }
            }
            return out;
        });
        Structure s = NetworkFixture.open(copy, "lmseb", "A");
        try {
            NetworkFixture.modes(s);
            assertEquals(0, count("modified", "MSE50"));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** None of the three on a structure with none. */
    @Test
    public void outpLogsNoneOfThem() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "loutp");
        try {
            NetworkFixture.modes(s);
            assertEquals(0, count("insertion"));
            assertEquals(0, count("modified residue"));
            assertEquals(0, count("free amino acid"));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** Raw 4TPO's substrate leaves by the rule: no mention as a modified or merged residue. */
    @Test
    public void raw4tpoLogsNeitherMergedNorModified() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.raw4tpo(), "l4tpo", "A");
        try {
            NetworkFixture.modes(s);
            assertEquals(0, count("insertion"));
            assertEquals(0, count("modified residue"));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** A little mmCIF file: ten residues of outp, and a free TRP far from them, group_PDB HETATM. */
    private static File mmcifWithAFreeAminoAcid() throws Exception {
        List<String> out = new ArrayList<>();
        out.add("data_TEST");
        out.add("loop_");
        for (String column : new String[]{"group_PDB", "id", "type_symbol", "label_atom_id", "label_alt_id", "label_comp_id", "label_asym_id", "label_entity_id", "label_seq_id",
            "pdbx_PDB_ins_code", "Cartn_x", "Cartn_y", "Cartn_z", "occupancy", "B_iso_or_equiv", "auth_seq_id", "auth_comp_id", "auth_asym_id", "auth_atom_id", "pdbx_PDB_model_num"}) {
            out.add("_atom_site." + column);
        }
        int serial = 0;
        for (String l : Files.readAllLines(NetworkFixture.outp().toPath(), StandardCharsets.ISO_8859_1)) {
            if (l.startsWith("ATOM") && NetworkFixture.sequenceNumber(l) >= 1 && NetworkFixture.sequenceNumber(l) <= 10) {
                serial++;
                out.add(row("ATOM", serial, l.substring(12, 16).trim().substring(0, 1), l.substring(12, 16).trim(), l.substring(17, 20), NetworkFixture.sequenceNumber(l), l.substring(30, 38).trim(), l.substring(38, 46).trim(), l.substring(46, 54).trim()));
            }
        }
        out.add(row("HETATM", ++serial, "N", "N", "TRP", 505, "90.000", "90.000", "90.000"));
        out.add(row("HETATM", ++serial, "C", "CA", "TRP", 505, "91.400", "90.000", "90.000"));
        out.add(row("HETATM", ++serial, "C", "C", "TRP", 505, "92.000", "91.400", "90.000"));
        out.add("#");
        out.add("loop_");
        for (String column : new String[]{"asym_id", "entity_id", "seq_id", "mon_id", "pdb_seq_num", "auth_seq_num", "pdb_mon_id", "auth_mon_id", "pdb_strand_id", "pdb_ins_code"}) {
            out.add("_pdbx_poly_seq_scheme." + column);
        }
        Map<Integer, String> names = new TreeMap<>();
        for (String l : Files.readAllLines(NetworkFixture.outp().toPath(), StandardCharsets.ISO_8859_1)) {
            if (l.startsWith("ATOM") && NetworkFixture.sequenceNumber(l) >= 1 && NetworkFixture.sequenceNumber(l) <= 10) {
                names.put(NetworkFixture.sequenceNumber(l), l.substring(17, 20));
            }
        }
        names.forEach((number, name) -> out.add("A 1 " + number + " " + name + " " + number + " " + number + " " + name + " " + name + " A ."));
        out.add("#");
        out.add("loop_");
        for (String column : new String[]{"asym_id", "entity_id", "mon_id", "ndb_seq_num", "pdb_seq_num", "auth_seq_num", "pdb_mon_id", "auth_mon_id", "pdb_strand_id", "pdb_ins_code"}) {
            out.add("_pdbx_nonpoly_scheme." + column);
        }
        out.add("B 2 TRP 505 505 505 TRP TRP A .");
        out.add("#");
        File file = new File(RoundTrip.folder("pdb"), "free.cif");
        Files.write(file.toPath(), out, StandardCharsets.ISO_8859_1);
        return file;
    }

    private static String row(String group, int serial, String element, String atom, String name, int number, String x, String y, String z) {
        return group + " " + serial + " " + element + " " + atom + " . " + name + " A 1 " + number + " ? " + x + " " + y + " " + z + " 1.00 20.00 " + number + " " + name + " A " + atom + " 1";
    }

    /**
     * The known limit: an mmCIF loader never sets the HETATM flag, so a free amino acid read from it stays a node, as
     * today, and one log line says so.
     */
    @Test
    public void aFreeAminoAcidFromAnMmcifFileStaysAndIsNamed() throws Exception {
        List<Structure> read = RoundTrip.loader.loadStructure(mmcifWithAFreeAminoAcid(), StructureFileFormat.MMCIF).get();
        assertNotNull(read);
        Structure s = read.get(0);
        NetworkFixture.nma.getIsStructAlternateMap().put(s, false);
        try {
            NetworkFixture.chooseAllChains(s);
            List<String> ids = NetworkFixture.ids(NetworkFixture.nodeResidues(s));
            assertTrue(ids.toString(), ids.contains("A:TRP505"));
            NetworkFixture.nma.compNormalModes(s);
            assertEquals(linesWith("free").toString(), 1, count("free amino acid", "A:TRP505"));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** The same file as PDB records: the flag is there, the rule takes the residue out, and no line is due. */
    @Test
    public void aFreeAminoAcidFromAPdbFileLeavesWithoutThatLine() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.raw4tpo(), "lfree", "A");
        try {
            NetworkFixture.modes(s);
            assertEquals(0, count("free amino acid"));
        } finally {
            NetworkFixture.close(s);
        }
    }
}
