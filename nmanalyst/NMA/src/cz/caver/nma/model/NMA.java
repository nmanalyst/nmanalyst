package cz.caver.nma.model;

import com.caversoft.log.Log;
import com.caversoft.log.SeverityLevel;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMAController;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Guest
 */
public class NMA extends DefaultDataItem_OLD implements Iterable<NMA>, Comparable<NMA> {

    /**
     * private number.
     */
    private int number;

    /**
     * Internal ID of mode
     */
    private final int internalId;

    /**
     * Tunnel name.
     */
    private String name;
    /**
     * NMA constructor
     *
     * @param id
     */
    private volatile List<Vector3f> modeArray;
    private final Map<Atom, Vector3f> modeAtomMap = new HashMap<>();
    private final Map<Integer, Vector3f> modeAtomIntegerMap = new HashMap<>();
    private Universe universe;
    private Boolean isVibrational = Boolean.FALSE;
    private List<Vector3f> vibrationalArray;
    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    private Map<Atom, Vector3f> vibrationalAtomMap;
    private Map<Integer, Vector3f> vibrationalAtomIntegerMap;
    private double temperature = 300.;
    private final NMAs nmas;

    private volatile boolean suppressSelectionEvents = false;

    private static final Log log = new Log(NMA.class);

    public NMA(int id, int number, NMAs nmas) throws IncompleteDataException {
        //super(NMAPropertyID.MODE);
        this.number = number;
        this.name = "Mode#" + (number + 1);
        this.modeArray = new ArrayList<>();
        this.internalId = id;
        this.universe = new Universe();
        this.vibrationalArray = new ArrayList<>();
        this.vibrationalAtomMap = new HashMap<>();
        this.nmas = nmas;
    }

    /**
     * Returns an public ID.
     */
    public int getNumber() {
        return number;
    }

    /**
     * Returns an public ID.
     */
    public int getInternalId() {
        return internalId;
    }

    /**
     * Returns a name of the tunnel.
     */
    public String getName() {
        return name;
    }

    public static NMA getModeByNameByStruct(Structure struct, String name) {
        for (NMA nma : NMAController.getNmaListByStruct(struct)) {
            if (nma.name.equals(name)) {
                return nma;
            }
        }
        return null;
    }

    /**
     * Sets new name for tunnel.
     *
     * @param name
     */
    public void setName(String name) {
        this.name = name;
    }

    public Map<Atom, Vector3f> getModeAtomMap() {
        return modeAtomMap;
    }

    public Map<Integer, Vector3f> getModeAtomIntegerMap() {
        return modeAtomIntegerMap;
    }

    public void initModeAtomMap(List<String> AaLetters) {
        for (String aaletters : AaLetters) {
            try {
                // Parse the residue information
                String[] parts = aaletters.split("\\.");
                if (parts.length < 2) {
                    log.warn("Invalid amino acid format: " + aaletters);
                    continue;
                }

                String chainStr = parts[0];
                String resSeqNb = aaletters.replaceAll("\\D+", "");
                String resLetters = parts[1].replaceAll("\\d", "").trim();

                // Get the correct structure for this mode file
                List<Structure> structList = nmaController.getActiveModeFileStructMap().entrySet().stream()
                        .filter(x -> x.getKey().getValue().equals(this.getNmas().getModesFile()))
                        .map(x -> x.getValue())
                        .collect(Collectors.toList());

                Residue res = null;

                // Try to find matching residue
                if (!structList.isEmpty() && structList.get(0) != null) {
                    Structure targetStruct = structList.get(0);

                    // Check if chain exists first
                    Chain chain = targetStruct.getChain(chainStr);
                    if (chain != null) {
                        // Now try to get the residue
                        res = chain.getResidue(resSeqNb);
                        if (res == null) {
                            log.debug("Residue not found: " + chainStr + "." + resSeqNb
                                    + " in structure " + targetStruct.getName());
                        }
                    } else {
                        log.debug("Chain not found: " + chainStr
                                + " in structure " + targetStruct.getName());
                    }
                } else {
                    // Fallback to this structure if no match in activeModeFileStructMap
                    Structure selfStruct = this.getStructure();
                    if (selfStruct != null) {
                        Chain chain = selfStruct.getChain(chainStr);
                        if (chain != null) {
                            res = chain.getResidue(resSeqNb);
                        }
                    }
                }

                // Only proceed if we found a valid residue
                if (res != null && res.isAminoAcid() && !res.isSolvent()) {
                    // Check for alpha carbon accessibility
                    Atom alphaCarbonAtom = res.getAlphaCarbon();
                    if (alphaCarbonAtom != null
                            && nmaController.getAtomIsAlternateLocationMatching(alphaCarbonAtom)) {
                        // Add to map only if identifier matches expected value
                        if (res.getIdentifier().equalsIgnoreCase(resLetters)) {
                            modeAtomMap.put(alphaCarbonAtom, new Vector3f());
                            modeAtomIntegerMap.put(alphaCarbonAtom.getSerialNumber(), new Vector3f());
                        } else {
                            log.debug("Residue identifier mismatch: expected " + resLetters
                                    + " but found " + res.getIdentifier());
                        }
                    }
                }
            } catch (Exception ex) {
                // Catch any exceptions and continue processing other residues
                log.warn("Error processing residue " + aaletters + ": " + ex.getMessage());
            }
        }

        // Log summary of mapped atoms
        /* log.info("Successfully mapped " + modeAtomMap.size() + " atoms for mode "
        + this.getName() + " in structure " + this.getStructure().getName());*/
    }

