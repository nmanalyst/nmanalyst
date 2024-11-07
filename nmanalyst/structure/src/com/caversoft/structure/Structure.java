package com.caversoft.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringType;
import cz.visitlab.core.math.Interpolation;
import com.caversoft.core.utilities.strings.StringUtilities;
import cz.visitlab.structure.algorithm.BondComputation;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.ColorableStructure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.comparators.ChainSequenceIdentifierResidueComparator;
import com.caversoft.structure.comparators.SequenceResidueComparator;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.symmetry.Symmetry;
import com.caversoft.structure.tertiary.AtomPositions;
import com.caversoft.structure.tertiary.BufferedAtomPositions;
import com.caversoft.structure.tertiary.FastAtomPositions;
import cz.visitlab.core.events.IDisposableListenerTarget;
import java.io.File;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import lombok.NonNull;
import org.apache.commons.lang3.StringUtils;
import org.openide.util.Lookup;

/**
 * The representation of a single molecular structure encapsulating multiple
 * chains.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a> <>
 * @author <a href="mailto:author25@nmanalyst.invalid">Barbora
 * Kozlíková</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Structure extends ColorableStructure implements Cloneable, IDisposableListenerTarget {

//==============================================================================
// Static Variables
//==============================================================================
    /**
     * The precompiled regular expression used to optimize
     * {@link #getSourceFileByName(String)} method.
     */
    private static final Pattern ZEROS_PATTERN = Pattern.compile("^0+(?!$)");

//==============================================================================
// Variables (some special issues)
//==============================================================================
    // Backwards loading compatibility - Illya Pittel issue!!! DO NOT REMOVE IT!!!
    // FIX THE ISSUE AND REMOVE IT IN THE NEXT RELEASE
    private boolean locked = false;

//==============================================================================
// Variables
//==============================================================================
    /**
     * The list of atoms forming this structure.
     */
    private List<Atom> atoms = new ArrayList<>();
    /**
     * The list of all atoms forming this structure, including atoms with
     * alternate location.
     */
    private List<Atom> allAtoms = new ArrayList<>();
    /**
     * The positions of all atoms in the structure according to dynamics
     * snapshots.
     */
    private AtomPositions atomPositions = new FastAtomPositions();
    /**
     * The list of residues forming this structure. The residues are stored in
     * their sequence order.
     */
    private final List<Residue> residues = new ArrayList<>();
    /**
     * The map of chains identified by their names (identifiers).
     */
    private Map<String, Chain> chains = new LinkedHashMap<>();
    /**
     * The last generated unique ID for an atom.
     *
     * @see #generateAtomId()
     */
    private int atomIdCounter;
    /**
     * The last generated serial number for an atom.
     *
     * @see #generateBigSerialNumber()
     */
    private int bigSerialNumberCounter = 1000000;
    /**
     * The last generated unique ID for an residue.
     *
     * @see #generateResidueId()
     */
    private int residueIdCounter;
    /**
     * The last generated unique ID for an chain.
     *
     * @see #generateChainId()
     */
    private int chainIdCounter;
    
    private UUID uuid;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new empty {@link Structure}.
     */
    public Structure() {
        id = 0;
        modelId = 1;

        internallyModified = false;
        atomIdCounter = 0;
        residueIdCounter = 0;
        chainIdCounter = 1;
        currentFrame = 0.0f;
        interpolationEnabled = true;
        minTemperatureFactor = 0.0f;
        maxTemperatureFactor = 0.0f;
        minPartialCharge = 0;
        maxPartialCharge = 0;

        // Sets an identity symmetry as a default symmetries value.
        Matrix4f identity = new Matrix4f();
        identity.setIdentity();
        identity.m33 = 0f;
        symmetries = Collections.singletonList(new Symmetry("1", identity));

        secondaryStructureFailed = false;
        
        this.uuid = UUID.randomUUID();
    }

    
    // Getter for the UUID
    public UUID getUuid() {
        return uuid;
    }

    // Setter for the UUID (useful when loading from saved state)
    public void setUuid(UUID uuid) {
        this.uuid = uuid;
    }
    
//==============================================================================
// Methods
//==============================================================================
    /**
     * Adds a specified atom into this structure.
     * <p>
     * Note that the atom position has to be added separately by
     * {@link #addAtomPosition(Vector3f)}
     *
     * @param atom the atom to add
     */
    public void addAtom(@NonNull Atom atom) {
        atoms.add(atom);
    }

    /**
     * Adds a specified residue into this structure.
     *
     * @param residue the residue to add
     */
    public void addResidue(@NonNull Residue residue) {
        residues.add(residue);
    }

    /**
     * Adds a specified chain into this structure while setting its unique ID.
     *
     * @param chain the chain to add
     */
    public void addChain(@NonNull Chain chain) {
        chain.setId(generateChainId());
        chain.setStructure(this);

        // if no chain identifier was loaded, it is generated from its id
        if (" ".equals(chain.getIdentifier())) {
            chain.setIdentifier(StructureHelper.generateChainIdentifier(chains.values()));
        }
        addPresentChain(chain);
        chains.put(chain.getIdentifier(), chain);

        // chain order changed, update comparator used by removedResidues
        // xjurc: commented since information about removed chains was missing
        // refreshRemovedResidues();
        // Unmarks removed residues if they were re-added.
        removedResidues.removeAll(chain.getResidues());
    }

    /**
     * Generates a new unique atom ID.
     *
     * @return the generated ID
     */
    public int generateAtomId() {
        return atomIdCounter++;
    }

    /**
     * Generates a new unique atom serial number.
     *
     * @return the generated serial number
     */
    public int generateBigSerialNumber() {
        return bigSerialNumberCounter++;
    }

    /**
     * Generates a new unique residue ID.
     *
     * @return the generated ID
     */
    public int generateResidueId() {
        return residueIdCounter++;
    }

    /**
     * Generates a new unique chain ID.
     *
     * @return the generated ID
     */
    public int generateChainId() {
        return chainIdCounter++;
    }

    /**
     * Ensures that the structure has at lest the specified number of snapshots.
     * <p>
     * In case the current number of snapshots is smaller then the required
     * number, the new snapshots are generated using the atoms positions from
     * the last available snapshot.
     * <p>
     * In case new snapshots are added the {@link StructureController} is
     * notified about the fact that the structure was updated.
     *
     * @param minSnapshotCount the required minimum number of snapshots
     */
    public void ensureMinSnapshotCount(int minSnapshotCount) {
        boolean modified = false;
        while (getSnapshotCount() < minSnapshotCount) {
            addSnapshot(new ArrayList<>(getSnapshot(getSnapshotCount() - 1)));
            sources.add(sources.get(sources.size() - 1));
            modified = true;
        }

        if (modified) {
            StructureController.getDefault().updateStructure(this);
        }
    }

    /**
     * Ensures that the structure does not have more then the specified number
     * of snapshots.
     * <p>
     * In case the current number of snapshots is larger then the required
     * number, the last snapshots are striped from the structure.
     * <p>
     * In case new snapshots are added the {@link StructureController} is
     * notified about the fact that the structure was updated.
     *
     * @param maxSnapshotCount the required maximum number of snapshots
     */
    public void ensureMaxSnapshotCount(int maxSnapshotCount) {
        boolean modified = false;
        while (getSnapshotCount() > maxSnapshotCount) {
            removeSnapshot(getSnapshotCount() - 1);
            sources.remove(sources.get(sources.size() - 1));
            modified = true;
        }

        if (modified) {
            StructureController.getDefault().updateStructure(this);
        }
    }

    /**
     * Ensures that the structure has exactly the specified number of snapshots.
     * <p>
     * This method calls either {@link #ensureMinSnapshotCount} or
     * {@link ensureMaxSnapshotCount} methods depending on whether the current
     * number of snapshots is smaller or bigger then the required number.
     *
     * @param requiredSnapshotCount the required number of snapshots
     */
    public void ensureSnapshotCount(int requiredSnapshotCount) {
        if (getSnapshotCount() < requiredSnapshotCount) {
            ensureMinSnapshotCount(requiredSnapshotCount);
        } else if (getSnapshotCount() > requiredSnapshotCount) {
            ensureMaxSnapshotCount(requiredSnapshotCount);
        }
    }

