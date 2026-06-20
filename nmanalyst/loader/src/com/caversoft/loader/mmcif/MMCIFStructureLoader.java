package com.caversoft.loader.mmcif;

import com.caversoft.loader.LoaderUtils;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.loader.pdbx.AbstractPDBXMMCIFStructureLoader;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.AtomType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.symmetry.Symmetry;
import java.io.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 * MMCIF file format loader.
 * <p>
 * TODO extract format parsing to MMCIFReader class
 * TODO extract PDBX/mmCIF common logic to AbstractPDBXMMCIFStructureLoader
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class MMCIFStructureLoader extends AbstractPDBXMMCIFStructureLoader {

    private static final String ATOM_SITE_CATEGORY = "atom_site";
    private static final String PDBX_POLY_SEQ_SCHEME_CATEGORY = "pdbx_poly_seq_scheme";
    private static final String PDBX_NONPOLY_SCHEME_CATEGORY = "pdbx_nonpoly_scheme";
    private static final String PDBX_STRUCT_OPER_LIST = "pdbx_struct_oper_list";

    private static final String IDENTITY_OPERATION_TYPE = "identity operation";
    private static final String SYMMETRY_OPERATION_TYPE = "symmetry operation";
    
    private static final String ID_ITEM = "id";
    private static final String TYPE_SYMBOL_ITEM = "type_symbol";
    private static final String AUTH_ATOM_ID_ITEM = "auth_atom_id";
    private static final String AUTH_ASYM_ID_ITEM = "auth_asym_id";
    private static final String AUTH_SEQ_ID_ITEM = "auth_seq_id";
    private static final String LABEL_ALT_ID_ITEM = "label_alt_id";
    private static final String LABEL_ATOM_ID_ITEM = "label_atom_id";
    private static final String LABEL_ASYM_ID_ITEM = "label_asym_id";
    private static final String LABEL_SEQ_ID_ITEM = "label_seq_id";
    private static final String CARTN_X_ITEM = "Cartn_x";
    private static final String CARTN_Y_ITEM = "Cartn_y";
    private static final String CARTN_Z_ITEM = "Cartn_z";
    private static final String OCCUPANCY_ITEM = "occupancy";
    private static final String B_ISO_OR_EQUIV_ITEM = "B_iso_or_equiv";
    private static final String PDBX_PDB_MODEL_NUM_ITEM = "pdbx_PDB_model_num";
    
    private static final String MON_ID_ITEM = "mon_id";
    private static final String AUTH_SEQ_NUM_ITEM = "auth_seq_num";
    private static final String PDB_SEQ_NUM_ITEM = "pdb_seq_num";
    private static final String PDB_STRAND_ID_ITEM = "pdb_strand_id";
    private static final String PDB_INS_CODE_ITEM = "pdb_ins_code";
    
    private static final String TYPE_ITEM = "type";
    private static final String MATRIX_1_1_ITEM = "matrix[1][1]";
    private static final String MATRIX_1_2_ITEM = "matrix[1][2]";
    private static final String MATRIX_1_3_ITEM = "matrix[1][3]";
    private static final String MATRIX_2_1_ITEM = "matrix[2][1]";
    private static final String MATRIX_2_2_ITEM = "matrix[2][2]";
    private static final String MATRIX_2_3_ITEM = "matrix[2][3]";
    private static final String MATRIX_3_1_ITEM = "matrix[3][1]";
    private static final String MATRIX_3_2_ITEM = "matrix[3][2]";
    private static final String MATRIX_3_3_ITEM = "matrix[3][3]";
    private static final String VECTOR_1_ITEM = "vector[1]";
    private static final String VECTOR_2_ITEM = "vector[2]";
    private static final String VECTOR_3_ITEM = "vector[3]";
    
    private static final Set<String> CATEGORIES = Stream.of(
                ATOM_SITE_CATEGORY,
                PDBX_NONPOLY_SCHEME_CATEGORY,
                PDBX_POLY_SEQ_SCHEME_CATEGORY,
                PDBX_STRUCT_OPER_LIST)
            .collect(Collectors.toSet());

    // Categories also accepted in single-row key-value form (no loop_). Limited to
    // pdbx_nonpoly_scheme so a lone non-polymer group is not lost; pdbx_struct_oper_list
    // (symmetry) deliberately stays loop-only.
    private static final Set<String> KEY_VALUE_CATEGORIES =
            Collections.singleton(PDBX_NONPOLY_SCHEME_CATEGORY);

    @Override
    protected List<Structure> loadStructureImpl(File file) throws StructureLoaderException {
        ParsedTables parsed;
        try {
            parsed = parseTables(LoaderUtils.determineInputReader(file), CATEGORIES, KEY_VALUE_CATEGORIES);
        } catch (IOException ex) {
            throw new StructureLoaderException("Failed to parse mmCIF data " + file, ex);
        }
        Map<String, List<String>> tableItems = parsed.tableItems;
        Map<String, List<String>> tableRows = parsed.tableRows;

        // parse atoms first, there might be residues without atom coordinates
        List<String> atomSiteItems = tableItems
                .getOrDefault(ATOM_SITE_CATEGORY, Collections.emptyList());
        if (atomSiteItems.isEmpty()) {
            throw new StructureLoaderException("There are no atoms in the data " + file);
        }

        // extract atom data column indices
        AtomSiteIndices asi = new AtomSiteIndices();
        asi.id = itemIndex(atomSiteItems, ID_ITEM, file);
        asi.typeSymbol = itemIndex(atomSiteItems, TYPE_SYMBOL_ITEM, file);
        asi.authAtomId = itemIndex(atomSiteItems, AUTH_ATOM_ID_ITEM, file);
        asi.authAsymId = itemIndex(atomSiteItems, AUTH_ASYM_ID_ITEM, file);
        asi.authSeqId = itemIndex(atomSiteItems, AUTH_SEQ_ID_ITEM, file);
        asi.labelAltId = itemIndex(atomSiteItems, LABEL_ALT_ID_ITEM, file);
        asi.labelAtomId = itemIndex(atomSiteItems, LABEL_ATOM_ID_ITEM, file);
        asi.labelAsymId = itemIndex(atomSiteItems, LABEL_ASYM_ID_ITEM, file);
        asi.labelSeqId = itemIndex(atomSiteItems, LABEL_SEQ_ID_ITEM, file);
        asi.x = itemIndex(atomSiteItems, CARTN_X_ITEM, file);
        asi.y = itemIndex(atomSiteItems, CARTN_Y_ITEM, file);
        asi.z = itemIndex(atomSiteItems, CARTN_Z_ITEM, file);
        asi.occupancy = itemIndex(atomSiteItems, OCCUPANCY_ITEM, file, false);
        asi.bFactor = itemIndex(atomSiteItems, B_ISO_OR_EQUIV_ITEM, file, false);
        asi.pdbModelNum = itemIndex(atomSiteItems, PDBX_PDB_MODEL_NUM_ITEM, file, false);
        
        Map<ModelId, Map<String, List<Atom>>> atoms = new LinkedHashMap<>();
        Map<ModelId, List<Vector3f>> atomPositions = new HashMap<>();
        
        tableRows.get(ATOM_SITE_CATEGORY).forEach(r -> {
            parseAtomRow(r, asi, atoms, atomPositions);
        });
        
        // parse residues
        List<String> polySeqSchemeItems = tableItems
                .getOrDefault(PDBX_POLY_SEQ_SCHEME_CATEGORY, Collections.emptyList());
        if (polySeqSchemeItems.isEmpty()) {
            throw new StructureLoaderException("There are no residues in the data " + file);
        }
        
        // extract residue data (poly_seq) column indices
        ResidueIndices ri = new ResidueIndices();
        ri.mon = itemIndex(polySeqSchemeItems, MON_ID_ITEM, file);
        ri.authSeqNum = itemIndex(polySeqSchemeItems, AUTH_SEQ_NUM_ITEM, file);
        ri.pdbSeqNum = itemIndex(polySeqSchemeItems, PDB_SEQ_NUM_ITEM, file);
        ri.pdbStrandId = itemIndex(polySeqSchemeItems, PDB_STRAND_ID_ITEM, file);
        ri.pdbInsCode = itemIndex(polySeqSchemeItems, PDB_INS_CODE_ITEM, file);
        
        Map<ModelId, Structure> structures = new LinkedHashMap<>();
        
        tableRows.get(PDBX_POLY_SEQ_SCHEME_CATEGORY).forEach(r -> {
            Residue residue = parseResidueRow(r, ri);
            if (residue != null) {
                addResidueIfAtomsPresent(residue, structures, atoms, file);
            }
        });
        
        List<String> nonpolySchemeItems = tableItems
                .getOrDefault(PDBX_NONPOLY_SCHEME_CATEGORY, Collections.emptyList());
        if (!nonpolySchemeItems.isEmpty()) {
            // extract residue data (nonpoly) column indices
            ri.mon = itemIndex(nonpolySchemeItems, MON_ID_ITEM, file);
            ri.authSeqNum = itemIndex(nonpolySchemeItems, AUTH_SEQ_NUM_ITEM, file);
            ri.pdbSeqNum = itemIndex(nonpolySchemeItems, PDB_SEQ_NUM_ITEM, file);
            ri.pdbStrandId = itemIndex(nonpolySchemeItems, PDB_STRAND_ID_ITEM, file);
            ri.pdbInsCode = itemIndex(nonpolySchemeItems, PDB_INS_CODE_ITEM, file);
        
            tableRows.get(PDBX_NONPOLY_SCHEME_CATEGORY).forEach(r -> {
                Residue residue = parseResidueRow(r, ri);
                if (residue != null) {
                    addResidueIfAtomsPresent(residue, structures, atoms, file);
                }
            });
        }
        
        // parse symmetries
        List<String> structOperItems = tableItems
                .getOrDefault(PDBX_STRUCT_OPER_LIST, Collections.emptyList());
        if (!structOperItems.isEmpty()) {
            // extract symmetry data column indices
            SymmetryIndices si = new SymmetryIndices();
            si.id = itemIndex(structOperItems, ID_ITEM, file);
            si.type = itemIndex(structOperItems, TYPE_ITEM, file);
            
            si.m11 = itemIndex(structOperItems, MATRIX_1_1_ITEM, file);
            si.m12 = itemIndex(structOperItems, MATRIX_1_2_ITEM, file);
            si.m13 = itemIndex(structOperItems, MATRIX_1_3_ITEM, file);
            
            si.m21 = itemIndex(structOperItems, MATRIX_2_1_ITEM, file);
            si.m22 = itemIndex(structOperItems, MATRIX_2_2_ITEM, file);
            si.m23 = itemIndex(structOperItems, MATRIX_2_3_ITEM, file);
            
            si.m31 = itemIndex(structOperItems, MATRIX_3_1_ITEM, file);
            si.m32 = itemIndex(structOperItems, MATRIX_3_2_ITEM, file);
            si.m33 = itemIndex(structOperItems, MATRIX_3_3_ITEM, file);
            
            si.v1 = itemIndex(structOperItems, VECTOR_1_ITEM, file);
            si.v2 = itemIndex(structOperItems, VECTOR_2_ITEM, file);
            si.v3 = itemIndex(structOperItems, VECTOR_3_ITEM, file);
            
            List<Symmetry> symmetries = new ArrayList<>();
            
            LineBuffer lb = new LineBuffer(tableRows.get(PDBX_STRUCT_OPER_LIST));
            while (lb.hasNext()) {
                Symmetry s = parseSymmetry(lb, si, structOperItems.size());
                if (s != null) {
                    symmetries.add(s);
                }
            }
            
            if (!symmetries.isEmpty()) {
                structures.values().forEach(s -> {
                    // add structure's copy of symmetries (Symmetry is immutable)
                    s.setSymmetries(new ArrayList<>(symmetries));
                });
            }
        }
        
        // add atom positions to structures
        structures.forEach((modelId, s) -> {
            // add structure's copy of symmetries (symmetries are immutable)
            s.addSnapshot(atomPositions.get(modelId));
        });
        
        // TODO remove, see method JavaDoc
        processAtomAlternateLocations(structures.values());
        
        return new ArrayList<>(structures.values());
    }

    /**
     * Splits raw mmCIF lines into the categories of interest, collecting for each
     * {@code loop_} category its item (column) names and data rows.
     * <p>
     * Categories in {@code keyValueCategories} are also accepted in single-row
     * key-value form (no {@code loop_}; each item and its value on the same line):
     * the item names are collected as columns and the values materialised into a
     * single data row, so downstream column-by-name lookup works as for loop form.
     * Other non-loop categories are skipped (their values may be quoted multi-token
     * strings the whitespace row model cannot represent). The {@code loop_} marker
     * is consumed even for skipped categories, so a key-value category that follows
     * an unrecognised {@code loop_} category is not mistaken for a loop (see 5VYC).
     */
    static ParsedTables parseTables(BufferedReader br, Set<String> categories,
            Set<String> keyValueCategories) throws IOException {
        Set<String> loopGroups = new HashSet<>();
        Map<String, List<String>> tableItems = new HashMap<>();
        Map<String, List<String>> tableRows = new HashMap<>();
        // values of key-value (single-row) categories, in column order
        Map<String, List<String>> keyValueValues = new HashMap<>();

        String line;
        boolean loop = false;
        String group = null;
        while ((line = br.readLine()) != null) {
            line = line.trim();

            if (line.startsWith("loop_")) {
                loop = true; // indicate that following group is contained as loop
            } else if (line.startsWith("_")) { // start of a category item
                // skip '_' letter
                line = line.substring(1);

                int period = line.indexOf('.');
                group = line.substring(0, period);
                if (!categories.contains(group)) {
                    // skip unknown categories, but consume the loop_ marker so it
                    // does not leak into the next (possibly non-loop) category
                    loop = false;
                    continue;
                }

                if (loop) {
                    loopGroups.add(group);
                    loop = false;
                }

                if (loopGroups.contains(group)) {
                    // loop form: the remainder is the bare column name
                    tableItems.computeIfAbsent(group, k -> new ArrayList<>())
                            .add(line.substring(period + 1));
                } else if (keyValueCategories.contains(group)) {
                    // single-row key-value form: "item   value" on this line
                    String[] kv = line.substring(period + 1).split("\\s+", 2);
                    if (kv.length < 2) {
                        continue; // item without a value; skip defensively
                    }
                    tableItems.computeIfAbsent(group, k -> new ArrayList<>())
                            .add(kv[0]);
                    keyValueValues.computeIfAbsent(group, k -> new ArrayList<>())
                            .add(kv[1].trim());
                }
                // else: non-loop, non-eligible category (e.g. symmetry) -> skip
            } else if (!line.startsWith("#")) {
                if (group != null && loopGroups.contains(group)) {
                    // add data row (key-value categories have no separate data lines)
                    tableRows.computeIfAbsent(group, k -> new ArrayList<>())
                            .add(line);
                }
            }
        }

        // materialise the single data row of each key-value category
        keyValueValues.forEach((g, values) ->
                tableRows.put(g, new ArrayList<>(
                        Collections.singletonList(String.join(" ", values)))));

        return new ParsedTables(loopGroups, tableItems, tableRows);
    }

    /** Result of {@link #parseTables}: collected loop categories with their items and rows. */
    static final class ParsedTables {
        final Set<String> loopGroups;
        final Map<String, List<String>> tableItems;
        final Map<String, List<String>> tableRows;

        ParsedTables(Set<String> loopGroups,
                Map<String, List<String>> tableItems,
                Map<String, List<String>> tableRows) {
            this.loopGroups = loopGroups;
            this.tableItems = tableItems;
            this.tableRows = tableRows;
        }
    }

    private int itemIndex(List<String> items, String name, File file) throws StructureLoaderException {
        return itemIndex(items, name, file, true);
    }
    
    private int itemIndex(List<String> items, String name, File file, boolean throwing) throws StructureLoaderException {
        int index = items.indexOf(name);
        if (throwing && index < 0) {
            throw new StructureLoaderException("Atom item " + name + " not found in data " + file);
        }
        return index;
    }
    
    private void parseAtomRow(String line, AtomSiteIndices asi,
            Map<ModelId, Map<String, List<Atom>>> atoms,
            Map<ModelId, List<Vector3f>> atomPositions) {
        // EXAMPLE:
        // 0      1    2 3   4 5   6 7 8   9 10      11       12      13   14    15 16 17 18 19 20 21    22  23 24
        // ATOM   1    N N   . ARG A 1 4   ? -11.793 -84.257  -30.018 1.00 54.73  ?  ?  ?  ?  ?  ?  4    ARG A  N   1 
        // ATOM   2    C CA  . ARG A 1 4   ? -10.699 -84.146  -31.040 1.00 56.69  ?  ?  ?  ?  ?  ?  4    ARG A  CA  1 
        // ATOM   3    C C   . ARG A 1 4   ? -11.253 -84.387  -32.465 1.00 58.89  ?  ?  ?  ?  ?  ?  4    ARG A  C   1

        String[] parts = line.split("\\s+");

        String asymId = parts[asi.authAsymId];
        if (notAvailableOrMissing(asymId)) {
            // author value is missing, fall back to PDB value
            asymId = parts[asi.labelAsymId];
        }
        
        if (notAvailableOrMissing(asymId)) {
            // chain is missing, skip
            log.warn("None of " + AUTH_ASYM_ID_ITEM + ", " + LABEL_ASYM_ID_ITEM + " are present in data " + line + ". Skipping");
            return;
        }
        
        // prefer PDB sequence number since there can be collision in author sequence numbers, see 1MHY
        String seqId = parts[asi.labelSeqId];
        if (notAvailableOrMissing(seqId)) {
            // PDB value is missing, fall back to author's value
            seqId = parts[asi.authSeqId];
        }
        
        if (notAvailableOrMissing(seqId)) {
            // residue is missing, skip
            log.warn("None of " + LABEL_SEQ_ID_ITEM + ", " + AUTH_SEQ_ID_ITEM + " are present in data " + line + ". Skipping");
            return;
        }

        String residueSequenceIdef = asymId + ":" + seqId;

        Atom atom = new Atom();
        atom.setSerialNumber(Integer.parseInt(parts[asi.id]));
        
        // atom data is extracted
        String atomName = parts[asi.authAtomId];
        if (notAvailableOrMissing(atomName)) {
            atomName = parts[asi.labelAtomId];
        }
        atom.setName(atomName);
        
        // atom element
        String atomElement = parts[asi.typeSymbol];
        if (atomElement.length() == 2) {
            // if atom element consists of two characters, the second one is converted to lower case
            atomElement = String.format("%c%c",
                    atomElement.charAt(0), Character.toLowerCase(atomElement.charAt(1)));
        }
        
        AtomType type = Chemistry.getAtomType(atomElement);
        if (type != null) {
            atom.setElement((byte) type.getAtomicNumber());
        } else {
            log.warn("Unknown atom element type in data for atom " + line + ". Skipping");
            return;
        }
        
        // set alternate location
        String altId = parts[asi.labelAltId];
        if (present(altId)) {
            atom.setAlternateLocation(altId.charAt(0));
        }
        
        // set occupancy
        if (asi.occupancy >= 0 && present(parts[asi.occupancy])) {
            atom.setOccupancy(Float.parseFloat(parts[asi.occupancy]));
        } else {
            // TODO set occupancy to 1.0 as default in Atom and remove here
            atom.setOccupancy(1f);
        }
        
        if (asi.bFactor >= 0 && present(parts[asi.bFactor])) {
            atom.setTemperatureFactor(Float.parseFloat(parts[asi.bFactor]));
        }
        
        // TODO move to structure post-processing in version 3.0
        if (atom.getElement() == Chemistry.getAtomType("C").getAtomicNumber()) {
            atom.setAlphaCarbon(atom.getName().contains("CA"));
        }
        
        // get PDB model number if present
        ModelId modelId = DEFAULT_MODEL_ID;
        if (asi.pdbModelNum >= 0 && present(parts[asi.pdbModelNum])) {
            modelId = ModelId.of(Integer.parseInt(parts[asi.pdbModelNum]));
        }
        
        Vector3f position = new Vector3f(
                Float.parseFloat(parts[asi.x]),
                Float.parseFloat(parts[asi.y]),
                Float.parseFloat(parts[asi.z]));

        atomPositions.computeIfAbsent(modelId, k -> new ArrayList<>())
                .add(position);
        
        atoms.computeIfAbsent(modelId, k -> new HashMap<>())
                .computeIfAbsent(residueSequenceIdef, k -> new ArrayList<>())
                .add(atom);
    }
    
    private Residue parseResidueRow(String line, ResidueIndices ri) {
        // EXAMPLE:
        // A 1 1   ILE 1   15  15  ILE ILE A . n 
        // A 1 2   GLY 2   16  16  GLY GLY A . n 
        // A 1 3   THR 3   17  17  THR THR A . n

        String[] parts = line.split("\\s+");

        String seqNum = parts[ri.pdbSeqNum];        
        if (notAvailableOrMissing(seqNum)) {
            // sequence number is missing, skip
            log.warn(PDB_SEQ_NUM_ITEM + " is not present in data " + line + ". Skipping");
            return null;
        }

        Residue r = new Residue();
        r.setSequenceNumber(Integer.parseInt(seqNum));
        r.setSequenceIdef(parts[ri.pdbStrandId] + ":" + seqNum);
        r.setIdentifier(parts[ri.mon]);
        
        String insertionCode = parts[ri.pdbInsCode];
        if (present(insertionCode)) {
            r.setInsertionCode(insertionCode.charAt(0));
        }

        // create temporary chain
        Chain ch = new Chain();
        ch.setIdentifier(parts[ri.pdbStrandId]);
        
        r.setChain(ch);

        return r;
    }
    
    private Symmetry parseSymmetry(LineBuffer lb, SymmetryIndices si, int columnCount) {
        List<String> values = new ArrayList<>();
        do {
            // split to values, consider strings 'abc def' or "abc def"
            String line = lb.getLine();
            String parts[] = line.split("(?<=['\"])\\s+|\\s+(?=['\"])");
            
            Arrays.stream(parts)
                    .flatMap(p -> {
                        if (p.startsWith("\"") || p.startsWith("'")) {
                            p = p.replace("\"", "").replace("'", ""); // remove quotes
                            return Stream.of(p);
                        } else {
                            return Arrays.stream(p.split("\\s+")); // split non-qouted values
                        }
                    })
                    .forEach(values::add);
        } while (values.size() < columnCount);
        
        String type = values.get(si.type);
        if (!identityOrSymmetryOperation(type)) {
            // parse only identity and symmetry operations
            return null;
        }
        
        String id = values.get(si.id);
        
        float m11 = Float.parseFloat(values.get(si.m11));
        float m12 = Float.parseFloat(values.get(si.m12));
        float m13 = Float.parseFloat(values.get(si.m13));
        
        float m21 = Float.parseFloat(values.get(si.m21));
        float m22 = Float.parseFloat(values.get(si.m22));
        float m23 = Float.parseFloat(values.get(si.m23));
        
        float m31 = Float.parseFloat(values.get(si.m31));
        float m32 = Float.parseFloat(values.get(si.m32));
        float m33 = Float.parseFloat(values.get(si.m33));
        
        float v1 = Float.parseFloat(values.get(si.v1));
        float v2 = Float.parseFloat(values.get(si.v2));
        float v3 = Float.parseFloat(values.get(si.v3));
        
        Matrix4f m = new Matrix4f(
                m11, m12, m13, v1,
                m21, m22, m23, v2,
                m31, m32, m33, v3,
                0f, 0f, 0f, 0f);
        
        return new Symmetry(id, m);
    }
    
    public static boolean identityOrSymmetryOperation(String type) {
        return IDENTITY_OPERATION_TYPE.equals(type)
                || type.contains(SYMMETRY_OPERATION_TYPE);
    }
    
    private boolean present(String value) {
        return notAvailableOrMissing(value) == false;
    }
    
    private boolean notAvailableOrMissing(String value) {
        char first = value.charAt(0);
        return first == '.' || first == '?';
    }
    
    private static class LineBuffer {
        
        private List<String> lines;
        private int index = 0;

        public LineBuffer(List<String> lines) {
            this.lines = lines;
        }
        
        public boolean hasNext() {
            return index < lines.size();
        }
        
        public String getLine() {
            return lines.get(index++);
        }
    }
    
    private static class AtomSiteIndices {
        
        int id;
        int typeSymbol;
        
        int labelAltId;
        int labelAtomId;
        int labelAsymId;
        int labelSeqId;
        
        int authAtomId;
        int authAsymId;
        int authSeqId;
        
        int x;
        int y;
        int z;
        
        int occupancy;
        int bFactor;
        int pdbModelNum;
    }
    
    private static class ResidueIndices {
        
        int mon;
        int authSeqNum;
        int pdbSeqNum;
        int pdbStrandId;
        int pdbInsCode; 
        
    }
    
    private static class SymmetryIndices {
        
        int id;
        int type;
        
        int m11;
        int m12;
        int m13;
        int m21;
        int m22;
        int m23;
        int m31;
        int m32;
        int m33;
        
        int v1;
        int v2;
        int v3;
        
    }
    
}
