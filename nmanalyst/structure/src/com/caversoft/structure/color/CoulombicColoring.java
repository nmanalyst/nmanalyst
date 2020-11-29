package com.caversoft.structure.color;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.core.math.utilities.MathUtilities;
import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.algorithm.HydrogenComputation;
import com.caversoft.structure.chemistry.AmberAminoAcids;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.FastAtomPositions;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import cz.visitlab.core.assertion.Assert;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import javax.vecmath.Vector3f;
import one.util.streamex.EntryStream;
import one.util.streamex.StreamEx;

/**
 * A common class supporting coloring by Coulombic (estimated) electrostatic
 * potential.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class CoulombicColoring {
    
    /**
     * Log.
     */
    private static Log log = new Log(CoulombicColoring.class);
    
    /**
     * Coloring strategy name (presented in GUI).
     */
    public static final String NAME = "Electrostatic potential";
    
    /**
     * Negative color ID.
     */
    public static final int NEGATIVE_COLOR_ID = 1;
    /**
     * Neutral color ID.
     */
    public static final int NEUTRAL_COLOR_ID = 2;
    /**
     * Positive color ID.
     */
    public static final int POSITIVE_COLOR_ID = 3;
    
    /**
     * Color elements.
     */
    public static final Map<Integer, String> ELEMENTS;
    
    /**
     * Unit.
     */
    public static final String UNIT = "kT/e";
    
    private static final float PI = (float) Math.PI;
    private static final float ANGSTROM = 1e-10f;
    private static final float ELEMENTARY_CHARGE = 1.60217662e-19f;
    private static final float VACUUM_PERMITTIVITY = 8.8541878176e-12f;
    private static final float KT_TO_VOLT = 0.0257f;
    private static final float KCAL_OVER_MOL_E_TO_KT_OVER_E = 1.688f;
    
    /*
     * http://autodock.scripps.edu/resources/science/coulombs_law
     * http://plato.cgl.ucsf.edu/trac/chimera/browser/trunk/libs/_esp/esp.cpp
     */
    private static final float K =
            (ELEMENTARY_CHARGE / (4f * PI * VACUUM_PERMITTIVITY * ANGSTROM)) / KT_TO_VOLT;
    
    // TODO expose constants in settings
    public static final float DIELECTRIC = 4f;
    public static final float RANGE = 10f;
    public static final float SURFACE_DISTANCE = 1.4f;
    
    /**
     * Protonated structures cache.
     */
    private static LoadingCache<Structure, Structure> protonatedCache
            = CacheBuilder.newBuilder()
                .weakValues()
                .build(CacheLoader.from(CoulombicColoring::copyAddHydrogens));
    
    static {
        ELEMENTS = Collections.unmodifiableMap(new HashMap<Integer, String>() {
            {
                put(NEGATIVE_COLOR_ID, "Negative");
                put(NEUTRAL_COLOR_ID, "Neutral");
                put(POSITIVE_COLOR_ID, "Positive");
            }
        });
    }
    
    /**
     * Computes Coulombic color for one {@code position}. Use {@link #getColors}
     * for more positions since it uses batch approach which is more efficient.
     * 
     * @param position position
     * @param structure structure
     * @param range range
     * @param colorProfile color profile
     * 
     * @return color according to Coulombic charge at {@code position}
     */