//==============================================================================
// Methods (Atom Positions)
//==============================================================================
    /**
     * Returns a position of an atom in the current frame.
     * <p>
     * For performance reasons, the method should be used only when position of
     * <b>one</b> atom is needed. To process more positions use
     * {@link #getCurrentAtomPositions}. The method takes into account the
     * {@link #lastFrame} which can be set using dynamics window.
     *
     * @param atom the atom for which the current position is requested
     *
     * @return the current position of the specified atom
     */
    public Vector3f getAtomPosition(@NonNull Atom atom) {
        Vector3f position;
        if (isDynamic() && interpolationEnabled) { // performance optimization
            // fetch 4 adjacent keyframes for interpolation
            Vector3f ap[] = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                int keyframe = (getCurrentKeyframe() + i - 1) * animationStep + animationShift;

                if (keyframe < 0) {
                    keyframe = 0;
                } else if (keyframe > lastFrame) {
                    keyframe = lastFrame;
                }

                ap[i] = getAtomPosition(atom, keyframe);
            }

            float frame = interpolationEnabled ? currentFrame : (int) currentFrame;
            float t = (frame - getNearestSnaphotId()) / (float) animationStep;

            position = Interpolation.hermitInterpolate(ap[1], ap[2], ap[0], ap[3], t, -0.4f);
        } else {
            int keyframe = getCurrentKeyframe() * animationStep + animationShift;
            position = getAtomPosition(atom, keyframe);
        }

        return position;
    }

    /**
     * Returns a position of an atom in a specified snapshot.
     *
     * @param atom the atom for which the position is requested
     * @param snapshot the snapshot in which the position is requested
     *
     * @return the position of the atom in the specified snapshot
     */
    public Vector3f getAtomPosition(@NonNull Atom atom, int snapshot) {
        return atomPositions.getPosition(atom.getId(), snapshot);
    }

    /**
     * Sets a new position of an atom in a specified snapshot.
     *
     * @param atom the atom for which the position will be set
     * @param snapshot the snapshot in which the position will be set
     * @param position the position to set
     */
    public void setAtomPosition(@NonNull Atom atom, int snapshot, @NonNull Vector3f position) {
        atomPositions.setPosition(atom.getId(), snapshot, position);
    }

    /**
     * Adds a specified position to the first snapshot. The position is added at
     * the end of the atom positions list.
     *
     * @param position the position to add
     */
    public void addAtomPosition(@NonNull Vector3f position) {
        addAtomPosition(position, false);
    }

    /**
     * Adds a specified position either to the first snapshot or to all
     * snapshots. The position is added at the end of the atom positions list.
     *
     * @param position the position to add
     * @param wholeDynamic if {@code true} the position is added to all
     * snapshots; if {@code false} the position is added only to the first
     * snapshot
     */
    public void addAtomPosition(@NonNull Vector3f position, boolean wholeDynamic) {
        if (wholeDynamic) {
            for (int i = 0; i < getSnapshotCount(); i++) {
                atomPositions.addPosition(i, position);
            }
        } else {
            atomPositions.addPosition(0, position);
        }
    }

    /**
     * Returns all positions in time for atoms forming this structure.
     *
     * @return the atom positions
     */
    public AtomPositions getAtomPositions() {
        return atomPositions;
    }

    /**
     * Sets new positions in time for all atoms forming this structure.
     *
     * @param atomPositions the new atom positions to be set
     */
    public void setAtomPositions(@NonNull AtomPositions atomPositions) {
        this.atomPositions = atomPositions;
        lastFrame = atomPositions.getSnapshotCount() - 1;
    }

//==============================================================================
// NOT CLEANED
//==============================================================================
    /**
     * Internal structure unique ID.
     */
    private int id;
    /**
     * Structure PDB code.
     */
    private String pdbId;
    /**
     * Uniprot database ID.
     */
    private String uniprotId;
    /**
     * Unique ID within single PDB file.
     */
    private int modelId;
    /**
     * Structure classification.
     */
    private String classification;
    /**
     * Structure source file.
     */
    private List<File> sources = new ArrayList<>();
    /**
     * Structure source file - file containing topology (AMBER, GROMACS,
     * CHARMM).
     */
    private File topologySource;
    /**
     * Unique structure name for internal purposes.
     */
    private String name;

    /**
     * Structure's amino acids, i.e., residues for which
     * {@link Residue.isAminoAcis()} methods returns {@code true} stored in
     * their sequence order. The array is filled on request by calling
     * {@link #getAminoAcidResidues()} or {@link #getAminoAcidResidueCount()}
     */
    private final List<Residue> aminoacids = new ArrayList<>();
    /**
     * Structure's water molecuels, i.e., residues for which
     * {@link Residue.isSolvent()} methods returns {@code true} stored in their
     * sequence order. The array is filled on request by calling
     * {@link #getWaterResidues()} or {@link #getWaterResidueCount()}
     */
    private final List<Residue> solventResidues = new ArrayList<>();

    ;
    /**
     * Hydrogen bonds of the structure mapped by related atoms.
     */
    private final Map<Atom, Set<Bond>> atomHydrogenBonds = new HashMap<>();
    /**
     * Hydrogen bonds present in the structure.
     */
    private final Set<Bond> hydrogenBonds = new HashSet<>();

    /**
     * Minimal and maximal value of temperature factor throughout the whole
     * structure.
     */
    private float minTemperatureFactor, maxTemperatureFactor;
    /**
     * Maximal and maximal value of partial charge throughout the whole
     * structure.
     */
    private float minPartialCharge, maxPartialCharge;
    /**
     * All remarks in the structure.
     */
    private final Map<Integer, List<Remark>> remarks = new HashMap<>();
    /**
     * Flag statin, if structure was internally modified - some atoms have been
     * added or removed, protonation has been changed etc.
     */
    private boolean internallyModified;
    /**
     * Current frame of the structure, it's type is float because of
     * interpolation. TODO it might be better to make structure stateless. This
     * could be done by storing frame and animation data within
     * DynamicsController
     */
    private float currentFrame;
    /**
     * Last frame of the dynamics.
     */
    private int lastFrame;
    /**
     * Determines how many keyframes are skipped in the animation.
     */
    private int animationStep = 1;
    /**
     * Determines from which frame animation starts if animation step is greater
     * than 1.
     */
    private int animationShift = 0;
    /**
     * Flag indicating that atom position interpolation between frames is
     * enabled.
     */
    private boolean interpolationEnabled;
    /**
     * TODO.
     */
    private Map<Atom, Color> atomsColors = new HashMap<>();

    /**
     * Removed residues.
     */
    private Set<Residue> removedResidues = new TreeSet<>(new ChainSequenceIdentifierResidueComparator());
    /**
     * Indication whether the DSSP computation has been performed.
     */
//    protected boolean DSSPcomputed = false;
    private transient boolean secondaryStructureFailed;
    /**
     * Gaps preceeding residue symbols in sequence panel. Key is the
     * sequenceNumber of the residue, value represents the number of spaces
     * before the residue in the sequence panel.
     */
    private transient Map<String, Integer> sequenceGaps = new HashMap<>();

    /**
     * Symmetries, if the structure is an asymmetric unit of a bilogical unit.
     */
    private List<Symmetry> symmetries;
    
    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getModelId() {
        return modelId;
    }

    public void setModelId(int modelId) {
        this.modelId = modelId;
    }

    public String getPDBId() {
        return pdbId;
    }

    public void setPDBId(String pdbId) {
        this.pdbId = pdbId;
    }

    public String getUniprotId() {
        return uniprotId;
    }

    public void setUniprotId(String uniprotId) {
        this.uniprotId = uniprotId;
    }

