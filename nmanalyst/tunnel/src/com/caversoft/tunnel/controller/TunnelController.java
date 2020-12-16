package com.caversoft.tunnel.controller;

import caver.ui.CalculationException;
import caver.util.FileOperations;
import com.caversoft.caverapi.caver3.algorithms.NSitesConnection;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3CalculationSettingsBuilder;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.core.utilities.file.ZipUtils;
import com.caversoft.log.Log;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteListener;
import com.caversoft.sites.StorableSite;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureActivityListener;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.BufferedAtomPositions;
import com.caversoft.tunnel.model.StorableTunnel;
import com.caversoft.tunnel.model.StorableTunnelResult;
import com.caversoft.tunnel.model.StorableTunnelSnapshot;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;
import one.util.streamex.StreamEx;
import org.apache.commons.io.FileUtils;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;

/**
 * Manages currently used binding site and performs tunnel computation.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = TunnelController.class)
@WorkspaceMember(uuid = "bc12d7ef-3577-4f99-b307-d9647847162f", dependecies = {"com.caversoft.loader.LoaderController"})
public class TunnelController implements StructureListener, StructureActivityListener,
        SiteListener, WorkspaceListener {

    private final Log log = new Log(TunnelController.class);

    private static final int MIN_TUNNEL_ID = 1;
    private static final int MIN_TUNNEL_RESULT_ID = 1;
    /**
     * Surrounding residues tunnel limit.
     */
    private static final int SURROUNDING_RESIDUES_TUNNEL_LIMIT = 100;

    private StructureController structureController;
    private SiteController siteController;
    /**
     * Workspace controller used to save/load tunnels.
     */
    private WorkspaceController workspaceController;
    /**
     * Contains all registered event listeners concerning tunnel events.
     */
    private List<TunnelListener> tunnelEventListeners;
    private List<TunnelGraphSelectionListener> tunnelGraphSelectionListeners;
    /**
     * Unique ID of a newly computed tunnel result.
     */
    private int tunnelResultIdCounter;
    /**
     * Unique ID of a newly computed tunnel.
     */
    private int tunnelIdCounter;
    /**
     * Contains results of tunnel computation for every structure.
     */
    private Map<Structure, List<TunnelResult>> tunnelResults;
    /**
     * Active tunnel results.
     */
    private Set<TunnelResult> activeTunnelResults;
    private TunnelResult lastActiveTunnelResult;
    /**
     * The set of active tunnels.
     */
    private final Set<Tunnel> activeTunnels;
    private Tunnel lastActiveTunnel;
    /**
     * Residue types included into tunnel computation (eg. HOH - water, AA - amino acids, ...).
     */
    private Set<String> includedResidueTypes;
    private Set<String> includedResidues;
    private Caver3Params caver3Params = new Caver3Params();

    private Map<TunnelResult, Caver3Params> resultParams = new HashMap<>();
    private File lastComputationDirectory = null;

    /**
     * Returns the instance of this controller using the default lookup API.
     *
     * @return instance of this controller
     */
    public final static TunnelController getDefault() {
        return Lookup.getDefault().lookup(TunnelController.class);
    }

    public TunnelController() {
        tunnelEventListeners = new ArrayList<>();
        tunnelGraphSelectionListeners = new ArrayList<>();
        tunnelResultIdCounter = MIN_TUNNEL_RESULT_ID;
        tunnelIdCounter = MIN_TUNNEL_ID;
        tunnelResults = new HashMap<>();
        activeTunnelResults = new HashSet<>();
        activeTunnels = new HashSet<>();
        includedResidueTypes = new HashSet<>();
        includedResidues = new HashSet<>();
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        siteController = Lookup.getDefault().lookup(SiteController.class);

        init();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        siteController.addSiteListener(this);

        PropertyChangeListener siteUpdater = (PropertyChangeEvent evt) -> {
            log.debug("propertyChange: " + evt);
            updateCaver3ParamsSite();
        };
        caver3Params.addPropertyChangeListener(Caver3Params.Property.startingResidues.name(), siteUpdater);
        caver3Params.addPropertyChangeListener(Caver3Params.Property.startingAtoms.name(), siteUpdater);
    }

    /**
     * Generates a new unique tunnel result ID.
     *
     * @return new tunnel result ID
     */
    public int generateTunnelResultId() {
        return tunnelResultIdCounter++;
    }

    //FIXME private
    /**
     * Generates a new unique tunnel ID.
     *
     * @return new tunnel ID
     */
    public int generateTunnelId() {
        return tunnelIdCounter++;
    }

    private void resetTunnelIdGenerator() {
        tunnelIdCounter = MIN_TUNNEL_ID;
    }

    private void resetTunnelResultIdGenerator() {
        tunnelResultIdCounter = MIN_TUNNEL_RESULT_ID;
    }

    /**
     * Determines, whether structure has any channels.
     *
     * @param structure
     *
     * @return
     */
    public boolean hasTunnels(Structure structure) {
        List<TunnelResult> results = tunnelResults.get(structure);
        if (results != null) {
            for (TunnelResult result : results) {
                if (!result.getTunnels().isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns all channel sets (= set of tunnels obtained by single computation) belonging to the structure.
     *
     * @param structure
     *
     * @return
     */
    public List<TunnelResult> getTunnelResults(Structure structure) {
        return tunnelResults.get(structure);
    }

    public TunnelResult getFirstActiveTunnelResult() {
        if (activeTunnelResults.isEmpty()) {
            return null;
        }

        return activeTunnelResults.iterator().next();
    }

    public List<TunnelResult> getTunnelResultsByName(Structure structure, String name) {
        List<TunnelResult> results = new ArrayList<>();

        if (tunnelResults.containsKey(structure)) {
            for (TunnelResult tr : tunnelResults.get(structure)) {
                if (tr.getName().toLowerCase().equals(name.toLowerCase())) {
                    results.add(tr);
                }
            }
        }
        return results;
    }

    public void addTunnelResult(Structure structure, TunnelResult tunnelResult) {
        if (tunnelResults.get(structure) == null) {
            tunnelResults.put(structure, new ArrayList<>());
        }
        tunnelResults.get(structure).add(tunnelResult);
    }

    /**
     * Gets the set of residue types included into tunnel computation.
     *
     * @return
     */
    public Set<String> getIncludedResidueTypes() {
        return includedResidueTypes;
    }

    /**
     * Sets, which residue types are included into computation.
     *
     * @param includedResidueTypes
     */
    public void setIncludedResidueTypes(Set<String> includedResidueTypes) {
        this.includedResidueTypes = includedResidueTypes;
    }

    /**
     * Gets the set of residues included into tunnel computation - detailed option was selected.
     *
     * @return
     */
    public Set<String> getIncludedResidues() {
        return includedResidues;
    }

    /**
     * Sets, which residues are included into computation.
     *
     * @param includedResidues
     */
    public void setIncludedResidues(Set<String> includedResidues) {
        this.includedResidues = includedResidues;
    }

    /**
     * Eliminates atoms of currently active structure given by currently selected active binding site and according to
     * items included into computation.
     *
     * @return eliminated list of atoms
     */
    public Set<Atom> getIncludedAtoms() {
        Set<Atom> atoms = getIncludedAtoms(siteController.getCurrentSite().getStructure(), includedResidueTypes);
        atoms.addAll(getIncludedAtoms(siteController.getCurrentSite().getStructure(), includedResidues));

        return atoms;
    }

    /**
     * Eliminates atoms of structure given by active binding site and according to items included into computation.
     *
     * @param structure
     * @param residueTypes
     *
     * @return eliminated list of atoms
     */
    public static Set<Atom> getIncludedAtoms(Structure structure, Set<String> residueTypes) {

        Set<Atom> atoms = new HashSet<>();
        for (Residue residue : structure.getResidues()) {
            if (residueTypes.isEmpty()) {
                if (!residue.isSolvent()) {
                    if (Chemistry.verifyResidue(residue.getIdentifier())) {
                        atoms.addAll(residue.getAtoms());
                    }
                }
            }

            // exacts residues idefs provided
            if (residueTypes.contains(residue.getChainSequenceIdef())) {
                atoms.addAll(residue.getAtoms());
                continue;
            }

            for (String item : residueTypes) {
                if (item.contains("AA")) {
                    if (!residue.isSolvent()) {
                        if (Chemistry.verifyResidue(residue.getIdentifier())) {
                            atoms.addAll(residue.getAtoms());
                        }
                    }
                } else if (item.equals("HOH")) {
                    if (residue.isSolvent()) {
                        atoms.addAll(residue.getAtoms());
                    }
                } else if (residue.getIdentifier().equals(item)) {
                    atoms.addAll(residue.getAtoms());
                }
            }
        }
        return atoms;
    }

    /**
     * Returns list of included atoms for given tunel, considering selection of included residues in the time of
     * computation of given tunnel.
     *
     * @param tunnel
     *
     * @return eliminated list of atoms
     */
    public static Set<Atom> getIncludedAtoms(TunnelResult tunnel) {
        return getIncludedAtoms(tunnel.getBindingSite().getStructure(), tunnel.getIncludedItems());
    }

    /**
     * Run the computation of residues lining a tunnel additionally.
     *
     * @param structure
     * @param result
     *
     * @throws StartingPointOutsideStructureException
     * @throws CalculationException
     * @throws IOException
     * @throws Exception
     */
    public void computeTunnelResidues(Structure structure, TunnelResult result)
            throws CalculationException, IOException, Exception {

        Caver3 c3 = new Caver3();
        File outputDir = result.getComputationDirectory();
        c3.computeSurroundingResiduesFile(structure, outputDir);
    }

    /**
     * Run the computation of bottlenecks of tunnels additionally.
     *
     * @param structure
     * @param result
     *
     * @throws IncompleteDataException
     * @throws CalculationException
     * @throws IOException
     * @throws Exception
     */
    public void computeBottlenecks(Structure structure, TunnelResult result)
            throws IncompleteDataException, CalculationException, IOException, Exception {

        File outputDir = result.getComputationDirectory();
        File externalConfig = result.getExternalConfigFile();

        Caver3 c3 = new Caver3();

        if (externalConfig != null) {
            c3.computeBottlenecksFile(structure, outputDir, externalConfig);
        } else {
            c3.computeBottlenecksFile(structure, outputDir);
        }
    }

    /**
     * Runs CAVER 3 computation.
     * <p>
     * Surrounding residues are computed only when the detected tunnels count is not too high. See
     * {@link Caver3#compute}.
     *
     * @param result
     * @param structure
     * @param snapIds
     * @param params
     *
     * @return {@code true} if surrounding residues were computed, {@code false} otherwise
     *
     * @throws CalculationException
     * @throws IOException
     * @throws Exception
     */
    public boolean runCaver3Computation(TunnelResult result, Structure structure, List<Integer> snapIds,
            Caver3Params params, int surroundingResiduesTunnelLimit, boolean saveVisualizationTrajectory)
            throws CalculationException, IOException, Exception {

        SortedMap<Integer, File> sources = getSnapshotSources(structure, snapIds);

        sources.forEach((sid, file) -> {
            result.addFilename(sid, file.getName());
        });

        if (params.getLastComputationDir() == null) {
            params.setLastComputationDir(lastComputationDirectory);
        }

        // starts the computation
        Caver3 c3 = new Caver3();
        boolean surrounding = c3.compute(result, structure, new ArrayList<>(sources.values()),
                snapIds, params, surroundingResiduesTunnelLimit, saveVisualizationTrajectory);

        lastComputationDirectory = params.getLastComputationDir();

        return surrounding;
    }

    // TODO move to Caver3Utils or something similar
    public static SortedMap<Integer, File> getSnapshotSources(Structure structure, List<Integer> snapshotIds) {
        SortedMap<Integer, File> sources = new TreeMap<>();

        for (Integer sid : snapshotIds) {
            String filename = structure.getSourceFileName(sid).replaceFirst("^0+(?!$)", "");

            if (filename.equals("")) {
                filename = structure.toString();
                sources.put(sid, new File(filename));
            } else {
                sources.put(sid, structure.getSources().get(sid));
            }
        }

        return sources;
    }

    /**
     *
     * @param structure
     * @param sites
     * @param trId
     * @param params
     * @param pdbCode
     *
     * @return
     *
     * @throws StartingPointOutsideStructureException
     * @throws CalculationException
     * @throws IOException
     * @throws Exception
     */
    public TunnelResult computePores(Structure structure, List<Site> sites, int trId, Caver3Params params, String pdbCode)
            throws CalculationException, IOException, Exception {

        TunnelResult result = new TunnelResult(trId, siteController.getCurrentSite(), includedResidueTypes);

        List<Color> colors = new ArrayList<>();

        for (int i = 0; i < sites.size(); i++) {
            colors.add(Color.GREEN);
        }

        NSitesConnection conn = new NSitesConnection(structure);
        conn.computeConnection(sites, colors, params, result);

        return result;
    }

    /**
     * Computes tunnels in a first snapshot of {@code structure}.
     * <p>
     * Surrounding residues will always be computed. Trajectory visualization will not be computed.
     *
     * @param structure      structure
     * @param tunnelResultId tunnel result ID
     * @param params         CAVER 3 params
     *
     * @return computed tunnels
     */
    public CaverResult computeTunnels(Structure structure, int tunnelResultId, Caver3Params params)
            throws CalculationException, IOException, Exception {

        TunnelResult tr = new TunnelResult(tunnelResultId, siteController.getCurrentSite(), includedResidueTypes);

        boolean useCaver3 = true;
        if (useCaver3) {
            // CAVER 3 --------------------------------------------
            // snapshots ids
            List<Integer> frameIds = new ArrayList<>();
            frameIds.add(0);

            runCaver3Computation(tr, structure, frameIds, params, -1, false);
        } else {
            // CAVER 2 --------------------------------------------
            // producer invokes the tunnel computation
//            Producer producer = new Producer();
//
//            List<Atom> atoms = structure.getAtoms();
//            Vector3f[] positions = new Vector3f[atoms.size()];
//            float[] radii = new float[atoms.size()];
//            for (int i = 0; i < atoms.size(); i++) {
//                Atom atom = atoms.get(i);
//                positions[i] = atom.getPosition();
//                radii[i] = Chemistry.getAtomType(atom.getElement()).getVDWRadius();
//            }
//
//            producer.addSnapshot(0, positions, radii);
//
//            // initialise computation
//            // older version
//            StaticChannelComputation computation = new StaticChannelComputation();
//
//            // set basic computation params
//            computation.setTriangulator(new DelaunayTriangulatorOld());
//            //computation.setTriangulator(new DelaunayTriangulatorP());
//            computation.setProducer(producer);
//            // propagate values from gui
//            //bindingSite.recalculatePosition();
//            //computation.setActiveSite(bindingSite.getPosition());
//            //computation.setNumberOfChannels(params.getTunnelCount());
//
//            try {
//                result = computation.compute();
//            } catch (StartingPointOutsideStructureException ex) {
//                Exceptions.printStackTrace(ex);
//            }
        }

        return new CaverResult(tr, true);
    }

    public CaverResult computeDynamicTunnels(Structure structure, int tunneResultId,
            List<Integer> frameNumbers, Caver3Params params, boolean saveTrajectoryVisualization)
            throws CalculationException, IOException, Exception {

        // create new tunnel result
        TunnelResult tr = new TunnelResult(tunneResultId, siteController.getCurrentSite(), includedResidueTypes);

        // run tunnel computation
        boolean surrouding = runCaver3Computation(tr, structure, frameNumbers,
                params, SURROUNDING_RESIDUES_TUNNEL_LIMIT, saveTrajectoryVisualization);

        return new CaverResult(tr, surrouding);
    }

    /**
     * Adds tunnel result to structure.
     *
     * @param structure
     * @param result
     * @param params
     */
    public void addTunnelResult(Structure structure, TunnelResult result, Caver3Params params) {
        addTunnelResult(structure, result);
        resultParams.put(result, params);

        fireTunnelResultAdded(structure, result, null, params);
    }

    public void refreshTunnelResult(Structure structure, TunnelResult result, Caver3Params params) {
        fireRefreshTunnelResult(structure, result, null, params);
    }

    /**
     * Gets CAVER 3 parameters that will be used for tunnel computation.
     *
     * @return CAVER 3 parameters
     */
    public Caver3Params getParams() {
        return caver3Params;
    }

    public Set<String> getBindingSiteResidues() {
        return caver3Params.getStartingResidues();
    }

    /**
     * Gets CAVER 3 parameters that were used to compute the specified tunnels.
     *
     * @param result
     *
     * @return CAVER 3 parameters
     */
    public Caver3Params getParams(TunnelResult result) {
        return resultParams.get(result);
    }

    public void removeTunnelResult(Structure structure, TunnelResult result) {
        if (tunnelResults.get(structure) != null) {
            tunnelResults.get(structure).remove(result);
            for (Tunnel tunnel : result.getTunnels()) {
                if (activeTunnels.contains(tunnel)) {
                    removeActiveTunnel(tunnel);
                    if (resultParams.containsKey(result)) {
                        resultParams.remove(result);
                    }
                    if (lastActiveTunnel == tunnel) {
                        lastActiveTunnel = null;
                    }
                }
            }
            if (lastActiveTunnelResult == result) {
                lastActiveTunnelResult = null;
            }
            fireTunnelResultRemoved(structure, result, null);
        }
    }

    public void removeTunnelResults(Collection<Structure> structures) {
        for (Structure structure : structures) {
            removeTunnelResults(structure);
        }
    }

    public void removeTunnelResults(Structure structure) {
        if (tunnelResults.get(structure) != null) {
            List<TunnelResult> resultsToRemove = new ArrayList<>(tunnelResults.get(structure));
            for (TunnelResult tunnelResult : resultsToRemove) {
                removeTunnelResult(structure, tunnelResult);

                if (resultParams.containsKey(tunnelResult)) {
                    resultParams.remove(tunnelResult);
                }
            }
        }
    }

    public Set<TunnelResult> getActiveTunnelResults() {
        return activeTunnelResults;
    }

    public Set<TunnelResult> getTunnelResults() {
        Set<TunnelResult> results = new HashSet<>();

        for (List<TunnelResult> ress : this.tunnelResults.values()) {
            results.addAll(ress);
        }

        return results;
    }

    public void addActiveTunnelResult(TunnelResult result) {
        activeTunnelResults.add(result);
        lastActiveTunnelResult = result;
    }

    public void removeActiveTunnelResult(TunnelResult result) {
        activeTunnelResults.remove(result);
        if (lastActiveTunnelResult == result) {
            lastActiveTunnelResult = null;
        }
    }

    public boolean tunnelExists(Tunnel tunnel) {
        List<TunnelResult> results = tunnelResults.get(tunnel.getStructure());
        if (results == null) {
            return false;
        }
        for (TunnelResult result : results) {
            if (result.getTunnels().contains(tunnel)) {
                return true;
            }
        }
        return false;
    }

    public void removeTunnel(Structure structure, TunnelResult result, Tunnel tunnel) {
        result.removeTunnel(tunnel);
        //structure.removeTunnel(result, tunnel);
        if (activeTunnels.contains(tunnel)) {
            removeActiveTunnel(tunnel);
            if (lastActiveTunnel == tunnel) {
                lastActiveTunnel = null;
            }
        }
        fireTunnelRemoved(structure, result, tunnel);

        if (result.getTunnelCount() == 0) {
            removeTunnelResult(structure, result);
        }
    }

    public void removeTunnel(Tunnel tunnel) {
        TunnelResult result = tunnel.getTunnelResult();
        result.removeTunnel(tunnel);
        //structure.removeTunnel(result, tunnel);
        if (activeTunnels.contains(tunnel)) {
            removeActiveTunnel(tunnel);
            if (lastActiveTunnel == tunnel) {
                lastActiveTunnel = null;
            }
        }
        Structure structure = tunnel.getStructure();
        fireTunnelRemoved(structure, result, tunnel);

        if (result.getTunnelCount() == 0) {
            removeTunnelResult(structure, result);
        }
    }

    /**
     * Returns a set of the active tunnel.
     * <p>
     * When calling outside EDT, the programmer should create a new copy before passing to a separate thread as this is
     * not "thread safe" and can cause {@code java.util.ConcurrentModificationException}.
     * <p>
     * Do not use {@code size()}, {@code contains()}, or {@code isEmpty()} methods on the returned set. Use {@link #getActiveTunnelCount()},
     * {@link #isActive(Tunnel)}, or {@link #hasActiveTunnels()} methods instead. AJ: why? it seems that they only
     * delegate to size, contains, isEmpty
     *
     * @return the set of active tunnel.
     */
    public Set<Tunnel> getActiveTunnels() {
        return activeTunnels;
    }

    /**
     * Returns the number of active tunnels.
     *
     * @return the number of active tunnel
     */
    public int getActiveTunnelCount() {
        return activeTunnels.size();
    }

    /**
     * Checks whether there are some tunnels active.
     *
     * @return {@code true} if there are some active tunnels; {@code false} otherwise
     */
    public boolean hasActiveTunnels() {
        return !activeTunnels.isEmpty();
    }

    /**
     * Checks whether a given tunnel is active.
     *
     * @param tunnel the tunnel to check
     *
     * @return result {@code true} if the given tunnel is active; {@code false} otherwise
     */
    public boolean isActive(Tunnel tunnel) {
        return activeTunnels.contains(tunnel);
    }

    public Set<Tunnel> getActiveTunnels(TunnelResult result) {
        Set<Tunnel> selectedTunnels = new HashSet<>();
        for (Tunnel t : activeTunnels) {
            if (t.getTunnelResult().equals(result)) {
                selectedTunnels.add(t);
            }
        }

        return selectedTunnels;
    }

    /**
     * Returns first active tunnel.
     *
     * @return first active tunnel
     *
     * @throws NoSuchMethodException when there is no active tunnel
     */
    public Tunnel getFirstActiveTunnel() {
        return activeTunnels.stream().findFirst().get();
    }

    public void addActiveTunnels(TunnelResult result) {
        activeTunnels.addAll(result.getTunnels());
        lastActiveTunnel = result.getTunnels().get(result.getTunnelCount() - 1);
        fireActiveTunnelsChangedEvent(result, null);
    }

    public void setActiveTunnels(TunnelResult result) {
        activeTunnels.clear();
        addActiveTunnels(result);
    }

    public void addActiveTunnel(Tunnel tunnel) {
        if (!activeTunnels.contains(tunnel)) {
            activeTunnels.add(tunnel);
            lastActiveTunnel = tunnel;
            fireActiveTunnelsChangedEvent(tunnel.getTunnelResult(), tunnel);
        }
    }

    public void addActiveTunnels(Collection<Tunnel> tunnels) {
        for (Tunnel tunnel : tunnels) {
            addActiveTunnel(tunnel);
            lastActiveTunnel = tunnel;
        }
    }

    public void setActiveTunnel(Tunnel tunnel) {
        activeTunnels.clear();
        activeTunnels.add(tunnel);
//        if (tunnel.getStructure() != lastActiveTunnel.getStructure()) {
//            structureController.removeActiveStructure(structureController.getStructure(lastActiveTunnel.getStructure()));
//        }
        lastActiveTunnel = tunnel;
        fireActiveTunnelsChangedEvent(tunnel.getTunnelResult(), tunnel);
    }

    public void removeActiveTunnel(Tunnel tunnel) {
        activeTunnels.remove(tunnel);
        if (tunnel == lastActiveTunnel) {
            lastActiveTunnel = null;
        }
        fireActiveTunnelsChangedEvent(tunnel.getTunnelResult(), tunnel);
    }

    public void removeActiveTunnels(TunnelResult result) {
        for (Tunnel tunnel : result.getTunnels()) {
            activeTunnels.remove(tunnel);
            if (tunnel == lastActiveTunnel) {
                lastActiveTunnel = null;
            }
        }
        fireActiveTunnelsChangedEvent(null, null);
    }

    public void setActiveTunnels(Structure structure) {
        activeTunnels.clear();
        for (TunnelResult result : getTunnelResults(structure)) {
            for (Tunnel tunnel : result.getTunnels()) {
                addActiveTunnel(tunnel);
            }
        }
    }

    public void removeActiveTunnels(Structure structure) {
        for (TunnelResult result : getTunnelResults(structure)) {
            for (Tunnel tunnel : result.getTunnels()) {
                removeActiveTunnel(tunnel);
            }
        }
    }

    public void setAllTunnelsActive() {
        for (Structure structure : structureController.getStructures()) {
            for (TunnelResult tr : getTunnelResults(structure)) {
                for (Tunnel t : tr.getTunnels()) {
                    addActiveTunnel(t);
                }
            }
        }
    }

    public void invertSelection() {
        for (Structure structure : structureController.getStructures()) {
            for (TunnelResult tr : getTunnelResults(structure)) {
                for (Tunnel t : tr.getTunnels()) {
                    if (activeTunnels.contains(t)) {
                        removeActiveTunnel(t);
                    } else {
                        addActiveTunnel(t);
                    }
                }
            }
        }
    }

    public void clearActiveTunnels() {
        activeTunnels.clear();
        lastActiveTunnel = null;
        fireActiveTunnelsChangedEvent(null, null);
    }

    public Tunnel getLastActiveTunnel() {
        return lastActiveTunnel;
    }

    public void setLastActiveTunnel(Tunnel lastActiveTunnel) {
        this.lastActiveTunnel = lastActiveTunnel;
    }

    /**
     * Assembles tooltip information about given tunnel result.
     *
     * @param result
     *
     * @return tooltip string
     */
    public String getToolTipText(TunnelResult result) {
        String toolTipText = "<html>";
        toolTipText += "<b><i>Computation result</i> #" + result.getId() + "</b><br>";

        if (result.getComputationDirectory() != null) {
            toolTipText += "<i>Computational directory: </i>" + result.getComputationDirectory().getAbsolutePath() + "<br>";
        }

        if (result.getBindingSite().getDefiningItemsDescription() != null) {
            toolTipText += "<i>Defining items: </i>" + result.getBindingSite().getDefiningItemsDescription() + "<br>";
        } else {
            toolTipText += "<i>Position coordinates: </i>" + result.getBindingSite().getPositionDescription() + "<br>";
        }
        toolTipText += "<i>Items included into computation: </i>";
        String includedItems = "";
        if (result.getIncludedItems() != null) {
            for (String item : result.getIncludedItems()) {
                if (item.toUpperCase().equals("AA")) {
                    includedItems += "20_AA, ";
                } else {
                    includedItems += item + ", ";
                }
            }
        }

        if (includedItems.length() > 1) {
            includedItems = includedItems.substring(0, includedItems.length() - 2);
        }

        toolTipText += includedItems + "<br>";
        if (result.getCaver3SettingsData() != null) {
            // TODO keep params cached in TunnelResult
            Caver3Params params = Caver3CalculationSettingsBuilder.convert(
                    Caver3CalculationSettingsBuilder.read(result.getCaver3SettingsData()));

            toolTipText += "<i>Shell depth: </i>" + params.getShellDepth() + "<br>";
            toolTipText += "<i>Shell radius: </i>" + params.getShellRadius() + "<br>";
            toolTipText += "<i>Sparsity: </i>" + params.getSparsity() + "<br>";
        }
        toolTipText += "</html>";
        return toolTipText;
    }

    /**
     * Assembles tooltip information about given tunnel.
     *
     * @param tunnel
     *
     * @return tooltip string
     */
    public String getToolTipText(Tunnel tunnel) {
        String toolTipText = "<html>";
        toolTipText += "<b><i>Tunnel</i> " + tunnel.toString() + "</b> at " + tunnel.getTunnelResult().toString() + "<br>";
        toolTipText += "</html>";
        return toolTipText;
    }

    /**
     * ************************************************************************
     * Event Listeners Management ************************************************************************
     */
    /**
     * Adds given tunnel event listener to collection of listeners.
     *
     * @param el given tunnel event listener to be added
     */
    public void addTunnelEventListener(TunnelListener el) {
        tunnelEventListeners.add(el);
    }

    /**
     * Removes given tunnel event listener from the collection of listeners.
     *
     * @param el tunnel event listener to be removed
     */
    public void removeTunnelEventListener(TunnelListener el) {
        tunnelEventListeners.remove(el);
    }

    /**
     * Adds a tunnel graph event listener to collection of listeners.
     *
     * @param listener given tunnel graph event listener to add
     */
    public void addTunnelGraphSelectionListener(TunnelGraphSelectionListener listener) {
        tunnelGraphSelectionListeners.add(listener);
    }

    /**
     * Removes a tunnel graph event listener from collection of listeners.
     *
     * @param listener given tunnel graph event listener to remove
     */
    public void removeTunnelGraphSelectionListener(TunnelGraphSelectionListener listener) {
        tunnelGraphSelectionListeners.remove(listener);
    }

    /**
     * Lets all the registered listeners know, that tunnels have been computed or recomputed.
     *
     * @param structure structure for which the computation has been performed
     * @param result
     * @param tunnel
     */
    private void fireTunnelResultAdded(Structure structure, TunnelResult result, TunnelSnapshot tunnel, Caver3Params params) {
        if (!tunnelEventListeners.isEmpty()) {
            TunnelEvent event = new TunnelEvent(this, structure, result, null, params);
            for (int i = 0; i < tunnelEventListeners.size(); i++) {
                tunnelEventListeners.get(i).tunnelResultAdded(event);
            }
        }
    }

    private void fireRefreshTunnelResult(Structure structure, TunnelResult result, TunnelSnapshot tunnel, Caver3Params params) {
        if (!tunnelEventListeners.isEmpty()) {
            TunnelEvent event = new TunnelEvent(this, structure, result, null, params);
            for (int i = 0; i < tunnelEventListeners.size(); i++) {
                tunnelEventListeners.get(i).refreshTunnelResultEvent(event);
            }
        }
    }

    /**
     * Lets all the registered listeners know, that a set of channels has been removed.
     *
     * @param structure
     * @param result
     * @param channel
     */
    private void fireTunnelResultRemoved(Structure structure, TunnelResult result, Tunnel tunnel) {
        if (!tunnelEventListeners.isEmpty()) {
            TunnelEvent event = new TunnelEvent(this, structure, result, tunnel, null);
            for (int i = 0; i < tunnelEventListeners.size(); i++) {
                tunnelEventListeners.get(i).tunnelResultRemoved(event);
            }
        }
    }

    /**
     * Lets all the registered listeners know, that a tunnel has been removed.
     *
     * @param structure
     * @param result
     * @param tunnel
     */
    private void fireTunnelRemoved(Structure structure, TunnelResult result, Tunnel tunnel) {
        if (!tunnelEventListeners.isEmpty()) {
            TunnelEvent event = new TunnelEvent(this, structure, result, tunnel, null);
            for (int i = 0; i < tunnelEventListeners.size(); i++) {
                tunnelEventListeners.get(i).tunnelRemoved(event);
            }
        }
    }

    /**
     * Lets all the registered listeners know, that active tunnels have been changed.
     *
     * @param result
     * @param tunnel
     */
    public void fireActiveTunnelsChangedEvent(TunnelResult result, Tunnel tunnel) {
        if (!tunnelEventListeners.isEmpty()) {
            TunnelEvent event = new TunnelEvent(this, null, result, tunnel, null);
            for (int i = 0; i < tunnelEventListeners.size(); i++) {
                tunnelEventListeners.get(i).activeTunnelsChanged(event);
            }
        }
    }

    public void fireActiveTunnelSetsChanged() {
        for (TunnelListener tunnelListener : tunnelEventListeners) {
            tunnelListener.activeTunnelSetsChanged();
        }
    }

    /**
     * Lets all the registered listeners know, that tunnels have been added to graphs.
     *
     * @param structure structure for which the computation has been performed
     * @param result
     * @param tunnel
     */
    public void fireTunnelAddedToGraphEvent(Structure structure, TunnelResult result, Tunnel tunnel) {
        if (!tunnelGraphSelectionListeners.isEmpty()) {
            TunnelEvent event = new TunnelEvent(this, structure, result, tunnel, null);
            for (TunnelGraphSelectionListener l : tunnelGraphSelectionListeners) {
                l.tunnelAddedToGraph(event);
            }
        }
    }

    /**
     * Lets all the registered listeners know, that a set of channels has been removed from graphs.
     *
     * @param structure
     * @param result
     * @param tunnel
     */
    public void fireTunnelRemovedFromGraphEvent(Structure structure, TunnelResult result, Tunnel tunnel) {
        if (!tunnelGraphSelectionListeners.isEmpty()) {
            TunnelEvent event = new TunnelEvent(this, structure, result, tunnel, null);
            for (TunnelGraphSelectionListener l : tunnelGraphSelectionListeners) {
                l.tunnelRemovedFromGraph(event);
            }
        }
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        StorableTunnels storableTunnels = new StorableTunnels();

        // generate ZIPs of caver result folders
        Set<TunnelResult> caver3Results = structureController.getStructures().stream()
                .filter(s -> hasTunnels(s))
                .flatMap(s -> getTunnelResults(s).stream())
                .filter(tr -> tr.getComputationDirectory() != null) // nulls are tunnels loaded from PDBs
                .collect(Collectors.toSet());

        // rename outputs if needed and copy to temporary CAVER 3 data folder
        File tmpCaver3DataDir = workspaceController.createTempDirectory("data");
        Map<TunnelResult, File> caver3OutDirs = StreamEx.of(caver3Results)
                .mapToEntry(tr -> {
                    String structureName = tr.getStructure().getName();
                    File outDir = tr.getComputationDirectory();

                    Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
                    File caver3Dir = new File(
                            (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR), Caver3.CAVER_3_DIR);

                    // out directory name is probably not unique, e.g., just "out"
                    String outDirName = outDir.getName();
                    if (!outDirName.contains(structureName)) {
                        outDirName = Caver3.getUniqueOutDirName(structureName);
                    }

                    // copy CAVER 3 results to temp out directory
                    File tmpOutDir = FileOperations.safeSub(tmpCaver3DataDir, outDirName);
                    try {
                        FileUtils.copyDirectory(outDir, tmpOutDir);
                    } catch (IOException ex) {
                        log.error("Failed to save tunnels " + tr.getName() + " in structure " + structureName, ex);
                    }

                    return new File(caver3Dir, outDirName);
                }).toMap();

        if (!caver3Results.isEmpty()) {
            // ZIP temp CAVER 3 output dir if there were some data copied
            ZipUtils.zipFolder(workspaceController.getTempDataFolder(), tmpCaver3DataDir, false);
        }

        // local save context of storable tunnels
        Map<Tunnel, StorableTunnel> tunnelsContext = new IdentityHashMap<>();

        // save tunnels
        storableTunnels.tunnels = new HashMap<>();
        for (Map.Entry<Structure, List<TunnelResult>> structureResults : tunnelResults.entrySet()) {
            // get storable structure previously saved by LoaderController
            StorableStructure storableStructure = context.getStorable(structureResults.getKey(), StorableStructure.class);
            List<StorableTunnelResult> storableResults = new ArrayList<>();
            for (TunnelResult tr : structureResults.getValue()) {
                // create storable tunnel result for each tunnel result of the structure
                StorableTunnelResult str = new StorableTunnelResult(tr);

                // update CAVER 3 computation directory if present
                str.computationDirectory = caver3OutDirs.get(tr);
                // each tunnel result has its own copy of site which was used to compute it
                str.bindingSite = new StorableSite(tr.getBindingSite());

                for (Tunnel t : tr) {
                    // create storable tunnel for each tunnel in tunnel result
                    StorableTunnel st = new StorableTunnel(t);
                    // save snapshots only for tunnels that were not ZIPed
                    if (tr.getComputationDirectory() == null) {
                        for (TunnelSnapshot ts : t) {
                            st.tunnelSnapshots.add(new StorableTunnelSnapshot(ts));
                        }
                    }
                    str.tunnels.add(st);
                    // add storable tunnel to local and global save contexts
                    tunnelsContext.put(t, st);
                    context.addStorable(t, st);
                }

                storableResults.add(str);
                // add storable tunnel result to the save context
                context.addStorable(tr, str);
            }

            storableTunnels.tunnels.put(storableStructure, storableResults);
        }

        // save config
        storableTunnels.caverConfig = Caver3.getConfigData();

        // save active tunnels
        storableTunnels.activeTunnels = new HashSet<>();
        for (Tunnel tunnel : getActiveTunnels()) {
            StorableTunnel storableTunnel = tunnelsContext.get(tunnel);
            storableTunnels.activeTunnels.add(storableTunnel);
        }

        return storableTunnels;
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableTunnels storableTunnels = (StorableTunnels) data;

        resetTunnelResultIdGenerator();
        resetTunnelIdGenerator();

        // TODO is there a way to do less work on EDT?
        EventQueueUtils.invokeAndWait(() -> {
            Configuration c = Lookup.getDefault().lookup(Configuration.class);
            File caver3Dir = new File((String) c.getParameter(Configuration.PARAM_CAVER_HOME_DIR), Caver3.CAVER_3_DIR);

            // local load context of tunnels
            Map<StorableTunnel, Tunnel> tunnelsContext = new IdentityHashMap<>();
            for (Map.Entry<StorableStructure, List<StorableTunnelResult>> strs : storableTunnels.tunnels.entrySet()) {
                // get structure previously loaded by LoaderController
                Structure structure = context.getObject(strs.getKey(), Structure.class);
                if (structure == null) {
                    // structure may not have been loaded, missing sources or error
                    log.info("Tunnels not loaded. Missing structure " + strs.getKey().name);
                    continue;
                }

                for (StorableTunnelResult str : strs.getValue()) {
                    // restore site for the tunnel result
                    StorableSite storableSite = str.bindingSite;

                    Site site = new Site(structure, storableSite.source);
                    storableSite.getAtoms(structure).forEach(site::addAtom);
                    storableSite.getResidues(structure).forEach(site::addResidue);
                    site.setPosition(storableSite.position);

                    // restore tunnel result from each storable tunnel result
                    TunnelResult tr = new TunnelResult(generateTunnelResultId(), site, str.includedItems);
                    tr.setName(str.name);
                    tr.setCaver3ConfigData(str.caver3ConfigData);
                    tr.setComputationDirectory(str.computationDirectory);
                    if (tr.getComputationDirectory() != null) {
                        // NULL are separated tunnels, which were loaded directly from PDB
                        File localCompDirectory = new File(caver3Dir, tr.getComputationDirectory().getName());
                        tr.setComputationDirectory(localCompDirectory);
                    }
                    tr.setExternalConfigFile(str.externalConfigFile);
                    tr.setFilenames(str.filenames);
                    tr.setLoadedFrames(str.loadedFrames);

                    boolean caver3Reloaded = false;
                    if (str.computationDirectory != null) {
                        // use CAVER 3 to reload its data
                        Caver3 c3 = new Caver3();
                        try {
                            c3.reload(structure, str.computationDirectory, tr);
                            if (tr.getTunnelCount() >= str.tunnels.size()) {
                                caver3Reloaded = true;
                            } else {
                                // when structure name changes, we are not able to get the tunnels using CAVER 3
                                log.warn("Could not reload CAVER 3 results. Structure name changed?");
                            }
                        } catch (Exception ex) {
                            log.warn("Could not reload CAVER 3 results. " + ex.getMessage());
                        }
                    }

                    if (tr.getTunnelCount() > str.tunnels.size()) {
                        // CAVER 3 reloaded all tunnels while some were removed by user
                        tr.getTunnels().removeIf(t -> {
                            return str.tunnels.stream().noneMatch(st -> st.name.equals(t.getName()));
                        });
                    }

                    if (!caver3Reloaded) {
                        // load from WS, computation dir not available or CAVER 3 failed
                        for (StorableTunnel st : str.tunnels) {
                            // restore tunnel from each storable tunnel
                            Tunnel tunnel = new Tunnel(st.id, st.mergedTunnelsPriorities);
                            tunnel.setPriority(st.priority);
                            tunnel.setName(st.name);

                            for (StorableTunnelSnapshot sts : st.tunnelSnapshots) {
                                // restore tunnel snapshot from each storable tunnel snapshot
                                TunnelSnapshot snapshot = new TunnelSnapshot(sts.id, sts.snapshotId);
                                sts.spheres.forEach(snapshot::addSphere);
                                sts.gates.forEach(snapshot::addGate);
                                snapshot.setName(sts.name);
                                snapshot.setFilename(sts.filename);
                                // TODO ask why contactAtoms == null
                                // Ondrej Strnad (8.9.2014): contact atoms are computed on the fly when necessary
                                //   -> there is no need to store them explicitly
                                //                                if (storableSnapshot.contactAtomSerialNumbers != null) {
                                //                                    List<Set<Atom>> contactAtoms = new ArrayList<>();
                                //                                    for (Set<Integer> atomSerialNumbers : storableSnapshot.contactAtomSerialNumbers) {
                                //                                        contactAtoms.add(structure.getAtoms(atomSerialNumbers));
                                //                                    }
                                //                                    snapshot.setContactAtoms(contactAtoms);
                                //                                }
                                // add restored snapshot to its tunnel
                                tunnel.addTunnelSnapshot(snapshot);
                            }

                            // add restored tunnel to its tunnel result
                            tr.addTunnel(tunnel);
                        }
                    }

                    // map storable tunnels to loaded tunnels by CAVER3 id
                    Map<Integer, Tunnel> tunnels = new HashMap<>();
                    for (Tunnel t : tr) {
                        tunnels.put(t.getId(), t);
                    }
                    for (StorableTunnel st : str.tunnels) {
                        // add tunnel to local and global load contexts
                        Tunnel tunnel = tunnels.get(st.id);
                        if (tunnel != null) {
                            tunnelsContext.put(st, tunnel);
                            context.addObject(st, tunnel);
                        } else {
                            log.warn("Could not find reloaded tunnel for a stored tunnel. Id: " + st.id);
                        }
                    }

                    // add tunnel result to the controller
                    addTunnelResult(structure, tr, null);
                    // add tunnel result to the load context
                    context.addObject(str, tr);
                }
            }

            // set active tunnels
            if (storableTunnels.activeTunnels != null) {
                try {
                    clearActiveTunnels();
                    for (StorableTunnel st : storableTunnels.activeTunnels) {
                        Tunnel tunnel = tunnelsContext.get(st);
                        if (tunnel != null) {
                            // tunnel may not have been loaded due to missing structure
                            addActiveTunnel(tunnel);
                        }
                    }
                } catch (Exception ex) {
                    log.warn("Activation of tunnels failed. " + ex.getMessage());
                }
            }
        });

        // set CAVER 3 config
        Caver3.saveConfig(storableTunnels.caverConfig);
    }

    @Override
    public void structureAdded(StructureEvent e) {
        tunnelResults.put(e.getStructure(), new ArrayList<>());
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        removeTunnelResults(new HashSet<>(Arrays.asList(e.getStructure())));
        tunnelResults.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        Structure structure = getSelectedStructure();
        if (structure != null) {
            caver3Params.setEndFrame(structure.getSnapshotCount());
        }
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        Structure structure = getSelectedStructure();
        if (structure != null) {
            caver3Params.setEndFrame(structure.getSnapshotCount());
        }
    }

    private Structure getSelectedStructure() {
        if (structureController.getActiveStructureCount() == 1) {
            return structureController.getFirstActiveStructure();
        }
        return null;
    }

    @Override
    public void siteAdded(Site site) {
        // nothing
    }

    @Override
    public void siteRemoved(Site site) {
        // nothing
    }

    @Override
    public void currentSiteChanged(Site site) {
        log.debug("currentSiteChanged: " + site.toString() + ", " + site.getDescription());
        caver3Params.setSite(site);
    }

    private void updateCaver3ParamsSite() {
        Site site = caver3Params.getSite();
        if (site == null) {
            return;
        }

        log.debug("updateCaver3PramsSite: " + site + ", " + site.getDescription());
        Structure structure = site.getStructure();

        // update residues
        Set<Residue> residues = StructureHelper.findResidues(structure, caver3Params.getStartingResidues());
        site.setResidues(new ArrayList<>(residues));

        // update atoms
        Set<Atom> atoms = StructureHelper.findAtoms(structure, caver3Params.getStartingAtoms().stream()
                .map(i -> i.toString()).collect(Collectors.toSet()));
        site.setAtoms(new ArrayList<>(atoms));

        if (site == siteController.getCurrentSite()) {
            // update current site (fire change event)
            siteController.recalculateCurrentSitePosition();
        }
    }

    public List<Tunnel> getTunnelsToActivate(Tunnel tunnel) {
        if (lastActiveTunnel != null && lastActiveTunnel.getTunnelResult() == tunnel.getTunnelResult()) {
            List<Tunnel> tunnelsToActivate = new ArrayList<>();
            if (tunnel.getPriority() > lastActiveTunnel.getPriority()) {
                for (Tunnel tun : tunnel.getTunnelResult().getTunnels()) {
                    if ((tun.getPriority() > lastActiveTunnel.getPriority()) && (tun.getPriority() <= tunnel.getPriority())) {
                        tunnelsToActivate.add(tun);
                    }
                }
            } else {
                for (Tunnel tun : tunnel.getTunnelResult().getTunnels()) {
                    if ((tun.getPriority() < lastActiveTunnel.getPriority()) && (tun.getPriority() >= tunnel.getPriority())) {
                        tunnelsToActivate.add(tun);
                    }
                }
            }
            return tunnelsToActivate;
        }
        return null;
    }

    public List<TunnelResult> getTunnelsToActivate(TunnelResult result) {
        if (lastActiveTunnelResult != null) {
            List<TunnelResult> tunnelResultsToActivate = new ArrayList<>();
            if (result.getId() > lastActiveTunnelResult.getId()) {
                for (TunnelResult res : getTunnelResults()) {
                    if ((res.getId() > lastActiveTunnelResult.getId()) && (res.getId() <= result.getId())) {
                        tunnelResultsToActivate.add(res);
                    }
                }
            } else {
                for (TunnelResult res : getTunnelResults()) {
                    if ((res.getId() < lastActiveTunnelResult.getId()) && (res.getId() >= result.getId())) {
                        tunnelResultsToActivate.add(res);
                    }
                }
            }
            return tunnelResultsToActivate;
        }
        return null;
    }

//    @Override
//    public void dynamicsStateChanged(Structure structure) {
//        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
//        List<TunnelResult> results = tunnelController.getTunnelResults(structure);
//        int frame = (int) (Math.floor(structure.getCurrentFrame()) % structure.getSnapshotCount());
//
//        if (results != null) {
//            for (TunnelResult tr : results) {
//                bufferResult(structure, tr, frame - 1);
//            }
//        }
//    }
    /**
     * Used for buffering of results.
     *
     * @param struct
     * @param tr
     * @param frame
     *
     * @deprecated It seems that there is no reason to buffer such small data as tunnels.
     */
    @Deprecated
    public static void bufferResult(final Structure struct, final TunnelResult tr, final int frame) {
        if (tr.getComputationDirectory() != null && !tr.getLoadedFrames().contains(frame) && frame > 0) {
            final ProgressHandle ph = ProgressHandleFactory.createHandle(String.format("Loading results from frame %d...", frame));

            RequestProcessor rp = new RequestProcessor("result buffering", 1, true);
            RequestProcessor.Task task = rp.create(new Runnable() {
                @Override
                public void run() {
                    ph.start();
                    try {
                        new Caver3().reload(struct, tr.getComputationDirectory(), tr, frame, BufferedAtomPositions.BUFFER_SIZE, true);
                    } catch (Exception ex) {
                        // TODO log
                        //log.error(ex);
                    }
                    ph.finish();
                }
            });

            task.schedule(0);
            task.waitFinished();
        }
    }

}