//    public static Color getColor(Vector3f position, Structure structure, float range, ColorProfile colorProfile) {
//        return getColors(
//                    Collections.singletonList(position),
//                    null,
//                    0f,
//                    structure,
//                    range,
//                    colorProfile)
//                .get(0);
//    }
    
    /**
     * Computes Coulombic colors for {@code positions}. This method uses batch
     * approach which is more efficient then subsequent calls to
     * {@link #getColor}.
     * 
     * @param positions positions
     * @param normals normals or {@code null} (optional)
     * @param surfaceDist surface distance
     * @param structure structure
     * 
     * @return colors according to Coulombic charge at {@code positions}
     */
    public static float[] getCharges(List<Vector3f> positions, List<Vector3f> normals,
            float surfaceDist, Structure structure) {
        
        Structure protonated = getProtonated(structure);
        
        Set<Residue> cTerms = StructureHelper.findCTermResidues(protonated);
        Set<Residue> nTerms = StructureHelper.findNTermResidues(protonated);
        
        // get atoms of amino acids with known charge
        Map<Atom, Float> atomCharges = StreamEx.of(protonated.getAtoms())
                .filter(a -> a.getResidue().isAminoAcid())
                .mapToEntry(a -> getCharge(a, cTerms, nTerms))
                .filterKeyValue(CoulombicColoring::hasCharge)
                .toMap();
        
        return getCharges(positions, normals, surfaceDist, atomCharges);
    }
    
    /**
     * Computes Coulombic colors for {@code positions}. This method uses batch
     * approach which is more efficient then subsequent calls to
     * {@link #getColor}.
     * 
     * @param positions positions
     * @param normals normals or {@code null} (optional)
     * @param surfaceDist surface distance
     * @param atoms atoms
     * 
     * @return colors according to Coulombic charge at {@code positions}
     */
    public static float[] getCharges(List<Vector3f> positions, List<Vector3f> normals,
            float surfaceDist, Collection<Atom> atoms) {
        
        Assert.nonEmpty(atoms, "atoms cannot be empty");
        
        Structure structure = atoms.stream().findAny().get().getStructure();
        Structure protonated = getProtonated(structure);
        
        Set<Residue> cTerms = StructureHelper.findCTermResidues(protonated);
        Set<Residue> nTerms = StructureHelper.findNTermResidues(protonated);
        
        // get atoms of amino acids with known charge
        Set<Atom> included = new HashSet<>(atoms);
        
        // get atoms of amino acids with known charge
        Map<Atom, Float> atomCharges = StreamEx.of(protonated.getAtoms())
                .filter(a -> a.getResidue().isAminoAcid())
                .filter(a -> {
                    if (a.isHydrogen()) {
                        // there has to be other, heavy, atom
                        Optional<Bond> b = a.getBonds().stream().findAny();
                        if (b.isPresent()) {
                            return included.contains(b.get().getOtherAtom(a));
                        }
                        // AJ: there might be missing atoms in residues
                        // see missing N in ILE 1 in md_long
                        return false;
                    }
                    return included.contains(a);
                })
                .mapToEntry(a -> getCharge(a, cTerms, nTerms))
                .filterKeyValue(CoulombicColoring::hasCharge)
                .toMap();
        
        return getCharges(positions, normals, surfaceDist, atomCharges);
    }
    
    private static boolean hasCharge(Atom atom, Float charge) {
        if (charge == null) {
            log.warn("Charge not determined for atom " + atom);
            return false;
        }
        return true;
    }
    
    private static Float getCharge(Atom atom, Set<Residue> cTerms, Set<Residue> nTerms) {
        AmberAminoAcids aaa = AmberAminoAcids.getDefault();
        
        Residue r = atom.getResidue();
        if (cTerms.contains(r)) {
            return aaa.getCTermCharge(atom);
        } else if (nTerms.contains(r)) {
            return aaa.getNTermCharge(atom);
        } else {
            return aaa.getCharge(atom);
        }
    }
    
    private static Structure getProtonated(Structure structure) {
        // copy structure and add hydrogens if not present
        boolean protonated = structure.getResidues().stream()
                .filter(r -> r.isAminoAcid())
                .allMatch(r -> r.getAtoms().stream().anyMatch(Atom::isHydrogen));
        if (!protonated) {
            // get protonated structure from cache, protonate if necessary
            return protonatedCache.getUnchecked(structure);
        }
        return structure;
    }
    
    private static float[] getCharges(List<Vector3f> positions, List<Vector3f> normals,
            float surfaceDist, Map<Atom, Float> atomsWithCharges) {
        
        Atom[] atoms = EntryStream.of(atomsWithCharges)
                .keys()
                .toArray(Atom.class);
        
        float[] atomCharges = EntryStream.of(atomsWithCharges)
                .values()
                .mapToDouble(c -> c)
                .toFloatArray();
        
        // copy array
        List<Vector3f> points = new ArrayList<>(positions);
        
        if (normals != null) {
            // move point outwards from surface, compute at probe center
            for (int i = 0; i < positions.size(); i++) {
                Vector3f p = new Vector3f(positions.get(i));
                Vector3f n = normals.get(i);
                p.x += surfaceDist * n.x;
                p.y += surfaceDist * n.y;
                p.z += surfaceDist * n.z;
                points.set(i, p);
            }
        }
        
        float[] charges = new float[points.size()];
        
        List<Vector3f> currentPositions = atoms[0].getStructure().getCurrentAtomPositions();
        Vector3f[] atomPositions = StreamEx.of(atoms)
                .map(a -> currentPositions.get(a.getId()))
                .toArray(Vector3f.class);
        
        for (int i = 0; i < points.size(); i++) {
            // cancellation support
            if (Thread.interrupted()) {
                // TODO might be better to throw something like CancellationExeption
                Arrays.fill(charges, 0f);
                return charges;
            }
            
            Vector3f p = points.get(i);
            float charge = 0f;
            
            for (int j = 0; j < atoms.length; j++) {
                float ac = atomCharges[j];
                Vector3f ap = atomPositions[j];
                
                float dSq = (p.x - ap.x) * (p.x - ap.x)
                        + (p.y - ap.y) * (p.y - ap.y)
                        + (p.z - ap.z) * (p.z - ap.z);
                if (dSq < 1f) {
                    dSq = 1f;
                }
                
                charge += ac / dSq;
            }
            
            charges[i] = K * charge / DIELECTRIC;
        }
        
        return charges;
    }
    
    private static Structure copyAddHydrogens(Structure structure) {
        Structure s = new Structure();
        
        Set<Residue> residues = new TreeSet<>();
        Set<Atom> atoms = new TreeSet<>();
        
        // copy primary structure
        for (Chain ch : structure.getChains()) {
            Chain chain = Chain.newInstance(ch, s);
            // copy bonds
            ch.getBonds().stream().map(b -> {
                // translate bond from structure to s
                Bond bond = new Bond(
                        chain.getAtom(b.getFirstAtom().getSerialNumber()),
                        chain.getAtom(b.getSecondAtom().getSerialNumber()));
                bond.setArity(b.getArity());
                bond.setPredefined(b.isPredefined());
                return bond;
            }).forEach(chain::addBond);
            // add chain to copy
            s.addChain(chain);
            // better keep structure's ordering by IDs
            residues.addAll(chain.getResidues());
            atoms.addAll(chain.getAtoms());
        }
        
        residues.forEach(s::addResidue);
        atoms.forEach(s::addAtom);
        
        // copy atom positions
        FastAtomPositions ap = new FastAtomPositions();
        ap.addSnapshot(structure.getCurrentAtomPositions());
        
        s.setAtomPositions(ap);
        
        // get last atom ID before adding hydrogens
        int lastAtomId = s.getAtom(s.getAtomCount() - 1).getId();
        
        // add hydrogens only to non-protonated residues
        HydrogenComputation hc = new HydrogenComputation();
        hc.addHydrogensToStructure(s);
        
        if (hc.getAddedAtoms().get(0).getId() == 0) {
            // update id-s of added hydrogens since they were generated starting from id = 0
            hc.getAddedAtoms()
                    .forEach(a -> a.setId(lastAtomId + a.getId() + 1));
        }
        
        return s;
    }
    
    /**
     * Maps {@code charge} to color using currently selected color scheme.
     * 
     * @param charge charge
     * @param range range
     * @param colorProfile color profile
     * 
     * @return color
     */
    public static Color getColor(float charge, float range, ColorProfile colorProfile) {
        charge = MathUtilities.clamp(charge, -range, range);
        
        // get min/zero/max colors;
        Color positive = colorProfile.getColor(POSITIVE_COLOR_ID);
        Color neutral = colorProfile.getColor(NEUTRAL_COLOR_ID);
        Color negative = colorProfile.getColor(NEGATIVE_COLOR_ID);

        // interpolate
        float t, r, g, b;
        if (charge >= 0f) {
            t = charge / range;
            r = (1 - t) * neutral.getR() + t * positive.getR();
            g = (1 - t) * neutral.getG() + t * positive.getG();
            b = (1 - t) * neutral.getB() + t * positive.getB();
        } else {
            t = charge / -range;
            r = (1 - t) * neutral.getR() + t * negative.getR();
            g = (1 - t) * neutral.getG() + t * negative.getG();
            b = (1 - t) * neutral.getB() + t * negative.getB();
        }

        return new Color(r, g, b);
    }
    
    /**
     * Computes automatic display range for {@code charges}.
     * <p>
     * The range is implemented as:
     * <pre>
     * range = Math.max(-min, max)
     * </pre>
     * 
     * @param charges
     * 
     * @return range
     */
    public static Range getRange(float[] charges) {
        Assert.nonEmpty(charges, "charges");
        
        // compute min, max, and standard deviation
        float min = charges[0];
        float max = charges[0];
        float stdDev = 0f;
        for (float ch : charges) {
            if (ch < min) {
                min = ch;
            } else if (ch > max) {
                max = ch;
            }
            stdDev += ch * ch; // (0 - ch)
        }
        stdDev = (float) Math.sqrt(stdDev / (charges.length - 1));
        
        return new Range(min, max, 2.5f * stdDev);
    }
    
    /**
     * Utility method for creating common <i>range + unit</i> color element
     * description.
     * 
     * @param elementId color element id, e.g., {@link #NEGATIVE_COLOR_ID}
     * @param range range
     * 
     * @return element description, e.g., {@code "10.0 Å"}
     */
    public static String getColorElementDescription(int elementId, float range) {
        return getColorElementDescription(elementId, range, null, null);
    }
    
    /**
     * Utility method for creating common <i>range + unit</i> color element
     * description.
     * 
     * @param elementId color element id, e.g., {@link #NEGATIVE_COLOR_ID}
     * @param range range
     * @param min min
     * @param max max
     * 
     * @return element description, e.g., {@code "10.0 Å"}
     */
    public static String getColorElementDescription(int elementId, float range, float min, float max) {
        return getColorElementDescription(elementId, range, (Float) min, (Float) max);
    }
    
    private static String getColorElementDescription(int elementId, float range, Float min, Float max) {
        switch (elementId) {
            case NEGATIVE_COLOR_ID:
                if (min != null) {
                    return String.format("%.1f (min. %.1f) %s", -range, min, UNIT);
                }
                return String.format("%.1f %s", -range, UNIT);
            case POSITIVE_COLOR_ID:
                if (max != null) {
                    return String.format("%.1f (max. %.1f) %s", range, max, UNIT);
                }
                return String.format("%.1f %s", range, UNIT);
            default:
                return "";
        }
    }
    
    /**
     * Utility method for creating common ambigious element description.
     * 
     * @param elementId color element id, e.g., {@link #NEGATIVE_COLOR_ID}
     * 
     * @return ambigious element description, i.e., {@code "N/A Å"}
     */
    public static String getColorElementAmbiguousDescription(int elementId) {
        if (elementId != NEUTRAL_COLOR_ID) {
            return "N/A " + UNIT;
        }
        return "";
    }
    
    public static class Range {
        
        private final float min;
        private final float max;
        private final float range;

        public Range(float min, float max, float range) {
            this.min = min;
            this.max = max;
            this.range = range;
        }

        public float getMin() {
            return min;
        }

        public float getMax() {
            return max;
        }

        public float getRange() {
            return range;
        }
        
    }
    
}