//    public boolean getDSSPComputed() {
//        return this.DSSPcomputed;
//    }
//
//    public void setDSSPComputed(boolean state) {
//        this.DSSPcomputed = state;
//    }
    public boolean isSecondaryStructureFailed() {
        return secondaryStructureFailed;
    }

    public void setSecondaryStructureFailed(boolean secondaryStructureFailed) {
        this.secondaryStructureFailed = secondaryStructureFailed;
    }

    public String getClassification() {
        return classification;
    }

    public void setClassification(String classification) {
        this.classification = classification;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<File> getSources() {
        return sources;
    }

    public File getTopologySource() {
        return topologySource;
    }

    public void setSources(List<File> sources) {
        this.sources.clear();
        this.sources.addAll(sources);
    }

    public void addSource(File f) {
        sources.add(f);
    }

    public void setTopologySource(File file) {
        topologySource = file;
    }

    public int getSourceFileIndex(File file) {
        for (int i = 0; i < sources.size(); i++) {
            // if (this.source.get(i).getAbsolutePath().toLowerCase().endsWith(file.getName().toLowerCase())) {
            if (StringUtils.endsWithIgnoreCase(sources.get(i).getAbsolutePath(), file.getName())) {
                return i;
            }
        }

        return -1;
    }

    public String getSourceFileName(int snapshot) {
        if (sources == null || sources.isEmpty()) {
            return "";
        }

        // if several snapshots in one file
        if (snapshot < sources.size()) {
            if (sources.get(sources.size() - 1) == null) {
                return "";
            }

            return sources.get(snapshot).getName(); // source.size() - 1).getName();
        } else if (sources.size() > 0) {
            return sources.get(0).getName();
        }

        return "";
    }

    public String getSourceFileName() {
        return getSourceFileName(0);
    }

    public File getSourceFileByName(String name) {
//        name = name.replaceFirst("^0+(?!$)", "").toLowerCase();
        name = ZEROS_PATTERN.matcher(name).replaceFirst("");

        for (File file : sources) {
//            if (file.getName().toLowerCase().replaceFirst("^0+(?!$)", "").equals(name)) {
            if (ZEROS_PATTERN.matcher(file.getName()).replaceFirst("").equalsIgnoreCase(name)) {
                return file;
            }
        }
        return null;
    }

    /**
     * Adds one snapshot of atom positions to the structure.
     *
     * @param snapshot ArrayList of vectors representing positions of atoms
     */
    public void addSnapshot(List<Vector3f> snapshot) {
        atomPositions.addSnapshot(snapshot);
    }

    /**
     * Removes a snapshot from dynamics.
     *
     * @param index
     */
    public void removeSnapshot(int index) {
        if (index < 0 || index >= atomPositions.getSnapshotCount()) {
            return;
        }

        atomPositions.removeSnapshot(index);
    }

    /**
     * Removes given chain from the structure. The method does not remove atoms
     * nor residues. Atoms or residues must be removed separately.
     *
     * @param chain
     */
    public void removeChain(Chain chain) {
        // remove chain type from present chain types;
        removePresentChain(chain);
        // remove chain from the structure
        chains.remove(chain.getIdentifier());
        // indices in the structure are refreshed
        refreshChainIndices();
    }

    public Set<Residue> getRemovedResidues() {
        return removedResidues;
    }

    public Map<String, Integer> getSequenceGaps() {
        return sequenceGaps;
    }

    /**
     * Discards the information about removed residues.
     */
    public void clearRemovedResidues() {
        removedResidues.clear();
    }

    /**
     * Refreshes indices of all chains in the structure to remove voids, in case
     * some of the chains have been emptied and removed.
     */
    public void refreshChainIndices() {
        chainIdCounter = 1;
        for (Chain chain : chains.values()) {
            chain.setId(generateChainId());
        }
    }

    private void refreshRemovedResidues() {
        List<Residue> tmpRemoved = new ArrayList<>(removedResidues);
        removedResidues = new TreeSet<>(new SequenceResidueComparator(getChains()));
        removedResidues.addAll(tmpRemoved);
    }

    /**
     * Gets total number of loaded chains (molecules).
     *
     * @return number of loaded chains (molecules)
     */
    public int getChainCount() {
        return chains.size();
    }

    public boolean chainExists(String chainIdentifier) {
        return chains.containsKey(chainIdentifier);
    }

    public Chain getChain(String chainIdentifier) {
        return chains.get(chainIdentifier);
    }

    /**
     * Gets all chains which belong to the structure.
     *
     * @return all chains which belong to the structure
     */
    public List<Chain> getChains() {
        return new ArrayList<>(chains.values());
    }

    /**
     * Retrieves chains forming the structure filtered by their identifiers.
     *
     * @param chainIdentifiers
     *
     * @return
     */
    public Set<Chain> getChains(Set<String> chainIdentifiers) {
        Set<Chain> result = new HashSet<>();
        for (String identifier : chainIdentifiers) {
            result.add(getChain(identifier));
        }
        return result;
    }

    /**
     * Gets total number of loaded residues.
     *
     * @return number of loaded residues
     */
    public int getResidueCount() {
        return residues.size();
    }

    /**
     * Gets an unmodifiable list of all residues in the structure.
     *
     * @return unmodifiable list of all residues
     */
    public List<Residue> getResidues() {
        return Collections.unmodifiableList(residues);
    }

    /**
     * Returns an unmodifiable list of all amino acid residues.
     *
     * @return unmodifiable list of amino acid residues
     */
    public List<Residue> getAminoAcidResidues() {
        // caches the amino acid residues if necessary
        if (aminoacids.isEmpty()) {
            for (Residue residue : residues) {
                if (residue.isAminoAcid()) {
                    aminoacids.add(residue);
                }
            }
        }
        return Collections.unmodifiableList(aminoacids);
    }

    /**
     * Returns total number of amino acid residues.
     *
     * @return total number of amino acid residues
     */
    public int getAminoAcidResidueCount() {
        return getAminoAcidResidues().size();
    }

    /**
     * Returns an unmodifiable list of all solvent residues in the structure.
     *
     * @return list of all solvent residues
     */
    public List<Residue> getWaterResidues() {
        if (solventResidues.isEmpty()) {
            for (Residue residue : residues) {
                if (residue.isSolvent()) {
                    solventResidues.add(residue);
                }
            }
        }
        return Collections.unmodifiableList(solventResidues);
    }

    /**
     * Returns total number of solvent residues.
     *
     * @return total number of solvent residues
     */
    public int getWaterResidueCount() {
        return getWaterResidues().size();
    }

    /**
     * Gets residues by given sequence numbers.
     *
     * @param sequenceNumbers
     *
     * @return list of residues given by their sequence numbers
     */
    public List<Residue> getResiduesBySequenceNumbers(List<Integer> sequenceNumbers) {
        List<Residue> resultingResidues = new ArrayList<>();

        for (Residue residue : residues) {
            if (sequenceNumbers.contains(residue.getSequenceNumber())) {
                resultingResidues.add(residue);
            }
        }

        return resultingResidues;
    }

    /**
     * Gets a residue by an internal ID.
     *
     * @param residueId
     *
     * @return residue given by its internal id
     */
    public Residue getResiduesById(int residueId) {
        for (Residue residue : residues) {
            if (residueId == residue.getId()) {
                return residue;
            }
        }
        return null;
    }

    /**
     * Gets residues by internal IDs.
     *
     * @param residueIds
     *
     * @return list of residues given by their internal IDs
     */
    public List<Residue> getResiduesByIds(List<Integer> residueIds) {
        List<Residue> resultingResidues = new ArrayList<>();

        for (Residue residue : residues) {
            if (residueIds.contains(residue.getId())) {
                resultingResidues.add(residue);
            }
        }

        return resultingResidues;
    }

    /**
     * Finds a residue by its identification string. The residue can be
     * specified using with, e.g., A:20, or without a chain identifier. In case,
     * the residue is specified by its sequence number only, all the residues
     * matching the sequence number will be retrieved.
     *
     * @param idef identification string
     *
     * @return resulting residue
     */
    public Residue findResidue(String idef) {
        Set<Residue> selected = findResidues(idef);
        if (selected.isEmpty()) {
            return null;
        } else {
            return selected.iterator().next();
        }
    }

    public Residue findResidueUniqueChain(String idef) {
        // Reverse the general numbering to get the residue from the correct chain using the sequence
        // if residue number smaller that residue in the chain
        // ex: 150 - 70 chain 1 - 80 chain 2 = less thant residues in chain 3 --> sequenceIdentifier
        // chain.getResidue(got sequenceIdentifier)       
        // Be carefull chain might not starrt at 0
        int chainResStart = 0;
        int idefInt = Integer.parseInt(idef);
        int idefIntCum = 0;
        String chId = "";
        int previousChainResCount = 0;
        for (Chain ch : this.getChains()) {
            List<Residue> resCountList = ch.getResidues().stream().filter(r -> r.isAminoAcid()
                    //&& !r.isSolvent()).collect(Collectors.toList()).size();
                    && !r.isSolvent()).collect(Collectors.toList());
            int resCount = resCountList.get(resCountList.size() -1).getSequenceNumber();
            idefIntCum += resCount;
            if (idefInt <= idefIntCum) {
                chainResStart = ch.getResidues().get(0).getSequenceNumber();
                chId = ch.getIdentifier();
                break;
            } else {
                previousChainResCount = resCount;
            }
            chId = ch.getIdentifier();
        }

        // find holes in the strucure sequence!?
        // all residue
        if (idefInt > 0) {
            return findResidue(chId + ":" + String.valueOf(idefInt - previousChainResCount));
        } else {
            return null;
        }
    }

    /**
     * Finds all residues by an identification string. For more details see
     * {@link #findResidues(Collection, String)}.
     *
     * @param match
     *
     * @return
     */
    public Set<Residue> findResidues(String match) {
        return findResidues(residues, match);
    }

    /**
     * Finds all residues by an identification string or name. The residues can
     * be specified using with, e.g., A:20, or without a chain identifier. In
     * case the identifier consists only from sequence number, all the residues
     * matching that sequence number will be retrieved. Moreover, an interval
     * can be specified, such as 20-30, A:20-30 or A:20-A:30.
     *
     * TODO extract to, e.g., StructureSearch class
     *
     * @param residues residues to consider
     * @param match identification string
     *
     * @return resulting residues
     *
     * @throws IllegalArgumentException if interval is specified and start and
     * end chains do not match
     */
    public static Set<Residue> findResidues(Collection<Residue> residues, String match) {
        String chain = null;
        int sequenceNumber = Integer.MIN_VALUE;

        match = match.toLowerCase();

        int from = Integer.MAX_VALUE;
        int to = Integer.MIN_VALUE;
        if (match.contains("-")) {
            match = match.replace(" ", "");
            String[] fromIdefs = match.substring(0, match.indexOf("-")).split(":");
            String[] toIdefs = match.substring(match.indexOf("-") + 1).split(":");
            // parse chain identifiers and sequence numbers
            if (fromIdefs.length > 1 && toIdefs.length > 1) {
                chain = fromIdefs[0];
                if (!chain.equalsIgnoreCase(toIdefs[0])) {
                    throw new IllegalArgumentException("chains does not match");
                }
                from = Integer.parseInt(fromIdefs[1]);
                to = Integer.parseInt(toIdefs[1]);
            } else if (fromIdefs.length > 1) {
                chain = fromIdefs[0];
                from = Integer.parseInt(fromIdefs[1]);
                to = Integer.parseInt(toIdefs[0]);
            } else if (toIdefs.length > 1) {
                throw new IllegalArgumentException("chains does not match");
            } else {
                from = Integer.parseInt(fromIdefs[0]);
                to = Integer.parseInt(toIdefs[0]);
            }
        } else if (match.contains(":")) {
            String[] splitted = match.split(":");
            chain = splitted[0];
            sequenceNumber = Integer.parseInt(splitted[1]);
        } else if (match.length() > 1
                && Character.isAlphabetic(match.charAt(0))
                && Character.isDigit(match.charAt(1))) {
            chain = Character.toString(match.charAt(0));
            sequenceNumber = Integer.parseInt(match.substring(1));
        } else if (StringUtilities.isNumeric(match)) {
            sequenceNumber = Integer.parseInt(match);
        }

        Set<Residue> foundResidues = new LinkedHashSet<>();
        for (Residue residue : residues) {
            int sn = residue.getSequenceNumber();
            String chainIdef = residue.getChain().getIdentifier();
            if ((sn == sequenceNumber && (chain == null || chainIdef.equalsIgnoreCase(chain)))
                    || (residue.getType() != null && residue.getType().getIdentifier().equalsIgnoreCase(match))
                    || (residue.getIdentifier().equalsIgnoreCase(match))
                    || (sn >= from && sn <= to && (chain == null || chainIdef.equalsIgnoreCase(chain)))) {
                foundResidues.add(residue);
            }
        }

        return foundResidues;
    }

    /**
     * Returns subset of residues.
     *
     * @param startSeqId
     * @param endSeqId
     *
     * @return
     */
    public Collection<Residue> getResiduesRange(int startIndex, int endIndex) {
        Set<Residue> resids = new HashSet<>();

        for (int i = startIndex; i <= endIndex; i++) {
            resids.add(residues.get(i));
        }

//        for (Residue r : residues) {
//            if (r.getSequenceNumber() < startSeqId) {
//                continue;
//            }
//            if (r.getSequenceNumber() > endSeqId) {
//                break;
//            }
//
//            resids.add(r);
//        }
        return resids;
    }

    /**
     * Returns residues by special sequence identification string from 3DM
     * database.
     *
     * @param sequenceIdef residue sequence identifications string (3DM)
     *
     * @return
     */
    public Residue getResidueBySequenceIdef(String sequenceIdef) {
        for (Residue residue : residues) {
            if (residue.getSequenceIdef().equals(sequenceIdef)) {
                return residue;
            }
        }

        return null;
    }

    /**
     * Returns a residue with the specified sequence number.
     *
     * @param sequenceNumber the sequence number of requested residue
     *
     * @return the first found residue with the given sequence number
     */
    public Residue getResidueBySequenceNumber(int sequenceNumber) {
        for (Residue residue : residues) {
            if (residue.getSequenceNumber() == sequenceNumber) {
                return residue;
            }
        }

        return null;
    }

    /**
     * Gets all ligand residues from the structure. A ligand residue is any
     * residue which is not amino acid, nucleobase nor solvent.
     *
     * @return
     */
    public Set<Residue> getLigands() {
        Set<Residue> ligands = new HashSet<>();

        for (Residue r : residues) {
            if (!r.isAminoAcid() && !r.isNucleobase() && !r.isSolvent()) {
                ligands.add(r);
            }
        }

        return ligands;
    }

    /**
     * Gets all donor atoms from the structure.
     *
     * @return donors
     */
    public Set<Atom> getDonors() {
        Set<Atom> donors = new HashSet<>();

        for (Atom a : this.atoms) {
            if (a.isDonor()) {
                donors.add(a);
            }
        }

        return donors;
    }

    /**
     * Gets all acceptor atoms from the structure.
     *
     * @return acceptors
     */
    public Set<Atom> getAcceptors() {
        Set<Atom> acceptors = new HashSet<>();

        for (Atom a : this.atoms) {
            if (a.isAcceptor()) {
                acceptors.add(a);
            }
        }

        return acceptors;
    }

    public Set<Atom> getBackboneAtoms() {
        // backbone identifiers taken from Caver3.Atom.isBackbone() method
        Set<String> backboneIdefs = new HashSet<>();
        backboneIdefs.add("H");
        backboneIdefs.add("N");
        backboneIdefs.add("CA");
        backboneIdefs.add("HA");
        backboneIdefs.add("C");
        backboneIdefs.add("O");

        Set<Atom> backbone = new HashSet<>();
        for (Atom atom : getAtoms()) {
            if (backboneIdefs.contains(atom.getName())
                    && atom.getResidue().isAminoAcid()) {
                backbone.add(atom);
            }
        }

        return backbone;
    }

    public Atom findAtom(String idef) {
        Set<Atom> found = findAtoms(idef);
        if (found.isEmpty()) {
            return null;
        } else {
            return found.iterator().next();
        }
    }

    /**
     * Finds all atoms by an identification string. For more detail see {@link
     * #findAtoms(Collection, String)}.
     *
     * @param match
     *
     * @return
     */
    public Set<Atom> findAtoms(String match) {
        return findAtoms(getAtoms(), match);
    }

    /**
     * Finds all atoms by an identification string. The residues can be
     * specified using <b>with</b>, e.g., A:20, or
     * <b>without</b> a chain identifier. In case, the identifier consits only
     * from serial number, all the atoms matching that serial number will be
     * retrieved. Moreover, an interval can be specified, such as 20-30, A:20-30
     * or A:20-A:30.
     *
     * TODO comment search by atom element, etc. TODO extract to, e.g.,
     * StructureSearch class
     *
     * @param atoms atoms to consider
     * @param match identification string
     *
     * @return matching atoms
     *
     * @throws IllegalArgumentException if interval is specified, and start and
     * end chains do not match
     */
    public static Set<Atom> findAtoms(Collection<Atom> atoms, String match) {
        String chain = null;
        int from = Integer.MAX_VALUE;
        int to = Integer.MIN_VALUE;
        if (match.contains("-")) {
            match = match.replace(" ", "");
            String[] fromIdefs = match.substring(0, match.indexOf('-')).split(":");
            String[] toIdefs = match.substring(match.indexOf('-') + 1).split(":");
            // parse chain identifiers and sequence numbers
            if (fromIdefs.length > 1 && toIdefs.length > 1) {
                chain = fromIdefs[0];
                if (!chain.equalsIgnoreCase(toIdefs[0])) {
                    throw new IllegalArgumentException("chains does not match");
                }
                from = Integer.parseInt(fromIdefs[1]);
                to = Integer.parseInt(toIdefs[1]);
            } else if (fromIdefs.length > 1) {
                chain = fromIdefs[0];
                from = Integer.parseInt(fromIdefs[1]);
                to = Integer.parseInt(toIdefs[0]);
            } else if (toIdefs.length > 1) {
                throw new IllegalArgumentException("chains does not match");
            } else if (!fromIdefs[0].isEmpty()) {
                from = Integer.parseInt(fromIdefs[0]);
                to = Integer.parseInt(toIdefs[0]);
            } else {
                // negative serial number
                to = -Integer.parseInt(toIdefs[0]);
            }
        }

        match = match.toLowerCase();

        Set<Atom> found = new LinkedHashSet<>();
        for (Atom a : atoms) {
            int sn = a.getSerialNumber();
            String chainSerNum = a.getChain().getIdentifier() + ":" + sn;
            String chainIdef = a.getChain().getIdentifier();

            if (Integer.toString(sn).equals(match)
                    || (sn >= from && sn <= to && (chain == null || chainIdef.equals(chain)))
                    || chainSerNum.equalsIgnoreCase(match)
                    || a.getName().equalsIgnoreCase(match)
                    || (a.getName() + a.getSerialNumber()).equalsIgnoreCase(match)
                    || a.getType().getIdentifier().equalsIgnoreCase(match)) {
                found.add(a);
            }
        }

        return found;
    }

    /**
     * Removes given residue and all its records from the structure. Remember to
     * refresh present element types after removing all desired residues.
     *
     * @param residue residue to be removed
     */
    public void removeResidue(Residue residue) {
        removeResidue(residue, true, false);
    }

    /**
     * Removes given residues. The removal is done in a batch, i.e., residue
     * indices are refreshed after all residues were removed. Remember to
     * refresh present element types after removing all desired residues.
     *
     * @param residues
     */
    public void removeResidues(Collection<Residue> residues) {
        for (Residue residue : residues) {
            removeResidue(residue, false, true);
        }
        // indices in the structure are refreshed
        refreshResidueIndices();
    }

    /**
     * Removes a residue. Allows to decide, whether indices should be refreshed
     * or whether the residue should be searched from the end.
     *
     * @param residue
     * @param refreshIndices
     * @param fromBack
     */
    private void removeResidue(Residue residue, boolean refreshIndices, boolean fromBack) {
        // remove residue from the chain
        residue.getChain().removeResidue(residue);
        // if chain is empty, removes the chain as well
        if (residue.getChain().isEmpty()) {
            removeChain(residue.getChain());
        }

        // remove residue from the structure, performance optimization due to
        // ArrayList
        if (fromBack) {
            int index = residues.lastIndexOf(residue);
            residues.remove(index);
        } else {
            residues.remove(residue);
        }

        // indices in the structure are refreshed
        if (refreshIndices) {
            refreshResidueIndices();
        }

        // remember all removed elements
        if (residue.isAminoAcid()) {
            removedResidues.add(residue);
        }
    }

    /**
     * Refreshes indices of all residues in each chain the structure to remove
     * voids.
     */
    public void refreshResidueSequenceNumbers() {
        chains.values().forEach((chain) -> {
            int sequenceNumber = 1;
            for (Residue residue : chain.getResidues()) {
                residue.setSequenceNumber(sequenceNumber++);
            }
        });
        StructureController controller = Lookup.getDefault().lookup(StructureController.class);
        controller.updateStructure(this);
    }

    /**
     * Refreshes indices of all residues in the structure to remove voids, in
     * case some of the residues have been emptied and removed.
     */
    private void refreshResidueIndices() {
//        long getElapsed = 0;
//        long setElapsed = 0;
        residueIdCounter = 0;
//        for (int i = 0; i < residues.size(); i++) {
//            long getStart = System.nanoTime();
//            Residue r = residues.get(i);
//            long setStart = System.nanoTime();
//            r.setId(generateResidueId());
//            long setEnd = System.nanoTime();
//            getElapsed += Math.max(setStart - getStart, 0);
//            setElapsed += Math.max(setEnd - setStart, 0);
//        }
        for (Residue residue : residues) {
//            residueIdCounter = 0;
            residue.setId(generateResidueId());
        }
//        System.out.println("refreshResidueIndices - get: " + Math.round(getElapsed / 1000f) / 1000f);
//        System.out.println("refreshResidueIndices - set: " + Math.round(setElapsed / 1000f) / 1000f);
    }

    /**
     * Gets number of structure's atoms.
     *
     * @return number of loaded atoms
     */
    public int getAtomCount() {
        return getAtoms().size();
    }

    /**
     * Returns an atom according to its index wthin structure's source data,
     * .e.g, a PDB file.
     *
     * @param index index
     *
     * @return atom
     */
    public Atom getAtom(int index) {
        return getAtoms().get(index);
    }

    /**
     * Returns an atom according to its serial number.
     *
     * @param serialNumber atom's serial number
     *
     * @return atom or {@code null} if not found
     */
    public Atom getAtomBySerialNumber(int serialNumber) {
        for (Chain chain : chains.values()) {
            Atom atom = chain.getAtom(serialNumber);
            if (atom != null) {
                return atom;
            }
        }
        return null;
    }

    /**
     * Gets atoms in the structure sorted by internal ID. Ignores atoms with
     * alternate location.
     *
     * @return sorted atoms of the structure
     */
    public List<Atom> getAtoms() {
        if (atoms.isEmpty()) {
            refreshAtoms();
        }
        return atoms;
    }

    public void refreshAtoms() {
        Set<Atom> atoms = new TreeSet<>();
        for (int i = 0; i < residues.size(); i++) {
            Residue residue = residues.get(i);
            atoms.addAll(residue.getAtoms());
        }
        this.atoms = new ArrayList<>(atoms);
    }

    public List<Atom> getAtomsExcludingSolvent() {
        List<Atom> atoms = new ArrayList<>();
        for (Residue r : residues) {
            if (!r.isSolvent()) {
                atoms.addAll(r.getAtoms());
            }
        }
        return atoms;
    }

    /**
     * Get atoms by their serial numbers. Retrieved atoms are not sorted
     *
     * @param serialNumbers
     *
     * @return
     */
    public Set<Atom> getAtoms(Set<Integer> serialNumbers) {
        Set<Atom> result = new HashSet<>();
        for (int serialNumber : serialNumbers) {
            result.add(getAtomBySerialNumber(serialNumber));
        }
        return result;
    }

    /**
     * Gets all atoms in the structure sorted by their internal ID, including
     * atoms with alternate location.
     *
     * @return all atoms in the structure sorted by their internal ID (including
     * those with alternate location)
     */
    public List<Atom> getAllAtoms() {
        if (allAtoms.isEmpty()) {
            refreshAllAtoms();
        }
        return allAtoms;
    }

    public void refreshAllAtoms() {
        Set<Atom> atoms = new TreeSet<>();
        for (int i = 0; i < residues.size(); i++) {
            Residue residue = residues.get(i);
            atoms.addAll(residue.getAllAtoms());
        }
        allAtoms = new ArrayList<>(atoms);
    }

    /**
     * Gets all C-Alpha atoms in the structure.
     *
     * @return sorted atoms
     */
    public List<Atom> getCAlphaAtoms() {
        List<Atom> CAlphaAtoms = new ArrayList<>();
        for (Chain chain : getChains()) {
            CAlphaAtoms.addAll(chain.getAlphaCarbons());
        }
        return Collections.unmodifiableList(CAlphaAtoms);
    }

    /**
     * Returns all hetero atoms.
     *
     * @return list of all hetero atoms in the structure
     */
    public List<Atom> getHeteroAtoms() {
        List<Atom> heteroAtoms = new ArrayList<>();
        for (Atom atom : getAtoms()) {
            if (atom.isHetero()) {
                heteroAtoms.add(atom);
            }
        }
        return Collections.unmodifiableList(heteroAtoms);
    }

    /**
     * Returns count of hetero atoms in the structure.
     *
     * @return number of hetero atoms in the structure
     */
    public int getHeteroAtomCount() {
        return getHeteroAtoms().size();
    }

    /**
     * Returns all atoms with alternate location record.
     *
     * @return list of atoms with alternate location record
     */
    public List<Atom> getAlternateLocationAtoms() {
        List<Atom> altLocAtoms = new ArrayList<>();
        for (Residue residue : residues) {
            altLocAtoms.addAll(residue.getAtomsWithAlternateLocation());
        }
        return Collections.unmodifiableList(altLocAtoms);
    }

    /**
     * Retruns count of atoms, which have an alternate location (all atoms with
     * alternate locatin record divided by 2)
     *
     * @return total number of used atoms with alternate location (half)
     */
    public int getAlternateLocationAtomCount() {
        return (getAlternateLocationAtoms().size()) / 2;
    }

    /**
     * Completely removes atom from the structure and erases every records.
     * Remember to refresh present element types after removing all desired
     * residues.
     *
     * @param atom atom to be removed
     */
    @Deprecated
    public void removeAtom(Atom atom) {
        // hydrogen bonds containing the atom are removed from the structure
        removeAtomHydrogenBonds(atom);
        // atom record is removed from the related chain
        atom.getChain().removeAtom(atom);
        // atom is removed from its residue
        atom.getResidue().removeAtom(atom);
        // if residue is empty, removes the residue as well
        if (atom.getResidue().isEmpty()) {
            removeResidue(atom.getResidue());
        }

        // atom position is removed
        getAtomPositions().removePosition(atom.getId());
        // indices in the structure are refreshed
        refreshAtomIndices(atom);

        refreshAtoms();
        refreshAllAtoms();
    }

    public void removeAtoms(Collection<Atom> atoms) {
        NavigableSet<Residue> rr = new TreeSet<>();
        Set<Integer> aids = new TreeSet<>();

        for (Atom atom : atoms) {
            // hydrogen bonds containing the atom are removed from the structure
            removeAtomHydrogenBonds(atom);
            // atom record is removed from the related chain
            atom.getChain().removeAtom(atom);
            // atom is removed from its residue
            atom.getResidue().removeAtom(atom);
            // if residue is empty, remove the residue as well
            if (atom.getResidue().isEmpty()) {
                rr.add(atom.getResidue());
            }
            aids.add(atom.getId());
        }

        // remove all the obsolote residues at once from back,
        // performance optimization due to refreshResidueIndicies() and ArrayList
        removeResidues(rr.descendingSet());

        // atom position is removed
        atomPositions.removePositions(new ArrayList<>(aids));

        refreshAtoms();
        refreshAllAtoms();

        // indices in the structure are refreshed
        refreshAtomIndices(false);
    }

    /**
     * Refreshes ids of all atom within the structure. When performing
     * mutagenesis or an action that is necessary for inserting a residue into
     * the chain, the 'sortBySerialNumbers' attribute has to be set to true,
     * otherwise false.
     *
     * @param sortBySerialNumbers
     */
    private void refreshAtomIndices(boolean sortBySerialNumbers) {
        int counter = 0;
        List<Atom> aa = new ArrayList<>(getAllAtoms());

        if (sortBySerialNumbers) {
            Collections.sort(aa,
                    (a1, a2) -> Integer.compare(a1.getSerialNumber(), a2.getSerialNumber()));
        }

        for (Atom atom : aa) {
            atom.setId(counter++);
        }
        // atomIdCounter needs to be decreased after removing one atom
        atomIdCounter = counter; // - (atoms != null ? atoms.size() : 0);
    }

    /**
     * Refreshes internal atom indices after removing one atom.
     *
     * @param removedAtom atom, that was removed
     */
    public void refreshAtomIndices(Atom removedAtom) {
        for (Atom atom : getAllAtoms()) {
            if (atom.getId() > removedAtom.getId()) {
                atom.setId(atom.getId() - 1);
            }
        }
        // atomIdCounter needs to be decreased after removing one atom
        atomIdCounter--;
    }

    /**
     * Returns hydrogen bond between two atoms.
     *
     * @param firstAtom first atom
     * @param secondAtom second atom
     *
     * @return hydrogen bond instance between atoms if exists, null otherwise
     */
    public Bond getHydrogenBond(Atom firstAtom, Atom secondAtom) {
        if (hasHydrogenBonds(firstAtom)) {
            for (Bond bond : atomHydrogenBonds.get(firstAtom)) {
                if (bond.bondExists(firstAtom, secondAtom)) {
                    return bond;
                }
            }
        }
        return null;
    }

    /**
     * Returns all hydrogen bonds present in the structure.
     *
     * @return all hydrogen bonds in the structure
     */
    public Set<Bond> getHydrogenBonds() {
        return Collections.unmodifiableSet(hydrogenBonds);
    }

    /**
     * Returns set of hydrogen bonds belonging to given atom.
     *
     * @param atom atom for which the hydrogen bonds will be found
     *
     * @return set of hydrogen bonds for specific atom
     */
    public Set<Bond> getHydrogenBonds(Atom atom) {
        Set<Bond> bonds = atomHydrogenBonds.get(atom);
        if (bonds == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(bonds);
    }

    /**
     * Adds a hydrogen bond into the structure.
     *
     * @param hydrogenBond
     */
    public void addHydrogenBond(Bond hydrogenBond) {
        // hydrogen bond is added for its first atom
        if (!atomHydrogenBonds.containsKey(hydrogenBond.getFirstAtom())) {
            atomHydrogenBonds.put(hydrogenBond.getFirstAtom(), new HashSet<>());
        }
        atomHydrogenBonds.get(hydrogenBond.getFirstAtom()).add(hydrogenBond);
        // hydrogen bond is added for its second atom
        if (!atomHydrogenBonds.containsKey(hydrogenBond.getSecondAtom())) {
            atomHydrogenBonds.put(hydrogenBond.getSecondAtom(), new HashSet<>());
        }
        atomHydrogenBonds.get(hydrogenBond.getSecondAtom()).add(hydrogenBond);
        // hydrogen bond is added into collection of all hydrogen bonds of the structure
        hydrogenBonds.add(hydrogenBond);
    }

    /**
     * Removes hydrogen bonds belonging to given atom.
     *
     * @param atom atom instance to which hydrogen bonds will be found and
     * removed
     */
    public void removeAtomHydrogenBonds(Atom atom) {
        for (Bond bond : atom.getBonds()) {
            // removes the hydrogen bond record for the other atom in the bond
            if (atomHydrogenBonds.containsKey(bond.getOtherAtom(atom))) {
                atomHydrogenBonds.get(bond.getOtherAtom(atom)).remove(bond);
            }
        }
        if (atomHydrogenBonds.containsKey(atom)) {
            for (Bond b : atomHydrogenBonds.get(atom)) {
                hydrogenBonds.remove(b);
            }

            atomHydrogenBonds.remove(atom);
        }

//        // removes the hydrogen bonds containing given atom from collection of all hydrogen bonds of the structure
//        Set<Bond> tmpBonds = new HashSet<>(hydrogenBonds);
//        for (Bond bond : tmpBonds) {
//            if ((bond.getFirstAtom().equals(atom)) || (bond.getSecondAtom().equals(atom))) {
//                hydrogenBonds.remove(bond);
//            }
//        }
    }

    /**
     * Determines, if atom has any hydrogen bonds.
     *
     * @param atom
     *
     * @return true if atom has any hydrogen bonds, false otherwise
     */
    public boolean hasHydrogenBonds(Atom atom) {
        return atomHydrogenBonds.containsKey(atom);
    }

    /**
     * Gets total number of loaded snapshots.
     *
     * @return number of loaded snapshots
     */
    public int getSnapshotCount() {
        return atomPositions.getSnapshotCount();
    }

    /**
     * Determines, whether structure is dynamic (has more snapshots).
     *
     * @return true if structure has more snapshots, false otherwise
     */
    public boolean isDynamic() {
        return getSnapshotCount() > 1;
    }

    /**
     * Gets positions of all atoms in given snapshot. <b>Note</b>, the list is
     * continuous and does not contain breaks caused by atom removal. Individual
     * positions can be retrieved using internal atom IDs.
     *
     * @param snapshot snapshot number
     *
     * @return array of positions
     */
    public List<Vector3f> getSnapshot(int snapshot) {
        return atomPositions.getSnapshot(snapshot);
    }

    /**
     * Gets positions of structure atoms. The method should be used, for
     * performance reasons, whenever positions of more atoms are processed. The
     * method takes into account the field <code>lastFrame</code> which can be
     * set using dynamics window.
     *
     * @return
     */
    public List<Vector3f> getCurrentAtomPositions() {
        List<Vector3f> positions;
        if (isDynamic() && interpolationEnabled) { // performance optimization
            // fetch 4 adjacent keyframes for interpolation
            List<List<Vector3f>> neighbors = new ArrayList<>(4);
            for (int i = 0; i < 4; i++) {
                int keyframe = (getCurrentKeyframe() + i - 1) * animationStep + animationShift;

                if (keyframe < 0) {
                    keyframe = 0;
                } else if (keyframe > lastFrame) {
                    keyframe = lastFrame;
                }

                neighbors.add(atomPositions.getSnapshot(keyframe));
            }

            float frame = interpolationEnabled ? currentFrame : (int) currentFrame;
            float t = (frame - getNearestSnaphotId()) / (float) animationStep;

            // interpolate
            int count = neighbors.get(0).size();
            positions = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                positions.add(Interpolation.hermitInterpolate(
                        neighbors.get(1).get(i),
                        neighbors.get(2).get(i),
                        neighbors.get(0).get(i),
                        neighbors.get(3).get(i),
                        t, -0.4f));
            }
        } else {
            // fetch exact keyframe
            int keyframe = getCurrentKeyframe() * animationStep + animationShift;
            positions = atomPositions.getSnapshot(keyframe);
        }

        return positions;
    }

    public void setInterpolationEnabled(boolean enabled) {
        interpolationEnabled = enabled;
    }

    public boolean isInterpolationEnabled() {
        return interpolationEnabled;
    }

    public void updateAtomPositions() {
        if (atomPositions instanceof BufferedAtomPositions) {
            ((BufferedAtomPositions) atomPositions).reset();
        }
    }

    public float getCurrentFrame() {
        return currentFrame;
    }

    public void setCurrentFrame(float currentFrame) {
        this.currentFrame = currentFrame;
    }

    public int getLastFrame() {
        return lastFrame;
    }

    public void setLastFrame(int lastFrame) {
        this.lastFrame = lastFrame;
    }

    public void setAnimationStep(int animationStep) {
        this.animationStep = animationStep;
        animationShift = ((int) currentFrame) % animationStep;
    }

    /**
     * Moves the animation forward.
     *
     * @param t Time step determining how far to move.
     */
    public void timeShift(float t) {
        currentFrame += t;
    }

    public int getCurrentKeyframe() {
        return ((int) currentFrame - animationShift) / animationStep;
    }

    /**
     * In dynamics, the very last frame is added artificially. In order to
     * protect against NPE in AtomPositions, this function should be used
     * instead of <code>getCurrentKeyFrame()</code>.
     *
     * @return
     */
    public int getCurrentKeyFrameSafe() {
        return Math.min(getCurrentKeyframe(), lastFrame);
    }

    /**
     * @return Largest integer snapshodId used to compute current interpolated
     * position (animationStep is taken into account)
     */
    public int getNearestSnaphotId() {
        int nearestSnapshotId = (getCurrentKeyframe() * animationStep + animationShift) % (getSnapshotCount() + 1);
        if (nearestSnapshotId == getSnapshotCount()) {
            nearestSnapshotId = getSnapshotCount() - 1;
        }
        return nearestSnapshotId;
        //return (getCurrentKeyframe() * animationStep + animationShift) % (getSnapshotCount() + 1);
    }

    public int getKeyframeCount() {
        return (getSnapshotCount() - 1 - animationShift) / animationStep + 1;
    }

//    @Override
//    public void addPresentResidueType(Residue residue) {
//        super.addPresentResidueType(residue);
//
//        if (!Chemistry.verifyResidue(residue.getIdentifier())) {
//            //TODO mělo by se dít v nějakém colorcontrolleru jako reakce na event
//            colorProfile.setUnknownResidueColors(presentUnknownResidueTypes);
//        }
//    }
    public void refreshPresentElementTypes() {
        refreshPresentElementTypes(residues);
        refreshAtoms();
        refreshAllAtoms();
    }

    /**
     * Returns minimum temperature (B-factor) factor for the structure if the
     * information was available in the source data.
     *
     * @return minimum temperature factor or 0.0 if not available
     */
    public float getMinTemperatureFactor() {
        return minTemperatureFactor;
    }

    public void setMinTemperatureFactor(float minTemperatureFactor) {
        this.minTemperatureFactor = minTemperatureFactor;
    }

    /**
     * Returns maximum temperature (B-factor) factor for the structure if the
     * information was available in the source data.
     *
     * @return maximum temperature factor or 0.0 if not available
     */
    public float getMaxTemperatureFactor() {
        return maxTemperatureFactor;
    }

    public void setMaxTemperatureFactor(float maxTemperatureFactor) {
        this.maxTemperatureFactor = maxTemperatureFactor;
    }

    /**
     * Returns {@code true} if temperature factors were available in the source
     * data or {@code false} otherwise.
     *
     * @return {@code true} if available, {@code false} otherwise
     */
    public boolean hasTemperatureFactors() {
        return minTemperatureFactor > 0f /* && maxTemperatureFactor > 0f */;
    }

    public void setMinMaxPartialCharge(float partialCharge) {
        if ((partialCharge > 0) && (partialCharge > maxPartialCharge)) {
            maxPartialCharge = partialCharge;
        } else if ((partialCharge < 0) && (partialCharge < minPartialCharge)) {
            minPartialCharge = partialCharge;
        }
    }

    /**
     *
     * @return
     *
     * @deprecated see {@link Atom#getPartialCharge()}
     */
    @Deprecated
    public float getMinPartialCharge() {
        return minPartialCharge;
    }

    public void setMinPartialCharge(float minPartialCharge) {
        this.minPartialCharge = minPartialCharge;
    }

    /**
     *
     * @return
     *
     * @deprecated see {@link Atom#getPartialCharge()}
     */
    @Deprecated
    public float getMaxPartialCharge() {
        return maxPartialCharge;
    }

    public void setMaxPartialCharge(float maxPartialCharge) {
        this.maxPartialCharge = maxPartialCharge;
    }

    public boolean isInternallyModified() {
        return internallyModified;
    }

    public void setInternallyModified(boolean internallyModified) {
        this.internallyModified = internallyModified;
    }

    public List<Remark> getRemark(int remarkId) {
        if (remarks.containsKey(remarkId)) {
            return remarks.get(remarkId);
        }
        return null;
    }

    /**
     * Returns hash map of all remarks in structure
     *
     * @return hash map of all remarks in structure if exists, null otherwise
     */
    public Map<Integer, List<Remark>> getRemarks() {
        if (!remarks.isEmpty()) {
            return remarks;
        }
        return null;
    }

    public void setRemark(List<Remark> remarkRecords) {
        if (!remarkRecords.isEmpty()) {
            remarks.put(remarkRecords.get(0).getRemarkId(), remarkRecords);
        }
    }

    public void setRemark(int remarkId, List<Remark> remarkRecords) {
        remarks.put(remarkId, remarkRecords);
    }

    /**
     * Adds remark to the pdb structure.
     *
     * @param remark added remark
     */
    public void addRemark(Remark remark) {
        int remarkId = remark.getRemarkId();
        if (remarks.get(remarkId) == null) {
            List<Remark> newRemark = new ArrayList<>();
            remarks.put(remarkId, newRemark);
        }
        remarks.get(remarkId).add(remark);
    }

    public void removeRemark(List<Remark> remarkRecords) {
        remarks.remove(remarkRecords.get(0).getRemarkId());
    }

    public void removeRemark(int remarkId) {
        if (remarks.containsKey(remarkId)) {
            remarks.remove(remarkId);
        }
    }

    @Override
    public Map<Integer, String> getPresentElements(ColoringType type) {
        if (type.equals(StructureColorController.getDefault().UNIFORM_COLORING_TYPE)) {
            Map<Integer, String> presentElements = new HashMap<>();
            presentElements.put(id, getName());
            return presentElements;
        } else {
            return super.getPresentElements(type);
        }
    }

    /**
     * Assembles tool tip information about the structure.
     *
     * @return tool tip
     */
    public String getToolTipText() {
        StringBuilder toolTipText = new StringBuilder();

        String source = getSourceFileName();
        int index = source.indexOf('[');
        if (index > 0) {
            source = source.substring(0, index);
        }

        toolTipText.append("<html>");
        toolTipText.append("<b><i>Structure</i> ").append(name).append("</b><hr>");
        toolTipText.append("<i>PDB ID:</i> ").append(pdbId).append("<br>");
        toolTipText.append("<i>Classification:</i> ").append(classification).append("<br>");
        toolTipText.append("<i>Source file:</i> ").append(source).append("<br>");
        toolTipText.append("</html>");

        return toolTipText.toString();
    }

    @Override
    public String toString() {
        return name;
    }

    // AJ: not used and problematic regarding atomPositions when instanceof BufferedAtomPositions
//    @Override
//    public Structure clone() {
//        Structure other;
//        try {
//            other = (Structure) super.clone();
//        } catch (CloneNotSupportedException e) {
//            throw new Error("Assertion failure"); // Never happens
//        }
//        // chain is mutable, deeply copy
//        other.chains = new HashMap<>();
//        for (Chain chain : chains.values()) {
//            other.chains.put(chain.getIdentifier(), Chain.newInstance(chain, other));
//        }
//        // copy atom positions
//        other.atomPositions = new FastAtomPositions(atomPositions);
//        // byte is immutable, shallow copy is ok
//        other.presentAtomElements = new HashMap<>(presentAtomElements);
//        other.presentResidueTypes = new HashMap<>(presentResidueTypes);
//        other.presentUnknownResidueTypes = new HashMap<>(presentUnknownResidueTypes);
//        other.presentChains = new HashMap<>(presentChains);
//        return other;
//    }
    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (!(obj instanceof Structure)) {
            return false;
        }
        final Structure structure = (Structure) obj;
        return id == structure.getId();
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 67 * hash + this.id;
        return hash;
    }

    /* ************************************************************************/
    public List<Vector3f> getBoundaries(Atom atom) {
        float x = atom.getPosition().x;
        float y = atom.getPosition().y;
        float z = atom.getPosition().z;
        float rad = Chemistry.getElementVDWRadius(atom);
        List<Vector3f> list = new ArrayList<>();
        list.add(0, new Vector3f(x - rad, y - rad, z - rad));
        list.add(1, new Vector3f(x - rad, y - rad, z + rad));
        list.add(2, new Vector3f(x + rad, y - rad, z - rad));
        list.add(3, new Vector3f(x + rad, y - rad, z + rad));
        list.add(4, new Vector3f(x - rad, y + rad, z - rad));
        list.add(5, new Vector3f(x - rad, y + rad, z + rad));
        list.add(6, new Vector3f(x + rad, y + rad, z - rad));
        list.add(7, new Vector3f(x + rad, y + rad, z + rad));
        return list;
    }

