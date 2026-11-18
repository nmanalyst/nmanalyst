package com.caversoft.tunnel.controller;

import caver.ui.CalculationException;
import caver.util.FileOperations;
import com.caversoft.caverapi.caver3.algorithms.NSitesConnection;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.tunnel.util.Caver3OutputDirResolver;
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
import cz.caver.caver2.computation.exceptions.StartingPointOutsideStructureException;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import cz.visitlab.data.AbstractActivityController;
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
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.UserCancelException;
import org.openide.util.lookup.ServiceProvider;
import cz.visitlab.structure.controller.IStructureActivityListener;

/**
 * Manages currently used binding sites and performs tunnel computation.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = TunnelController.class)
@WorkspaceMember(uuid = "bc12d7ef-3577-4f99-b307-d9647847162f", dependecies = {"com.caversoft.loader.LoaderController"})
public class TunnelController extends AbstractActivityController<Tunnel> implements StructureListener, IStructureActivityListener, SiteListener, WorkspaceListener {

//==============================================================================
// Factory
//==============================================================================
    /**
     * Returns a default instance of this controller using the lookup API.
     *
     * @return the default instance of this controller
     */
    public final static TunnelController getDefault() {
        return Lookup.getDefault().lookup(TunnelController.class);
    }

//==============================================================================
// AbstractDataController
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * Not yet used.
     */
    @Override
    protected void onActiveDataItemAdded(Tunnel item) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * Not yet used.
     */
    @Override
    protected void onActiveDataItemAdded(List<Tunnel> items) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * Not yet used.
     */
    @Override
    protected void onActiveDataItemRemoved(Tunnel item) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * Not yet used.
     */
    @Override
    protected void onActiveDataItemRemoved(List<Tunnel> items) {
    }

