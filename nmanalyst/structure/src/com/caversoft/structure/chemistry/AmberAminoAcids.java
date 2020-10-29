package com.caversoft.structure.chemistry;

import com.caversoft.core.utilities.resources.ResourceUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.primary.Atom;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import one.util.streamex.EntryStream;
import one.util.streamex.StreamEx;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Class representing AmberTools15 amino acid library ({@code amino12.lib},
 * {@code aminoct12.lib}, {@code aminont12.lib}).
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = AmberAminoAcids.class)
public class AmberAminoAcids {
    
    private Log log = new Log(AmberAminoAcids.class);
    
    private static final String AMINO12 = "/resources/chemistry/amber/amino12.lib";
    private static final String AMINOCT12 = "/resources/chemistry/amber/aminoct12.lib";
    private static final String AMINONT12 = "/resources/chemistry/amber/aminont12.lib";
    
    private static final Pattern ATOMS_PATTERN = Pattern.compile("!entry\\.(?<aa>[A-Z]+)\\.unit\\.atoms\\s");
    private static final Pattern ATOMSPERTINFO_PATTERN = Pattern.compile("!entry\\.[A-Z]+\\.unit\\.atomspertinfo\\s");
    private static final Pattern CONNECTIVITY_PATTERN = Pattern.compile("!entry\\.(?<aa>[A-Z]+)\\.unit\\.connectivity\\s");
    private static final Pattern HIERARCHY_PATTERN = Pattern.compile("!entry\\.[A-Z]+\\.unit\\.hierarchy\\s");
    
    private static final int NAME_INDEX = 0;
    private static final int CHARGE_INDEX = 7;
    
    /**
     * Atoms.
     */
    private Map<ResidueType, Map<String, Set<String>>> atoms;
    /**
     * C-term atoms.
     */
    private Map<ResidueType, Map<String, Set<String>>> ctAtoms;
    /**
     * N-term atoms.
     */
    private Map<ResidueType, Map<String, Set<String>>> ntAtoms;
    /**
     * Charges.
     */
    private Map<ResidueType, Map<String, Float>> charges;
    /**
     * C-term charges.
     */
    private Map<ResidueType, Map<String, Float>> ctCharges;
    /**
     * N-term charges.
     */
    private Map<ResidueType, Map<String, Float>> ntCharges;
    /**
     * Minimum Amber atom charge - statistics.
     */
    private float minCharge = 0f;
    /**
     * Maximum Amber atom charge - statistics.
     */
    private float maxCharge = 0f;
    
    /**
     * Returns default instance (singleton) of {@code AmberAminoAcids} service.
     * 
     * @return default {@code AmberAminoAcids} instance
     */
    public static AmberAminoAcids getDefault() {
        return Lookup.getDefault().lookup(AmberAminoAcids.class);
    }
    
    public AmberAminoAcids() {
        // load Amber libraries (amino12.lib, aminoct12.lib, amninont12.lib)
        Library amino12 = loadLibrary(AMINO12);
        Library aminoct12 = loadLibrary(AMINOCT12);
        Library aminont12 = loadLibrary(AMINONT12);
        
        // extract residue structures
        atoms = getAtoms(amino12, 0);
        ctAtoms = getAtoms(aminoct12, 1);
        ntAtoms = getAtoms(aminont12, 1);
        
        // extract charges
        charges = getCharges(amino12, 0);
        ctCharges = getCharges(aminoct12, 1);
        ntCharges = getCharges(aminont12, 1);
        
        // treat HIS as HIE, see HydrogenComputation
        mapHistidine(atoms);
        mapHistidine(ctAtoms);
        mapHistidine(ntAtoms);
        mapHistidine(charges);
        mapHistidine(ctCharges);
        mapHistidine(ntCharges);
        
        // treat CD in ILE as CD1
        Map<String, Float> ileCharges = charges.get(Chemistry.getResidueType("ILE"));
        ileCharges.put("CD", ileCharges.get("CD1"));
        
        // treat O1, O2 in C-term residues as O, OXT
        ctCharges.values().stream()
                .forEach(aa -> {
                    aa.put("O1", aa.get("O"));
                    aa.put("O2", aa.get("OXT"));
                });
        
        // compute statistics
        minCharge = (float) charges.values().stream()
                .mapToDouble(rc -> Collections.min(rc.values()))
                .min().getAsDouble();
        maxCharge = (float) charges.values().stream()
                .mapToDouble(rc -> Collections.max(rc.values()))
                .max().getAsDouble();
    }
    
    private Library loadLibrary(String resource) {
        try {
            return parseLibrary(resource);
        } catch (IOException ex) {
            log.error("Failed to load AmberTools15 atomic acid library", ex);
            return Library.EMPTY;
        }
    }
    
    private Map<ResidueType, Map<String, Float>> getCharges(Library library, int prefix) {
        return EntryStream.of(library.charges)
                .mapKeys(aa -> Chemistry.getResidueType(aa.substring(prefix)))
                .filterKeys(k -> k != null)
                .toMap();
    }
    
    private Map<ResidueType, Map<String, Set<String>>> getAtoms(Library library, int prefix) {
        return EntryStream.of(library.atoms)
                .mapKeys(aa -> Chemistry.getResidueType(aa.substring(prefix)))
                .filterKeys(k -> k != null)
                .toMap();
    }
    
    private <T> void mapHistidine(Map<ResidueType, T> values) {
        T hieValues = values.get(Chemistry.getResidueType("HIE"));
        values.put(Chemistry.getResidueType("HIS"), hieValues);
    }
    