    /**
     * Initializes the mode atom map from eigenvectors. This method creates
     * vectors for each atom in the structure based on the eigenvector data.
     *
     * @param myEigenVectorsMode The eigenvector matrix
     * @param caAtomListFilter The list of alpha carbon atoms
     * @throws IllegalStateException if the eigenvector matrix is not compatible
     * with the atom list
     */
    public void initModeAtomMapFromVectors(double[][] myEigenVectorsMode, List<Atom> caAtomListFilter) {
        // Validate basic dimensions before proceeding
        if (myEigenVectorsMode == null) {
            throw new IllegalArgumentException("Eigenvector matrix cannot be null");
        }

        if (myEigenVectorsMode.length == 0 || myEigenVectorsMode[0].length == 0) {
            throw new IllegalArgumentException("Eigenvector matrix cannot be empty");
        }

        // Check mode index is within bounds
        if (myEigenVectorsMode[0].length <= this.number) {
            throw new IllegalStateException("Mode index 'this.number'=" + this.number
                    + " is invalid. Only " + myEigenVectorsMode[0].length + " modes available.");
        }

        // Each residue (atom) requires 3 rows, so check that 3 * caAtomListFilter.size() <= myEigenVectorsMode.length
        int neededRows = caAtomListFilter.size() * 3;
        if (myEigenVectorsMode.length < neededRows) {
            throw new IllegalStateException(
                    "Eigenvector matrix not tall enough. Expecting at least " + neededRows
                    + " rows for " + caAtomListFilter.size() + " alpha carbons, but found only "
                    + myEigenVectorsMode.length + " rows. This may be caused by using eigenvectors calculated "
                    + "for a different structure or a concurrent computation issue."
            );
        }

        // Clear existing data
        this.modeArray.clear();
        this.modeAtomMap.clear();
        this.modeAtomIntegerMap.clear();

        // Extract vectors for each atom
        int line_cpt = 0;
        for (Atom tempCaAtom : caAtomListFilter) {
            try {
                float x = (float) myEigenVectorsMode[line_cpt][this.number];
                float y = (float) myEigenVectorsMode[line_cpt + 1][this.number];
                float z = (float) myEigenVectorsMode[line_cpt + 2][this.number];
                line_cpt += 3;

                Vector3f newVec = new Vector3f(x, y, z);
                this.modeArray.add(newVec);
                this.modeAtomMap.put(tempCaAtom, newVec);
                this.modeAtomIntegerMap.put(tempCaAtom.getSerialNumber(), newVec);
            } catch (ArrayIndexOutOfBoundsException e) {
                throw new IllegalStateException(
                        "Error accessing eigenvector data at position [" + line_cpt + "][" + this.number
                        + "]. Matrix dimensions: " + myEigenVectorsMode.length + "x" + myEigenVectorsMode[0].length, e
                );
            }
        }

    }

    public void setVibrationalArray(List<Vector3f> array) {
        this.vibrationalArray = array;
    }

    public synchronized void initModeArray(int size) {
        if (this.modeArray != null && !this.modeArray.isEmpty()) {
            log.warn("Mode array already initialized for " + getName()
                    + ". Skipping re-initialization.");
            return;
        }

        List<Vector3f> myModeArray = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            myModeArray.add(new Vector3f());
        }
        this.modeArray = myModeArray;