//==============================================================================
// Methods (Remove / Add)
//==============================================================================
    /**
     * Removes the specified tunnel.
     *
     * @param tunnel the tunnel to remove
     */
    public void removeTunnel(Tunnel tunnel) {
        Structure structure = tunnel.getStructure();
        TunnelResult result = tunnel.getTunnelResult();

        // removes the tunnel from the tunnel result
        result.removeTunnel(tunnel);
        tunnel.markedAsRemoved();

        // removes the tunnel from the active items
        if (activeDataItems.contains(tunnel)) {
            removeActiveTunnel(tunnel);
            if (lastActiveTunnel == tunnel) {
                lastActiveTunnel = null;
            }
        }

        // notifies listeners that the tunnel was removed
        fireTunnelRemoved(structure, result, tunnel);

        // if the tunnel result is empty, removes the whole tunnel result
        // TODO: investigate if we need to fire the tunnel removed event above in cases when the result will be removed
        if (result.getTunnelCount() == 0) {
            removeTunnelResult(structure, result);
        }
    }

    /**
     * Removes the tunnel result from the specified structure.
     *
     * @param structure the structure from which the tunnel result will be
     * removed
     * @param result the tunnel result to remove
     */
    public void removeTunnelResult(Structure structure, TunnelResult result) {
        if (tunnelResults.get(structure) != null) {
            tunnelResults.get(structure).remove(result);
            result.markedAsRemoved();

            // removes the tunnel result parameters
            if (resultParams.containsKey(result)) {
                resultParams.remove(result);
            }

            for (Tunnel tunnel : result.getTunnels()) {
                if (activeDataItems.contains(tunnel)) {
                    removeActiveTunnel(tunnel);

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

    /**
     * Removes all tunnel results from the specified collection of structures.
     * <p>
     * The method internally calls {@link #removeTunnelResults(Structure)}
     *
     * @param structures the collection of structures from which all tunnel
     * results will be removed
     */
    public void removeTunnelResults(Collection<Structure> structures) {
        structures.forEach(this::removeTunnelResults);
    }

    /**
     * Removes all tunnel results from the specified structure.
     *
     * @param structure the structure from which all tunnel results will be
     * removed
     */
    public void removeTunnelResults(Structure structure) {
        if (tunnelResults.get(structure) != null) {
            new ArrayList<>(tunnelResults.get(structure)) // tunnelResults will be modified
                    .forEach(tunnelResult -> {
                        removeTunnelResult(structure, tunnelResult);
                    });
        }
    }

//==============================================================================
// NOT CLEANED
//==============================================================================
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
    private Tunnel lastActiveTunnel;
    /**
     * Residue types included into tunnel computation (eg. HOH - water, AA -
     * amino acids, ...).
     */
    private Set<String> includedResidueTypes;
    private Set<String> includedResidues;
    private Caver3Params caver3Params = new Caver3Params();

    private Map<TunnelResult, Caver3Params> resultParams = new HashMap<>();
    private File lastComputationDirectory = null;

    private volatile boolean isGlobalLoadingFromWorkspace = false;

    public TunnelController() {
        tunnelEventListeners = new ArrayList<>();
        tunnelGraphSelectionListeners = new ArrayList<>();
        tunnelResultIdCounter = MIN_TUNNEL_RESULT_ID;
        tunnelIdCounter = MIN_TUNNEL_ID;
        tunnelResults = new HashMap<>();
        activeTunnelResults = new HashSet<>();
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

    public int getTunnelResultIdCounter() {
        return tunnelResultIdCounter;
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
     * Returns all channel sets (= set of tunnels obtained by single
     * computation) belonging to the structure.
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
     * Gets the set of residues included into tunnel computation - detailed
     * option was selected.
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
     * Eliminates atoms of currently activeDataItems structure given by
     * currently selected activeDataItems binding site and according to items
     * included into computation.
     *
     * @return eliminated list of atoms
     */
    public Set<Atom> getIncludedAtoms() {
        Set<Atom> atoms = getIncludedAtoms(siteController.getCurrentSite().getStructure(), includedResidueTypes);
        atoms.addAll(getIncludedAtoms(siteController.getCurrentSite().getStructure(), includedResidues));

        return atoms;
    }

    /**
     * Eliminates atoms of structure given by activeDataItems binding site and
     * according to items included into computation.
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
     * Returns list of included atoms for given tunel, considering selection of
     * included residues in the time of computation of given tunnel.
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
     * Surrounding residues are computed only when the detected tunnels count is
     * not too high. See {@link Caver3#compute}.
     *
     * @param result
     * @param structure
     * @param snapIds
     * @param params
     *
     * @return {@code true} if surrounding residues were computed, {@code false}
     * otherwise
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
     * Surrounding residues will always be computed. Trajectory visualization
     * will not be computed.
     *
     * @param structure structure
     * @param tunnelResultId tunnel result ID
     * @param params CAVER 3 params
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

    /**
     * Checks whether there are some tunnels activeDataItems.
     *
     * @return {@code true} if there are some activeDataItems tunnels;
     * {@code false} otherwise
     */
    public boolean hasActiveTunnels() {
        return !activeDataItems.isEmpty();
    }

    public Set<Tunnel> getActiveTunnels(TunnelResult result) {
        Set<Tunnel> selectedTunnels = new HashSet<>();
        for (Tunnel t : activeDataItems) {
            if (t.getTunnelResult().equals(result)) {
                selectedTunnels.add(t);
            }
        }

        return selectedTunnels;
    }

    public void addActiveTunnels(TunnelResult result) {
        activeDataItems.addAll(result.getTunnels());
        lastActiveTunnel = result.getTunnels().get(result.getTunnelCount() - 1);
        fireActiveTunnelsChangedEvent(result, lastActiveTunnel);
    }

    public void setActiveTunnels(TunnelResult result) {
        activeDataItems.clear();
        addActiveTunnels(result);
    }

    public void addActiveTunnel(Tunnel tunnel) {
        if (!activeDataItems.contains(tunnel)) {
            activeDataItems.add(tunnel);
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
        activeDataItems.clear();
        activeDataItems.add(tunnel);
//        if (tunnel.getStructure() != lastActiveTunnel.getStructure()) {
//            structureController.removeActiveStructure(structureController.getStructure(lastActiveTunnel.getStructure()));
//        }
        lastActiveTunnel = tunnel;
        fireActiveTunnelsChangedEvent(tunnel.getTunnelResult(), tunnel);
    }

    public void removeActiveTunnel(Tunnel tunnel) {
        activeDataItems.remove(tunnel);
        if (tunnel == lastActiveTunnel) {
            lastActiveTunnel = null;
        }
        fireActiveTunnelsChangedEvent(tunnel.getTunnelResult(), tunnel);
    }

    public void removeActiveTunnels(TunnelResult result) {
        for (Tunnel tunnel : result.getTunnels()) {
            activeDataItems.remove(tunnel);
            if (tunnel == lastActiveTunnel) {
                lastActiveTunnel = null;
            }
        }
        fireActiveTunnelsChangedEvent(null, null);
    }

    public void setActiveTunnels(Structure structure) {
        activeDataItems.clear();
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
                    if (activeDataItems.contains(t)) {
                        removeActiveTunnel(t);
                    } else {
                        addActiveTunnel(t);
                    }
                }
            }
        }
    }

    public void clearActiveTunnels() {
        activeDataItems.clear();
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
     * Event Listeners Management
     * ************************************************************************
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
     * Lets all the registered listeners know, that tunnels have been computed
     * or recomputed.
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
     * Lets all the registered listeners know, that a set of channels has been
     * removed.
     *
     * @param structure
     * @param result
     * @param channel
     */
    private void fireTunnelResultRemoved(Structure structure, TunnelResult result, Tunnel tunnel) {
        if (!tunnelEventListeners.isEmpty()) {
            TunnelEvent event = new TunnelEvent(this, structure, result, tunnel, null);
            for (int i = 0; i < tunnelEventListeners.size(); i++) {
                TunnelListener listener = tunnelEventListeners.get(i);
                listener.tunnelResultRemoved(event);
                // a listener may unregister itself here (a TunnelPanel of the removed tunnel or result does): the
                // next listener has then moved to index i and must not be skipped
                if (i < tunnelEventListeners.size() && tunnelEventListeners.get(i) != listener) {
                    i--;
                }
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
                TunnelListener listener = tunnelEventListeners.get(i);
                listener.tunnelRemoved(event);
                // a listener may unregister itself here (a TunnelPanel of the removed tunnel or result does): the
                // next listener has then moved to index i and must not be skipped
                if (i < tunnelEventListeners.size() && tunnelEventListeners.get(i) != listener) {
                    i--;
                }
            }
        }
    }

    /**
     * Lets all the registered listeners know, that activeDataItems tunnels have
     * been changed.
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
     * Lets all the registered listeners know, that tunnels have been added to
     * graphs.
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
     * Lets all the registered listeners know, that a set of channels has been
     * removed from graphs.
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

    /**
     * Decides whether a tunnel's snapshots have to be written into the
     * workspace.
     * <p>
     * Snapshots of a CAVER 3 result are normally NOT saved: only the CAVER 3
     * output directory is copied, and the geometry is rebuilt from it on load.
     * That does not hold once an NMA trajectory sweep has replaced the tunnel's
     * snapshot list - the swept geometry exists nowhere on disk, so it has to
     * travel with the workspace.
     *
     * @param tr the tunnel result owning the tunnel
     * @param t the tunnel
     * @return true when the tunnel's snapshots must be persisted
     */
    public static boolean shouldPersistSnapshots(TunnelResult tr, Tunnel t) {
        // Tunnels without a CAVER 3 output directory have nothing to be rebuilt
        // from, so they have always been saved in full.
        if (tr == null || tr.getComputationDirectory() == null) {
            return true;
        }
        // CAVER 3 tunnel: persist only when a sweep replaced its geometry.
        return t != null && t.isSnapshotsFromTrajectorySweep();
    }

    /**
     * Restores the stored snapshots of a storable tunnel onto a tunnel,
     * replacing whatever snapshots it currently holds.
     *
     * @param st the storable tunnel holding the snapshots
     * @param tunnel the tunnel to restore them onto
     */
    public static void restoreSnapshots(StorableTunnel st, Tunnel tunnel) {
        tunnel.getTunnelSnapshots().clear();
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
            // add restored snapshot to its tunnel
            tunnel.addTunnelSnapshot(snapshot);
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

        // The run folders the save records but cannot find (a load that did not find them, or folders removed since):
        // the user says once, before anything is written, whether to save without them
        Set<TunnelResult> missingRuns = caver3Results.stream()
                .filter(tr -> !tr.getComputationDirectory().isDirectory())
                .collect(Collectors.toSet());
        if (!missingRuns.isEmpty()) {
            List<String> runs = missingRuns.stream()
                    .map(tr -> tr.getName() + " of " + tr.getStructure().getName()
                    + " (" + tr.getComputationDirectory().getAbsolutePath() + ")")
                    .sorted()
                    .collect(Collectors.toList());
            if (!saveWithoutMissingRuns(runs)) {
                throw new UserCancelException("Saving cancelled: the CAVER output folders of "
                        + String.join(", ", runs) + " are missing");
            }
            log.warn("Saving the workspace without the CAVER output of " + String.join(", ", runs)
                    + ": its folders are missing");
        }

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

                    // copy CAVER 3 results to temp out directory (a missing folder has nothing to copy: the user chose
                    // to save without it)
                    File tmpOutDir = FileOperations.safeSub(tmpCaver3DataDir, outDirName);
                    if (!missingRuns.contains(tr)) {
                        try {
                            FileUtils.copyDirectory(outDir, tmpOutDir);
                        } catch (IOException ex) {
                            log.error("Failed to save tunnels " + tr.getName() + " in structure " + structureName, ex);
                        }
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
                    if (shouldPersistSnapshots(tr, t)) {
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

        // save activeDataItems tunnels
        storableTunnels.activeTunnels = new HashSet<>();
        for (Tunnel tunnel : getActiveDataItems()) {
            StorableTunnel storableTunnel = tunnelsContext.get(tunnel);
            storableTunnels.activeTunnels.add(storableTunnel);
        }

        return storableTunnels;
    }

    /** The answer that saves a workspace without the CAVER output of the runs whose folders are missing. */
    private static final String SAVE_WITHOUT_MISSING_RUNS = "Save without them";

    /**
     * Asks once whether to save the workspace without the CAVER output of the named runs, whose folders are missing:
     * true to save without it, false to cancel the save. Asked from the save's thread; the dialog shows on the event
     * thread.
     */
    private static boolean saveWithoutMissingRuns(List<String> runs) {
        String message = (runs.size() == 1
                ? "The CAVER output folder of this tunnel computation is missing:"
                : "The CAVER output folders of these tunnel computations are missing:")
                + "\n\n" + String.join("\n", runs)
                + "\n\nThe workspace can be saved without it: the tunnels are saved, but a later load cannot rebuild"
                + " their shapes from CAVER's output. Or the save can be cancelled.";
        NotifyDescriptor question = new NotifyDescriptor(message, "CAVER output missing",
                NotifyDescriptor.DEFAULT_OPTION, NotifyDescriptor.WARNING_MESSAGE,
                new Object[]{SAVE_WITHOUT_MISSING_RUNS, NotifyDescriptor.CANCEL_OPTION}, NotifyDescriptor.CANCEL_OPTION);
        return SAVE_WITHOUT_MISSING_RUNS.equals(DialogDisplayer.getDefault().notify(question));
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableTunnels storableTunnels = (StorableTunnels) data;

        resetTunnelResultIdGenerator();
        resetTunnelIdGenerator();

        // Now proceed with the actual processing using local variables
        setGlobalLoadingFromWorkspace(true); // Set flag now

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
                    if (strs.getKey() != null) {
                        log.info("Tunnels not loaded. Missing structure " + strs.getKey().name);
                    } else {
                        // sets saved with no structure (closed before the save): not loaded, said once per set
                        for (StorableTunnelResult lost : strs.getValue()) {
                            String said = "Tunnel set " + lost.name + " was not loaded: its structure is not in the workspace file.";
                            log.warn(said);
                            org.openide.awt.StatusDisplayer.getDefault().setStatusText(said);
                        }
                    }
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
                        // NULL are separated tunnels, which were loaded directly from PDB.
                        // A load reads a CAVER run only from its own copy, extracted from the workspace's data to
                        // caver3Dir/<name>_<this load's time suffix>, on every machine: the folder the workspace
                        // recorded is never read or written by a load, and later residue or bottleneck runs use the
                        // same copy. Without a copy (saved without the run) the tunnels come from the stored state.
                        File loadCopy = Caver3OutputDirResolver.loadCopy(caver3Dir, str.computationDirectory,
                                context.getObject(LoadContext.class, String.class));
                        if (loadCopy != null) {
                            tr.setComputationDirectory(loadCopy);
                        }
                    }
                    tr.setExternalConfigFile(str.externalConfigFile);
                    tr.setFilenames(str.filenames);
                    tr.setLoadedFrames(str.loadedFrames);

                    boolean caver3Reloaded = false;
                    if (str.computationDirectory != null) {
                        File reloadDir = tr.getComputationDirectory();
                        // Only invoke CAVER 3 when the config is actually present; this
                        // avoids Caver3.reload popping a blocking "Select a config.txt"
                        // file chooser during workspace load. If absent, fall through to
                        // restoring the tunnels from the saved workspace state below.
                        // CAVER 3 reloads only from this load's copy, never from the recorded folder.
                        boolean configPresent = reloadDir != null && !reloadDir.equals(str.computationDirectory)
                                && reloadDir.isDirectory()
                                && (new File(reloadDir, Caver3.CONFIG_FILE).exists()
                                || (str.externalConfigFile != null && str.externalConfigFile.exists()));
                        if (configPresent) {
                            // use CAVER 3 to reload its data
                            Caver3 c3 = new Caver3();
                            try {
                                c3.reload(structure, reloadDir, tr);
                                if (tr.getTunnelCount() >= str.tunnels.size()) {
                                    caver3Reloaded = true;
                                } else {
                                    // when structure name changes, we are not able to get the tunnels using CAVER 3
                                    log.warn("Could not reload CAVER 3 results. Structure name changed?");
                                }
                            } catch (Exception ex) {
                                log.warn("Could not reload CAVER 3 results. " + ex.getMessage());
                            }
                        } else {
                            log.info("CAVER 3 output not found for tunnel result '" + str.name
                                    + "'; restoring tunnels from workspace state.");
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

                            restoreSnapshots(st, tunnel);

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
                            // The marker round-trips regardless of the branch above, so a
                            // reloaded swept tunnel re-saves its geometry on the next save.
                            tunnel.setSnapshotsFromTrajectorySweep(st.snapshotsFromTrajectorySweep);
                            if (caver3Reloaded && !st.tunnelSnapshots.isEmpty()) {
                                // CAVER 3 rebuilt this tunnel from its output directory,
                                // which knows nothing of an NMA trajectory sweep. The
                                // stored set is the full swept geometry (the sweep replaces
                                // the snapshot list wholesale, it is not a delta), so it
                                // supersedes the rebuilt one.
                                restoreSnapshots(st, tunnel);
                                log.info("Restored " + tunnel.getTunnelSnapshotCount()
                                        + " swept snapshots for CAVER 3 tunnel " + tunnel.getName());
                            }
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

            setGlobalLoadingFromWorkspace(false); // Reset flag after update

            // set activeDataItems tunnels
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

    public boolean isGlobalLoadingFromWorkspace() {
        return isGlobalLoadingFromWorkspace;
    }

    public void setGlobalLoadingFromWorkspace(boolean loading) {
        this.isGlobalLoadingFromWorkspace = loading;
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
        if (structureController.getActiveDataItemsCount() == 1) {
            return structureController.getFirstActiveDataItem();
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
     * @deprecated It seems that there is no reason to buffer such small data as
     * tunnels.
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