    public Map<String, Set<String>> getAtoms(ResidueType residueType) {
        return atoms.getOrDefault(residueType, Collections.emptyMap());
    }
    
    public Map<String, Set<String>> getCTermAtoms(ResidueType residueType) {
        return ctAtoms.getOrDefault(residueType, Collections.emptyMap());
    }
    
    public Map<String, Set<String>> getNTermAtoms(ResidueType residueType) {
        return ntAtoms.getOrDefault(residueType, Collections.emptyMap());
    }
    
    /**
     * Returns a partial charge for {@code atom}.
     * 
     * @param atom atom
     * 
     * @return {@code atom}'s partial charge, or {@code null} if the atom could
     *   not be found in the Amber amino acids library
     */
    public Float getCharge(Atom atom) {
        ResidueType rt = atom.getResidue().getType();
        String name = trimHydrogenName(atom.getName());
        
        return charges.getOrDefault(rt, Collections.emptyMap())
                .get(name);
    }
    
    /**
     * Returns a partial charge for {@code atom} in C-term residue.
     * 
     * @param atom atom
     * 
     * @return {@code atom}'s partial charge, or {@code null} if the atom could
     *   not be found in the Amber amino acids library
     */
    public Float getCTermCharge(Atom atom) {
        ResidueType rt = atom.getResidue().getType();
        String name = trimHydrogenName(atom.getName());
        
        return ctCharges.getOrDefault(rt, Collections.emptyMap())
                .get(name);
    }
    
    /**
     * Returns a partial charge for {@code atom} in N-term residue.
     * 
     * @param atom atom
     * 
     * @return {@code atom}'s partial charge, or {@code null} if the atom could
     *   not be found in the Amber amino acids library
     */
    public Float getNTermCharge(Atom atom) {
        ResidueType rt = atom.getResidue().getType();
        String name = trimHydrogenName(atom.getName());
        
        return ntCharges.getOrDefault(rt, Collections.emptyMap())
                .get(name);
    }

    public float getMinCharge() {
        return minCharge;
    }

    public float getMaxCharge() {
        return maxCharge;
    }
    
    private static String trimHydrogenName(String name) {
        int last = name.length() - 1;
        if (name.charAt(0) == 'H' && Character.isDigit(name.charAt(last))) {
            name = name.substring(0, last);
        }
        return name;
    }
    
    private static Library parseLibrary(String resource) throws IOException {
        Map<String, Map<String, Float>> charges = new HashMap<>();
        Map<String, Map<String, Set<String>>> atoms = new HashMap<>();
        
        InputStream is = ResourceUtils.getModuleResourceAsStream(AmberAminoAcids.class, resource);
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
            String aa = null;
            List<String> atomNames = new ArrayList<>();
            Map<String, Float> atomCharges = null;
            Map<Integer, Set<Integer>> atomConnectivity = null;
            
            String line = br.readLine();
            while (line != null) {
                // check atom records end
                Matcher end = ATOMSPERTINFO_PATTERN.matcher(line);
                if (end.find()) {
                    charges.put(aa, atomCharges);
                    atomCharges = null;
                }
                // check connectivity records end
                end = HIERARCHY_PATTERN.matcher(line);
                if (end.find()) {
                    // map atom indices to names
                    Map<String, Set<String>> atomBonds = EntryStream.of(atomConnectivity)
                            .mapKeys(ai -> atomNames.get(ai - 1))
                            .mapValues(ajs -> StreamEx.of(ajs).map(aj -> atomNames.get(aj - 1)).toSet())
                            .toMap();
                    atoms.put(aa, atomBonds);
                    atomConnectivity = null;
                }
                if (atomCharges != null) {
                    // read atom record
                    String[] parts = line.trim().split("\\s+");
                    String atom = parts[0].substring(1, parts[NAME_INDEX].length() - 1);
                    
                    atomNames.add(atom);
                    
                    // if atom is H trim last name digit if present as it is not important w.r.t. charge
                    atom = trimHydrogenName(atom);
                    
                    atomCharges.put(atom, Float.parseFloat(parts[CHARGE_INDEX]));
                } else if (atomConnectivity != null) {
                    // read connectivity record
                    String[] parts = line.trim().split("\\s+");
                    int ai = Integer.parseInt(parts[0]);
                    int aj = Integer.parseInt(parts[1]);
                    
                    atomConnectivity.computeIfAbsent(ai, k -> new HashSet<>()).add(aj);
                    atomConnectivity.computeIfAbsent(aj, k -> new HashSet<>()).add(ai);
                } else {
                    // check atom records begining
                    Matcher begin = ATOMS_PATTERN.matcher(line);
                    if (begin.find()) {
                        aa = begin.group("aa");
                        atomNames.clear();
                        atomCharges = new HashMap<>();
                    }
                    // check connectivity recods beggining
                    begin = CONNECTIVITY_PATTERN.matcher(line);
                    if (begin.find()) {
                        aa = begin.group("aa");
                        atomConnectivity = new HashMap<>();
                    }
                }
                line = br.readLine();
            }
        }
        
        return new Library(charges, atoms);
    }
    
    private static class Library {

        static final Library EMPTY
                = new Library(Collections.emptyMap(), Collections.emptyMap());
        
        Map<String, Map<String, Float>> charges;
        Map<String, Map<String, Set<String>>> atoms;

        public Library(Map<String, Map<String, Float>> charges, Map<String, Map<String, Set<String>>> atoms) {
            this.charges = charges;
            this.atoms = atoms;
        }
        
    }
    
}
