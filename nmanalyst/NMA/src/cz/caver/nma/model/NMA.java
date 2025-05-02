package cz.caver.nma.model;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.log.Log;
import com.caversoft.log.SeverityLevel;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataset;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.gui.SingleNMATopComponent;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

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
    private List<Vector3f> modeArray;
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

    private static final Log log = new Log(Functions.class);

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

    public void initModeArray(int size) {
        List<Vector3f> myModeArray = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            myModeArray.add(new Vector3f());
        }
        this.modeArray = myModeArray;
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
        this.modeArray.get(residueIndex).x = value;
        Structure struct = this.getStructure();
        Residue res = struct
                .getResiduesById(residueIndex);
        Atom atom = res.getAlphaCarbon();
        if (atom != null && res.isAminoAcid()
                && !res.isSolvent()) {
            this.modeAtomMap.get(atom).x = value;
            this.modeAtomIntegerMap.get(atom.getSerialNumber()).x = value;
        }
    }

    public void setY(int residueIndex, float value) {
        this.modeArray.get(residueIndex).y = value;
        Structure struct = this.getStructure();
        Residue res = struct
                .getResiduesById(residueIndex);
        Atom atom = res.getAlphaCarbon();
        if (atom != null && res.isAminoAcid()
                && !res.isSolvent()) {
            this.modeAtomMap.get(atom).y = value;
            this.modeAtomIntegerMap.get(atom.getSerialNumber()).y = value;
        }
    }

    public void setZ(int residueIndex, float value) {
        this.modeArray.get(residueIndex).z = value;
        Structure struct = this.getStructure();
        Residue res = struct
                .getResiduesById(residueIndex);
        Atom atom = res.getAlphaCarbon();
        if (atom != null && res.isAminoAcid()
                && !res.isSolvent()) {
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
        boolean bool = false;
        if (getVibrationalAtomMap() != null && !getVibrationalAtomMap().isEmpty()) {
            List<Chain> activeChainList = nmaController.getActiveChainListByStruct(this.getStructure());
            List<String> activeChainIdentifier = activeChainList.stream().map(c -> c.getIdentifier()).collect(Collectors.toList());
            bool = getVibrationalAtomMap().keySet().stream()
                    .allMatch(p -> activeChainIdentifier.contains(p.getChain().getIdentifier()));
        }
        return bool;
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

    @Override
    protected void onSelectionChanged() {
        super.onSelectionChanged();
        Structure struct = this.getStructure();
        NMA mode = this;
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                // Wait for the GUIState to become ready
                nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                    List<NMA> tempList = new ArrayList<>();
                    tempList.add(mode);
                    List<NMA> activeNmaListSel = nmaController.getActiveNmaListSelMapByStruct(struct);
                    // Getting the latest ModeExploration by structure
                    Optional<ModeExploration> modeExplOpt = nmaController.getLatestModeExploration(struct, false);
                    if (modeExplOpt != null && modeExplOpt.isPresent()) {
                        NMADataset nmaDataset = nmaController.tunnelPrecomputedDatasets
                                .get(nmaController.getTunnelChartResult(modeExplOpt.get()));
                        if (nmaDataset != null) {
                            log.log(SeverityLevel.WARN, String.format("onSelectionChanged from NMA Mode: %s", this.toString()));
                            if (isSelected()) {
                                if (nmaController.getActiveCombinationByStruct(struct) != null) {
                                    if (nmaController.getNmaListSelIndexSetByStruct(struct) != null
                                            && activeNmaListSel.contains(mode)) {
                                        nmaController.addToNmaListSelIndex(struct, activeNmaListSel.indexOf(mode));
                                    } else if (activeNmaListSel != null
                                            && !activeNmaListSel.isEmpty()) {
                                        // This selected mode was not in the the active NmaListSel (Removed)
                                        int firstModeInListId = activeNmaListSel.get(0).getNumber();
                                        int positioninList = mode.getNumber() - firstModeInListId;
                                        nmaController.addToNmaListSelIndex(struct, positioninList);
                                    }
                                    if (nmaController.getActiveModeByStruct(struct) != null) {
                                        List<NMA> tempSingleList = new ArrayList<>();
                                        tempSingleList.add(nmaController.getActiveModeByStruct(struct));
                                        tempSingleList.add(mode);
                                        nmaController.addModeInActiveCombinationOrCreate(struct, tempSingleList);
                                        nmaController.removeModeInActiveModeStructMap(struct, true);
                                    } else if (nmaController.getActiveModeByStruct(struct) == null
                                            && activeNmaListSel != null
                                            && nmaController.getActiveCombinationByStruct(struct).getNmaSet().size() == activeNmaListSel.size()) {
                                        if (activeNmaListSel.contains(mode)) {
                                            HashSet<Integer> tempIntSet = new HashSet<>();
                                            tempIntSet.add(activeNmaListSel.indexOf(mode));
                                            nmaController.setNmaListSelIndexMapByStruct(struct, tempIntSet);
                                        }
                                        nmaController.setActiveModeByStruct(struct, mode, true);
                                    } else {
                                        nmaController.addModeInActiveCombinationOrCreate(struct, tempList);
                                    }
                                } else if (activeNmaListSel != null && !activeNmaListSel.isEmpty()) {
                                    List<NMA> tempListNMA = IntStream.range(0, activeNmaListSel.size()).mapToObj(activeNmaListSel::get).collect(Collectors.toList());
                                    tempListNMA.add(mode);
                                    nmaController.addToNmaListSelIndex(struct, activeNmaListSel.indexOf(mode));
                                    nmaController.addModeInActiveCombinationOrCreate(struct, tempListNMA);
                                } else {
                                    if (activeNmaListSel != null) {
                                        HashSet<Integer> tempIntSet = new HashSet<>();
                                        tempIntSet.add(activeNmaListSel.indexOf(mode));
                                        nmaController.setNmaListSelIndexMapByStruct(struct, tempIntSet);
                                    }
                                    nmaController.setActiveModeByStruct(struct, mode, true);
                                }
                            } else {
                                if (activeNmaListSel != null && !activeNmaListSel.isEmpty()) {
                                    if (activeNmaListSel.size() > 1) {
                                        if (nmaController.getNmaListSelIndexSetByStruct(struct) != null) {
                                            nmaController.removeModeIndexFromNmaListSelIndexSet(struct, activeNmaListSel.indexOf(mode));
                                        }
                                        nmaController.removeModeInActiveCombination(nmaController.getSelectedStructure(), tempList);
                                    } else {
                                        if (nmaController.getNmaListSelIndexSetByStruct(struct) != null) {
                                            nmaController.removeStructInNmaListSelIndexMapByStruct(struct);
                                        }
                                        nmaController.removeModeInActiveModeStructMap(nmaController.getSelectedStructure(), true);
                                    }
                                }
                            }
                        }
                        NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
                        if (ntc != null) {
                            ntc.setGUIEnabled(true, true, false);
                        }
                        SingleNMATopComponent sntc = (SingleNMATopComponent) WindowManager.getDefault().findTopComponent(SingleNMATopComponent.UNIQUE_NAME);
                        if (sntc != null) {
                            sntc.setGUIEnabled(true, true);
                        }
                    } else {
                        // Then we come from checkModeSelsForCombinationByStruct, and not from selecting a Mode on the SNMV
                        /*if (isSelected()) {
                        if (nmaController.getNmaListSelIndexSetByStruct(struct) != null
                        && activeNmaListSel.contains(mode)) {
                        nmaController.addToNmaListSelIndex(struct, activeNmaListSel.indexOf(mode));
                        }
                        } else {
                        if (activeNmaListSel != null && !activeNmaListSel.isEmpty()) {
                        if (activeNmaListSel.size() > 1) {
                        if (nmaController.getNmaListSelIndexSetByStruct(struct) != null) {
                        nmaController.removeModeIndexFromNmaListSelIndexSet(struct, activeNmaListSel.indexOf(mode));
                        }
                        } else {
                        if (nmaController.getNmaListSelIndexSetByStruct(struct) != null) {
                        nmaController.removeStructInNmaListSelIndexMapByStruct(struct);
                        }
                        }
                        }
                        }*/
                    }
                });
            }
        });
    }
}