        //log.debug("Initialized mode array for " + getName() + " with size " + size);
    }

    public void initModeArrayFromVectors(double[] myEigenVectorsMode) {
        if (this.modeArray.isEmpty()) {
            for (int i = 0; i < myEigenVectorsMode.length - 2; i += 3) {
                this.modeArray.add(new Vector3f((float) myEigenVectorsMode[i],
                        (float) myEigenVectorsMode[i + 1],
                        (float) myEigenVectorsMode[i + 2]));
            }
        }
    }

    public List<Vector3f> getModeArrayList() {
        return this.modeArray;
    }

    public List<Vector3f> getVibrationalArrayList() {
        return this.vibrationalArray;
    }

    public int getModeArraySize() {
        return this.modeArray.size();
    }

    public void addToModeArray(Vector3f vec) {
        this.modeArray.add(vec);
    }

    public void setX(int residueIndex, float value) {
        // Add safety check
        if (this.modeArray == null || this.modeArray.isEmpty()) {
            throw new IllegalStateException("Mode array not initialized for NMA " + this.getName()
                    + ". Cannot set value at index " + residueIndex);
        }

        if (residueIndex < 0 || residueIndex >= this.modeArray.size()) {
            throw new IndexOutOfBoundsException("Invalid residue index " + residueIndex
                    + " for mode array of size " + this.modeArray.size() + " in NMA " + this.getName());
        }

        this.modeArray.get(residueIndex).x = value;
        Structure struct = this.getStructure();
        if (struct == null) {
            log.warn("Structure is null for NMA " + this.getName());
            return;
        }

        // Vector k belongs to the residue that token k of the row names (Chain.Name12); a file holds three modes per
        // vector, so a row of more tokens than vectors is an old one, read by residue id as it always was
        List<String> tokens = this.getNmas().getAaLetters();
        Residue res = null;
        if (tokens != null && tokens.size() * 3 == this.getNmas().getNMAList().size()) {
            String token = tokens.get(residueIndex).trim();
            Chain chain = struct.getChain(token.substring(0, 1));
            int number = Integer.parseInt(token.substring(5));
            for (Residue r : chain != null ? chain.getResidues() : new ArrayList<Residue>()) {
                if (r.getSequenceNumber() == number) {
                    res = r;
                    break;
                }
            }
        } else {
            res = struct.getResiduesById(residueIndex);
        }
        if (res == null) {
            log.warn("Residue at index " + residueIndex + " not found in structure "
                    + struct.getName() + ". Structure may not be fully loaded.");
            return;
        }

        Atom atom = res.getAlphaCarbon();
        if (atom != null && res.isAminoAcid() && !res.isSolvent()) {
            this.modeAtomMap.get(atom).x = value;
            this.modeAtomIntegerMap.get(atom.getSerialNumber()).x = value;
        }
    }

    public void setY(int residueIndex, float value) {
        // Add safety check
        if (this.modeArray == null || this.modeArray.isEmpty()) {
            throw new IllegalStateException("Mode array not initialized for NMA " + this.getName()
                    + ". Cannot set value at index " + residueIndex);
        }

        if (residueIndex < 0 || residueIndex >= this.modeArray.size()) {
            throw new IndexOutOfBoundsException("Invalid residue index " + residueIndex
                    + " for mode array of size " + this.modeArray.size() + " in NMA " + this.getName());
        }

        this.modeArray.get(residueIndex).y = value;
        Structure struct = this.getStructure();
        if (struct == null) {
            log.warn("Structure is null for NMA " + this.getName());
            return;
        }

        // Vector k belongs to the residue that token k of the row names (Chain.Name12); a file holds three modes per
        // vector, so a row of more tokens than vectors is an old one, read by residue id as it always was
        List<String> tokens = this.getNmas().getAaLetters();
        Residue res = null;
        if (tokens != null && tokens.size() * 3 == this.getNmas().getNMAList().size()) {
            String token = tokens.get(residueIndex).trim();
            Chain chain = struct.getChain(token.substring(0, 1));
            int number = Integer.parseInt(token.substring(5));
            for (Residue r : chain != null ? chain.getResidues() : new ArrayList<Residue>()) {
                if (r.getSequenceNumber() == number) {
                    res = r;
                    break;
                }
            }
        } else {
            res = struct.getResiduesById(residueIndex);
        }
        if (res == null) {
            log.warn("Residue at index " + residueIndex + " not found in structure "
                    + struct.getName() + ". Structure may not be fully loaded.");
            return;
        }

        Atom atom = res.getAlphaCarbon();
        if (atom != null && res.isAminoAcid() && !res.isSolvent()) {
            this.modeAtomMap.get(atom).y = value;
            this.modeAtomIntegerMap.get(atom.getSerialNumber()).y = value;
        }
    }

    public void setZ(int residueIndex, float value) {
        // Add safety check
        if (this.modeArray == null || this.modeArray.isEmpty()) {
            throw new IllegalStateException("Mode array not initialized for NMA " + this.getName()
                    + ". Cannot set value at index " + residueIndex);
        }

        if (residueIndex < 0 || residueIndex >= this.modeArray.size()) {
            throw new IndexOutOfBoundsException("Invalid residue index " + residueIndex
                    + " for mode array of size " + this.modeArray.size() + " in NMA " + this.getName());
        }

        this.modeArray.get(residueIndex).z = value;
        Structure struct = this.getStructure();
        if (struct == null) {
            log.warn("Structure is null for NMA " + this.getName());
            return;
        }

        // Vector k belongs to the residue that token k of the row names (Chain.Name12); a file holds three modes per
        // vector, so a row of more tokens than vectors is an old one, read by residue id as it always was
        List<String> tokens = this.getNmas().getAaLetters();
        Residue res = null;
        if (tokens != null && tokens.size() * 3 == this.getNmas().getNMAList().size()) {
            String token = tokens.get(residueIndex).trim();
            Chain chain = struct.getChain(token.substring(0, 1));
            int number = Integer.parseInt(token.substring(5));
            for (Residue r : chain != null ? chain.getResidues() : new ArrayList<Residue>()) {
                if (r.getSequenceNumber() == number) {
                    res = r;
                    break;
                }
            }
        } else {
            res = struct.getResiduesById(residueIndex);
        }
        if (res == null) {
            log.warn("Residue at index " + residueIndex + " not found in structure "
                    + struct.getName() + ". Structure may not be fully loaded.");
            return;
        }

        Atom atom = res.getAlphaCarbon();
        if (atom != null && res.isAminoAcid() && !res.isSolvent()) {
            this.modeAtomMap.get(atom).z = value;
            this.modeAtomIntegerMap.get(atom.getSerialNumber()).z = value;
        }
    }

    public float getX(int residueIndex) {
        return this.modeArray.get(residueIndex).x;
    }

    public float getY(int residueIndex) {
        return this.modeArray.get(residueIndex).y;
    }

    public float getZ(int residueIndex) {
        return this.modeArray.get(residueIndex).z;
    }

    public float getAtomX(int residueIndex) {
        Structure struct = this.getStructure();
        return this.modeAtomMap.get(struct
                .getResiduesById(residueIndex).getAlphaCarbon()).x;
    }

    public float getAtomY(int residueIndex) {
        Structure struct = this.getStructure();
        return this.modeAtomMap.get(struct
                .getResiduesById(residueIndex).getAlphaCarbon()).y;
    }

    public float getAtomZ(int residueIndex) {
        Structure struct = this.getStructure();
        return this.modeAtomMap.get(struct
                .getResiduesById(residueIndex).getAlphaCarbon()).z;
    }

    public Map<Atom, Vector3f> getVibrationalAtomMap() {
        return vibrationalAtomMap;
    }

    public Map<Integer, Vector3f> getVibrationalAtomIntegerMap() {
        return vibrationalAtomIntegerMap;
    }

    public void setVibrationalAtomMap(Map<Atom, Vector3f> vibrationalAtomMap) {
        this.vibrationalAtomMap = vibrationalAtomMap;
    }

    public void setVibrationalAtomIntegerMap(Map<Integer, Vector3f> vibrationalAtomMap) {
        this.vibrationalAtomIntegerMap = vibrationalAtomMap;
    }

    public float getVibrationalX(int residueIndex) {
        return this.vibrationalArray.get(residueIndex).x;
    }

    public float getVibrationalY(int residueIndex) {
        return this.vibrationalArray.get(residueIndex).y;
    }

    public float getVibrationalZ(int residueIndex) {
        return this.vibrationalArray.get(residueIndex).z;
    }

    public float getVibrationalAtomX(Atom calphaAtom) {
        return this.vibrationalAtomMap.get(calphaAtom).x;
    }

    public float getVibrationalAtomY(Atom calphaAtom) {
        return this.vibrationalAtomMap.get(calphaAtom).y;
    }

    public float getVibrationalAtomZ(Atom calphaAtom) {
        return this.vibrationalAtomMap.get(calphaAtom).z;
    }

    public Universe getUniverse() {
        return this.universe;
    }

    public void setUniverse(Universe uni) {
        this.universe = uni;
    }

    public Boolean getIsVibrational() {
        return this.isVibrational;
    }

    public void setIsVibrational(Boolean b) {
        this.isVibrational = b;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof NMA)) {
            return false;
        }

        NMA other = (NMA) obj;

        return !(number != other.getNumber() || internalId != other.internalId);
    }

    // Override multiplication for NMA objects
    public List<Vector3f> scalar_mul(float scalar) {
        if (this.modeArray.size() > 0) {
            this.modeArray.stream().forEach((Vector3f vec) -> {
                vec.scale(scalar);
            });
            return this.modeArray;
        }
        return null;
    }

    public ArrayList<Double> omegaSqToLambda(ArrayList<Double> omegaSq) {
        ArrayList<Double> lambda = new ArrayList<>();
        for (Double omgsq : omegaSq) {
            lambda.add(Math.sqrt(Math.abs(omgsq)) / (2 * Math.PI));
        }
        return lambda;
    }

    public void rawModeToVibrational() throws IOException {

        if (this.getNmas().getResidueMassHashMap() == null || this.getNmas().getResidueMassHashMap().isEmpty()) {
            log.warn("Mass data not available for mode " + this.getNumber() + ". Attempting to load...");
            this.getNmas().loadMassesDataFromFile();
            if (this.getNmas().getResidueMassHashMap() == null || this.getNmas().getResidueMassHashMap().isEmpty()) {
                throw new IOException("Failed to load mass data for mode " + this.getNumber());
            }
        }

        double unitskB = (1.3806513e-23) * (6.0221367e23) / (1.0e3) / 1.;
        ArrayList<Double> eigen = this.getNmas().getEigenvalues();
        ArrayList<Double> lamb = omegaSqToLambda(eigen);
        double ampl = Math.sqrt(2. * this.temperature * unitskB) / (2 * Math.PI * lamb.get(this.getNumber()));
        List<Vector3f> newMode = new ArrayList<>();
        Map<Atom, Vector3f> newModeAtomMap = new HashMap<>();
        Map<Integer, Vector3f> newModeAtomIntegerMap = new HashMap<>();

        for (Map.Entry<Atom, Vector3f> entry : this.getModeAtomMap().entrySet()) {
            Residue residue = entry.getKey().getResidue();
            Double mass = this.getNmas().getMassForResidue(residue);
            if (mass == null || mass == 0) {
                log.warn("Missing or zero mass for residue " + residue + " in mode " + this.getNumber());
                continue;
            }

            float x = (float) (entry.getValue().x * ampl / Math.sqrt(mass));
            float y = (float) (entry.getValue().y * ampl / Math.sqrt(mass));
            float z = (float) (entry.getValue().z * ampl / Math.sqrt(mass));
            Vector3f wModeVec = new Vector3f(x, y, z);
            newModeAtomMap.put(entry.getKey(), wModeVec);
            newModeAtomIntegerMap.put(entry.getKey().getSerialNumber(), wModeVec);
        }

        newMode = newModeAtomMap.entrySet().stream()
                .sorted(Comparator.comparing(Map.Entry::getKey))
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());
        this.setVibrationalArray(newMode);
        this.setVibrationalAtomMap(newModeAtomMap);
        this.setVibrationalAtomIntegerMap(newModeAtomIntegerMap);
        this.setIsVibrational(Boolean.TRUE);
    }

    public boolean isModeVibrationalMapCompForChain() {
        // Early return if no vibrational data
        if (getVibrationalAtomMap() == null || getVibrationalAtomMap().isEmpty()) {
            return false;
        }

        // ============ NEW: Defensive null checks for workspace transition safety ============
        Structure structure = this.getStructure();
        if (structure == null) {
            log.debug("isModeVibrationalMapCompForChain: Structure is null - likely workspace transition");
            return false;
        }

        List<Chain> activeChainList = nmaController.getActiveChainListByStruct(structure);
        if (activeChainList == null || activeChainList.isEmpty()) {
            log.debug("isModeVibrationalMapCompForChain: No active chain list for structure "
                    + structure.getName() + " - likely workspace transition");
            return false;
        }

        List<String> activeChainIdentifier = activeChainList.stream()
                .filter(Objects::nonNull) // Filter out any null chains
                .map(Chain::getIdentifier)
                .filter(Objects::nonNull) // Filter out null identifiers
                .collect(Collectors.toList());

        if (activeChainIdentifier.isEmpty()) {
            return false;
        }

        // Check all atoms in vibrational map have chains in the active list
        // Also guard against atoms with null chains
        return getVibrationalAtomMap().keySet().stream()
                .allMatch(atom -> {
                    if (atom == null) {
                        return false;
                    }
                    Chain chain = atom.getChain();
                    if (chain == null) {
                        return false;
                    }
                    String identifier = chain.getIdentifier();
                    if (identifier == null) {
                        return false;
                    }
                    return activeChainIdentifier.contains(identifier);
                });
    }

    public double getTemperature() {
        return this.temperature;
    }

    public void setTemperature(double temp) {
        this.temperature = temp;
    }

    public NMAs getNmas() {
        return nmas;
    }

    public Structure getStructure() {
        return this.getNmas().getNMAResult().getStructure();
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 79 * hash + number;
        hash = 79 * hash + internalId;
        return hash;
    }

    @Override
    public int compareTo(NMA o) {
        int result = Integer.compare(internalId, o.internalId);

        return result;
    }

    @Override
    public Iterator<NMA> iterator() {
        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public String toString() {
        return name;
    }

    /**
     * Sets selection state with optional event suppression.
     *
     * @param selected The selection state
     * @param silent If true, attempts to suppress events
     * @param forceSuppress If true, completely blocks all events (used during
     * batch loading)
     */
    public void setSelected(boolean selected, boolean silent, boolean forceSuppress) {
        if (forceSuppress) {
            suppressSelectionEvents = true;
        }

        try {
            // Call existing setSelected method
            setSelected(selected, silent);
        } finally {
            if (forceSuppress) {
                suppressSelectionEvents = false;
            }
        }
    }

    @Override
    protected void onSelectionChanged() {
        // CHECK IF WE'RE IN RE-ASSERTION PHASE
        if (nmaController != null && nmaController.isReassertingSelections()) {
            log.debug("Selection event suppressed during re-assertion for NMA " + this.getName());
            return;  // Skip ALL processing during re-assertion
        }

        super.onSelectionChanged();

        final Structure struct = this.getStructure();
        final NMA changedNma = this;
        final boolean nowSelected = this.isSelected();

        if (nmaController == null) {
            log.warn("onSelectionChanged for NMA " + changedNma.getName()
                    + ": NMAController not available. Cannot synchronize state.");
            return;
        }

        // Use invokeLater and async handler if required by your threading model
        java.awt.EventQueue.invokeLater(() -> {
            // Ensure controller/state is ready if needed
            nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                log.log(SeverityLevel.DEBUG, String.format(
                        "NMA.onSelectionChanged triggered for: %s, isSelected is now: %b. Structure: %s",
                        changedNma.getName(), nowSelected, struct.getName()
                ));

                // --- Primary Action: Ensure JList Selection Matches NMA State ---
                // This synchronizes the JList if the NMA's state was changed programmatically.
                // If the change came from clicking the JList, this might be redundant but
                // should be harmless if the controller method handles it correctly.
                try {
                    // Ask the controller to update the selection state of the JList
                    // corresponding to this NMA for this structure.
                    // The controller needs to find the correct JList and the index.
                    nmaController.synchronizeListSelectionForNMA(struct, changedNma, nowSelected);

                    // --- Secondary Actions (Consider if truly needed here) ---
                    // Avoid complex state logic (setting active mode/combination).
                    // That logic belongs in the ListSelectionListener reacting to the
                    // list changes triggered by synchronizeListSelectionForNMA (or user clicks).
                    // Example: Maybe notify controller that *a* selection changed,
                    // prompting a general state check or UI update if necessary,
                    // *without* specifying single/combination here.
                    // controller.notifyNmaSelectionChanged(struct, changedNma);
                    // Example: GUI enabling/disabling. This is often better handled
                    // by the ListSelectionListener based on the final list selection state.
                    // Enabling/disabling here based on a single NMA change might be premature.
                    /*
                     NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
                     if (ntc != null) {
                         // Decide enablement based on overall state, not just this one change
                         // ntc.setGUIEnabled(...);
                     }
                     SingleNMATopComponent sntc = (SingleNMATopComponent) WindowManager.getDefault().findTopComponent(SingleNMATopComponent.UNIQUE_NAME);
                     if (sntc != null) {
                          // Decide enablement based on overall state
                         // sntc.setGUIEnabled(...);
                     }
                     */
                } catch (Exception e) {
                    log.error("Error during NMA.onSelectionChanged processing for " + changedNma.getName(), e);
                }

            });
        });
    }
}