//    public void restoreResidue(Residue mutatedResidue, Residue originalResidue, Map<String, Vector3f> originalPositions) {
//        mutatedResidue.setIdentifier(originalResidue.getIdentifier());
//        // TODO:
//        residues.remove(mutatedResidue);
//        removeAtoms(new ArrayList<>(mutatedResidue.getAllAtoms()));
//        Chain ch = chains.get(mutatedResidue.getChain().toString());
//        ch.removeResidueBySequnceNumber(mutatedResidue.getSequenceNumber());
//        removedResidues.remove(mutatedResidue);
//
//        refreshAtomIndices((Collection<Atom>) null);
//
//        for (Atom atom : originalResidue.getAtoms()) {
//            atom.setSerialNumber(++bigSerialNumber);
//
//            addAtomPosition(originalPositions.get(atom.getName()));
//            mutatedResidue.addAtom(atom);
//            ch.addAtom(atom);
//        }
//
//        addResidue(ch, mutatedResidue);
//
//        refreshAtomIndices((Collection<Atom>) null);
//
//        Collections.sort(residues, new Comparator<Residue>() {
//            @Override
//            public int compare(Residue o1, Residue o2) {
//                return Integer.compare(o1.getSequenceNumber(), o2.getSequenceNumber());
//            }
//        });
//
//        ch.sortResiduesBySequenceNumber();
//
//        BondComputation.computeBonds(this);
//        refreshPresentElementTypes();
//    }
    // asi dost znasilneny - Avoid using removeAtom() method! Use removeAtoms()
    // instead!    
    public void mutateResidue(Residue mutatedResidue, Residue rotamerSample, Map<String, Vector3f> originalPositions) {
        // firstly, the residue has to be removed from all containers
        removeAtoms(new ArrayList<>(mutatedResidue.getAllAtoms()));
        Chain chain = chains.get(mutatedResidue.getChain().toString());
        removedResidues.remove(mutatedResidue);
        // We dont need to remove the residues from chain manually since the originalResidue comes no more with new instance of chain - and hence the removeAtoms call takes care for it.
        //chain.removeResidueBySequnceNumber(residue.getSequenceNumber());
        mutatedResidue.setIdentifier(rotamerSample.getIdentifier());

        // add new atoms to the end of positions storage
        for (Atom atom : rotamerSample.getAtoms()) {
            atom.setSerialNumber(bigSerialNumberCounter++);

            if (originalPositions != null) {
                addAtomPosition(originalPositions.get(atom.getName()), true);
            } else {
                addAtomPosition(atom.getPosition(), true);
            }
            // add atom to all conteiners
            mutatedResidue.addAtom(atom);
        }

        // add the new residue to all containers
        chain.addResidue(mutatedResidue);

        // lets refresh indexes again
        refreshAtoms();
        refreshAllAtoms();
        refreshAtomIndices(false);

        // sort residues according to their sequence number - newly added residue
        // was added to the end of the container
        Collections.sort(residues,
                (r1, r2) -> Integer.compare(r1.getSequenceNumber(), r2.getSequenceNumber()));

        refreshResidueIndices();

        // the same kind of sorting has to be performed in the chain
        chain.sortResiduesBySequenceNumber();

        // lets recompute all bonds with the newly added residue
        BondComputation.computeBonds(this);
        refreshPresentElementTypes();

        setInternallyModified(true);
    }

    public Map<Atom, Color> getAtomsColors() {
        return atomsColors;
    }

    public void setAtomsColors(Map<Atom, Color> atomsColors) {
        this.atomsColors = atomsColors;
    }

    public Symmetry getSymmetry(int index) {
        return symmetries.get(index);
    }

    public int getSymmetryCount() {
        return symmetries.size();
    }

    public List<Symmetry> getSymmetries() {
        return Collections.unmodifiableList(symmetries);
    }

    public void setSymmetries(List<Symmetry> symmetries) {
        this.symmetries = symmetries;
    }

    public void ensureSnapshots(int size) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

}
