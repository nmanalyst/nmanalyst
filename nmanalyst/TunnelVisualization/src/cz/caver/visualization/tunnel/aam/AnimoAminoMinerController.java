package cz.caver.visualization.tunnel.aam;

import caver.api.io.ResidueEntry;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3CalculationSettingsBuilder;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.caverapi.caver3.api.parsers.StatisticsParser;
import com.caversoft.statistics.StatisticsCalculator;
import com.caversoft.statistics.gui.StatisticsHelper;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.model.StorableTunnel;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.visitlab.core.controller.progress.ListenableRunnable;
import cz.caver.visualization.tunnel.gui.StructureTunnelProviderController;
import cz.caver.visualization.tunnel.TunnelDataType;
import cz.caver.visualization.tunnel.aam.data.AnimoAminoMinerDataItem;
import cz.caver.visualization.tunnel.aam.data.AnimoAminoMinerDataset;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataItem;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataset;
import cz.caver.visualization.tunnel.aam.gui.GraphCursor;
import cz.caver.visualization.tunnel.molecollar.MoleCollarController;
import cz.caver.visualization.tunnel.molecollar.MoleCollarDataItem;
import cz.caver.visualization.tunnel.molecollar.MoleCollarDataset;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import cz.caver.visualization.tunnel.properties.ResidueInfluenceProperty;
import cz.caver.visualization.tunnel.properties.ResiduePositionAlongTunnelProperty;
import cz.caver.visualization.tunnel.properties.TunnelIDProperty;
import cz.caver.visualization.tunnel.properties.TunnelLengthProperty;
import cz.caver.visualization.tunnel.properties.TunnelMaxSphereRadiusProperty;
import cz.caver.visualization.tunnel.workspace.StorableAnimoAminoMinerSettings;
import cz.caver.visualization.workspace.old.StorableDataset;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.collections.CollectionUtils;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import net.tascalate.concurrent.Promise;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * The {@code AnimoAminoMinerController} controller is responsible for storing
 * data and various settings needed for AnimoAmimoMiner visualization.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = AnimoAminoMinerController.class)
@WorkspaceMember(uuid = "042f7eea-db63-4c52-97b4-b5a184176693", dependecies = {"com.caversoft.tunnel.controller.TunnelController"})
public class AnimoAminoMinerController extends StructureTunnelProviderController implements WorkspaceListener {

    public Map<Tunnel, AnimoAminoMinerDataset> precomputedDatasets = new HashMap<>();

    /**
     * Returns the instance of this controller using the default lookup API.
     *
     * @return instance of this controller
     */
    public final static AnimoAminoMinerController getDefault() {
        return Lookup.getDefault().lookup(AnimoAminoMinerController.class);
    }
    /**
     * The buffer that stores already computed abstract representation of a
     * tunnel.
     */
    //private final HashMap<Tunnel, AbstractTunnel> tunnels;
    /**
     * The map of cursors and linked MoleCollar visualization.
     */
    protected final Map<GraphCursor, MoleCollarController> cursors = new HashMap<>();

    /**
     * Constructs an {@code AnimoAminoMiner} controller with default values.
     * Among others it also registers all required properties.
     */
    public AnimoAminoMinerController() {
        super(1);
        // Adds a new cursor at the begining - it should be invisible. TODO: consider to move somewhere else.
        MoleCollarController molecollarController = Lookup.getDefault().lookup(MoleCollarController.class);
        cursors.put(new GraphCursor(), molecollarController);

        // Registeres new properties for the amino acids explorer part.
        propertyController.registerProperty(AAMPropertyID.RESIDUE_INFLUENCE, new ResidueInfluenceProperty());
        propertyController.registerProperty(AAMPropertyID.TUNNEL_LENGTH, new TunnelLengthProperty());
        propertyController.registerProperty(AAMPropertyID.TUNNEL_MAXRADIUS, new TunnelMaxSphereRadiusProperty());
        propertyController.registerProperty(AAMPropertyID.TUNNEL_ID,new TunnelIDProperty());
        propertyController.registerProperty(AAMPropertyID.RESIDUE_POSITION,new ResiduePositionAlongTunnelProperty());
    }

    /**
     * Computes a tunnel graphs for a specified set of tunnels on a separate
     * thread.
     *
     * @param tunnels the set of tunnels for which the new graph should be
     * computed
     *
     * @throws IllegalArgumentException if {@code tunnels} is {@code null}
     */
    public Promise<Void> compareAsync(Set<Tunnel> tunnels) {
        Assert.nonEmpty(tunnels, "tunnels");

        Structure s = tunnels.stream()
                .findAny().get()
                .getStructure();

        int workunits = tunnels.size() * s.getKeyframeCount();

        ListenableRunnable runnable = new ListenableRunnable(workunits) {
            @Override
            public void run() throws InterruptedException {
                AnimoAminoMinerDataset mergedDataset = new AnimoAminoMinerDataset();

                for (Tunnel tunnel : tunnels) {
                    if (!precomputedDatasets.containsKey(tunnel)) {
                        List<AnimoAminoMinerDataItem> dataItems = compute(tunnel, this::progress);

                        AnimoAminoMinerDataset dataset = new AnimoAminoMinerDataset();
                        dataset.addDataItems(dataItems);

                        precomputedDatasets.put(tunnel, dataset);
                    } else {
                        // dataset is already computed
                        progress(tunnel.getStructure().getKeyframeCount());
                    }
                    mergedDataset.addDataItems(precomputedDatasets.get(tunnel).getDataItems());
                }

                resetCursors();

                setDataset(TunnelDataType.AAM, mergedDataset);
            }
        };

        MoleCollarController.getDefault().clearDataset(TunnelDataType.MC);

        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask("Computing AnimoAminoMiner visualization.", runnable)
                .thenApply(r -> null);
    }

    /**
     * Computes a tunnel graph for a specified tunnel on a separate thread.
     *
     * @param tunnel the tunnel for which the new graph should be computed
     *
     * @throws IllegalArgumentException if {@code tunnel} is {@code null}
     */
    public Promise<Void> computeAsync(Tunnel tunnel) throws IllegalArgumentException {
         Assert.nonNullArgument(tunnel, "tunnel");

        ListenableRunnable runnable = new ListenableRunnable(tunnel.getStructure().getKeyframeCount()) {
            @Override
            public void run() throws InterruptedException {
                List<AnimoAminoMinerDataItem> dataItems = compute(tunnel, this::progress);

                AnimoAminoMinerDataset dataset = new AnimoAminoMinerDataset();
                dataset.addDataItems(dataItems);

                resetCursors();

                precomputedDatasets.put(tunnel, dataset);
                setDataset(TunnelDataType.AAM, dataset);
            }
        };

        MoleCollarController.getDefault().clearDataset(TunnelDataType.MC);

        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask("Computing AnimoAminoMiner visualization.", runnable)
                .thenApply(r -> null);
    }

    /**
     * Computes a tunnel graph for a specified tunnel on a current thread. This
     * is used for workspace loading.
     *
     * @param tunnel the tunnel for which the new graph should be computed
     *
     * @throws IllegalArgumentException if {@code tunnel} is {@code null}
     */
    public void computeSync(Tunnel tunnel) throws IllegalArgumentException {
         Assert.nonNullArgument(tunnel, "tunnel");

        List<AnimoAminoMinerDataItem> dataItems;
        try {
            dataItems = compute(tunnel, null);

            AnimoAminoMinerDataset dataset = new AnimoAminoMinerDataset();
            dataset.addDataItems(dataItems);

            resetCursors();

            precomputedDatasets.put(tunnel, dataset);
            setDataset(TunnelDataType.AAM, dataset);

            MoleCollarController.getDefault().clearDataset(TunnelDataType.MC);
        } catch (InterruptedException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /**
     * The actual synchronous implementation of the graph computation for one
     * tunnel.
     *
     * @param tunnel the tunnel for which the new graph should be computed
     *
     * @return the list of computed data items
     *
     * @throws InterruptedException when the computation is cancelled
     */
    private List<AnimoAminoMinerDataItem> compute(Tunnel tunnel, Consumer<Integer> progress) throws InterruptedException {
        List<AnimoAminoMinerDataItem> result = new ArrayList<>();

        for (int keyframe = 0; keyframe < tunnel.getStructure().getKeyframeCount(); keyframe++) {
            // Support for cancellation
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }

            if (progress != null) {
                progress.accept(1 /*keyframe*/);
            }

            TunnelSnapshot snapshot = tunnel.getTunnelSnapshotById(keyframe);
            if (snapshot == null) {
                // Tunnel was not detected in the snapshot.
                continue;
            }

            // Pharses the config.txt if possible
            Caver3Params params = null;
            if (tunnel.getTunnelResult().getCaver3SettingsData() != null) {
                params = Caver3CalculationSettingsBuilder.convert(
                        Caver3CalculationSettingsBuilder.read(tunnel.getTunnelResult().getCaver3SettingsData()));
            }

            // Pharses the residues.txt if possible
            File dir = tunnel.getTunnelResult().getComputationDirectory();
            Set<Residue> residues = new HashSet<>();
            if (dir != null) {
                File residuesFile = new File(dir.getAbsolutePath() + File.separator + File.separator + Caver3.RESIDUES_FILE);
                if (residuesFile.exists()) {
                    List<ResidueEntry> entries = StatisticsParser.parseResidueEntries(dir, tunnel.getTunnelResult());

                    entries.forEach((entry) -> {
                        residues.addAll(tunnel.getStructure().findResidues(entry.getResChainIdef()));
                    });
                }
            }

            // Determines the atoms that will be used to compute contact atoms
            final List<Atom> atoms = new ArrayList<>();
            if (residues.isEmpty()) {
                if (params == null || (params.getIncludedResidueTypes().isEmpty() && params.getExcludedAtoms().isEmpty())) {
                    // no settings, use only AA
                    tunnel.getStructure().getAtoms().stream()
                            .filter((atom) -> (atom.getResidue().isAminoAcid()))
                            .forEach((atom) -> {
                                atoms.add(atom);
                            });

                } else {
                    // we have config.txt to filter residues
                    for (Atom atom : tunnel.getStructure().getAtoms()) {
                        boolean excluded = false;
                        // exclusion first - todo handle exlusion of AA_20?
                        for (String residueType : params.getExcludedResidueTypes()) {
                            if (!"AA".equals(residueType) && atom.getResidue().getIdentifier().contains(residueType)) {
                                excluded = true;
                                break;
                            }
                        }

                        // check for inclusion
                        if (!excluded) {
                            // checks for amino acids
                            if (params.getIncludedResidueTypes().contains("AA") && atom.getResidue().isBase20AminoAcid()) {
                                atoms.add(atom);
                                continue;
                            }

                            // check for other types
                            for (String residueType : params.getIncludedResidueTypes()) {
                                if (!"AA".equals(residueType) && atom.getResidue().getIdentifier().contains(residueType)) {
                                    atoms.add(atom);
                                    break;
                                }
                            }
                        }
                    }
                }
            } else {
                // if we have the residues computed from caver computation, we will use only these
                residues.forEach((residue) -> {
                    atoms.addAll(residue.getAtoms());
                });
            }
            snapshot.setContactAtoms(StatisticsCalculator.getContactAtoms(snapshot, atoms));

            // The residues by sphere.
            List<Set<Residue>> residuesBySphere = StatisticsHelper.getSurroundingResiduesInSnapshot(snapshot);

            // Residues lookup table.
            Map<Residue, TunnelLiningResidueDataItem> residuesLookupTable = new HashMap<>();
            // The converted set of residues with corresponding sphere indices.
            Map<TunnelLiningResidueDataItem, ArrayList<Integer>> liningResidues = new HashMap<>();
            for (int sphereIndex = 0; sphereIndex < snapshot.getSphereCount(); sphereIndex++) {
                for (Residue residue : residuesBySphere.get(sphereIndex)) {
                    if (!residuesLookupTable.containsKey(residue)) {
                        residuesLookupTable.put(residue, new TunnelLiningResidueDataItem(residue, tunnel));
                    }
                    CollectionUtils.addToMapOfArrayLists(liningResidues, residuesLookupTable.get(residue), sphereIndex);
                }
            }

            result.add(new AnimoAminoMinerDataItem(tunnel, keyframe, liningResidues));
        }

        return result;
    }

    /**
     * Sets a new active tunnel.
     *
     * @param tunnel the new tunnel
     * @param notify if {@code false} the onActiveTunnelChanged event will not
     * be fired
     */
    @Override
    public void setActiveTunnel(Tunnel tunnel) {
        super.setActiveTunnel(tunnel);
        setDataset(TunnelDataType.AAM, precomputedDatasets.get(tunnel));
        MoleCollarController.getDefault().clearDataset(TunnelDataType.MC);

        // Hides cursors.
        resetCursors();
    }

    /**
     * Returns an abstract representation of a tunnel corresponding to a given
     * tunnel.
     *
     * @return the active abstract representation of a tunnel
     */
    //public AbstractTunnel getAbstractTunnel(Tunnel tunnel) {
    //    return tunnels.get(tunnel);
    //}
    /**
     * Returns a list of all abstract residues representing the same amino acid
     * as a given abstract residue from other compute tunnels.
     *
     * @param residue TODO
     * @return the list of all found abstract residues
     */
    /*public List<AbstractResidue> getOtherTunnelsIntances(ResidueDataItem residue) {
        List<AbstractResidue> instances = new ArrayList<>();
        for (AbstractTunnel tunnel : tunnels.values()) {
            if (!tunnel.getTunnel().equals(((RGraphResidue) residue).getTunnel().getTunnel())) {
                ResidueDataItem instance = tunnel.getAbstractResidue(residue.getResidue());
                if (instance != null) {
                    instances.add(instance);
                }
            }
        }
        return instances;
    }*/
    /**
     * Recomputes the set of active residues based on the currently set filters.
     */
    /*private void refreshActiveResiduesUsingFilters() {
        for (AbstractTunnel tunnel : tunnels.values()) {
            tunnel.refreshActiveResiduesUsingFilters();
        }
    }*/
    /**
     * Returns {@code true} if there is a pending MoleCollar computation or
     * {@code false} otherwise.
     * <p>
     * TODO implement for more cursors
     *
     * @return {@code true} if there is a pending computation, {@code false}
     * otherwise
     */
    public boolean isMoleCollarComputationPending() {
        // FIXME the following code assumes there is only ONE cursor
        return MoleCollarController.getDefault().isComputationPending();
    }

    /**
     * Cancels a pending MoleCollar computation if any.
     * <p>
     * TODO implement for more cursors
     */
    public void cancelMoleCollarComputation() {
        // FIXME the following code assumes there is only ONE cursor
        MoleCollarController.getDefault().cancelComputation();
    }

    /**
     * Returns whether MoleCollar data is present.
     * <p>
     * TODO implement for more cursors
     *
     * @return {@code true} if MoleCollar data is present, {@code false}
     * otherwise
     */
    public boolean isMoleCollarDataPresent() {
        // FIXME the following code assumes there is only ONE cursor
        MoleCollarDataset dataset = MoleCollarController.getDefault().getDataset(TunnelDataType.MC);
        return dataset != null && !dataset.isEmpty();
    }

    /**
     * When invoked a MoleCollar visualization associated with a specified
     * cursor will be recomputed.
     *
     * @param cursor the cursor for which the MoleCollar should be recomputed
     * @param blocking the flag determining whether the MoleCollar computation
     * will be blocking
     *
     * @throws IOException when making of {CAVER_HOME}/tunnel_surfaces dir
     * failed
     */
    public void recomputeMoleCollar(GraphCursor cursor, boolean blocking) throws IOException {
        AnimoAminoMinerDataset AAMDataset = getDataset(TunnelDataType.AAM);
        if (AAMDataset != null && !AAMDataset.isEmpty()) {

            Map<Integer, Integer> sphereIndexesByKeyframe = new HashMap<>();
            Map<Integer, Set<TunnelLiningResidueDataItem>> residuesByKeyframe = new HashMap<>();
            getCursorIntersections(cursor, sphereIndexesByKeyframe, residuesByKeyframe);

            if (!blocking) {
                cursors.get(cursor).compute(activeTunnel, residuesByKeyframe, sphereIndexesByKeyframe);
            } else {
                List<MoleCollarDataItem> items = new ArrayList<>();
                try {
                    cursors.get(cursor).compute(activeTunnel, residuesByKeyframe, sphereIndexesByKeyframe).get();
                } catch (InterruptedException | ExecutionException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
    }

    /**
     * Returns a set of sphere indices and residues intersecting a given cursor.
     *
     * @param cursor the cursor for which the intersections should be computed
     * @param sphereIndexesByKeyframe it will contain the computed sphere
     * indices at the end of this method
     * @param residuesByKeyframe it will contain the computed residues at the
     * end of this method
     */
    public void getCursorIntersections(GraphCursor cursor, Map<Integer, Integer> sphereIndexesByKeyframe, Map<Integer, Set<TunnelLiningResidueDataItem>> residuesByKeyframe) {
        AnimoAminoMinerDataset dataset = getDataset(TunnelDataType.AAM);
        TunnelLiningResidueDataset uniqueResidues = dataset.getTunnelLiningResidueDataset();
        dataset.getDataItems().forEach((dataItem) -> {
            int sphereIndex = dataItem.getSphereIndexWithinDistance(cursor.getValue());
            sphereIndexesByKeyframe.put(dataItem.getKeyframe(), sphereIndex);

            Set<TunnelLiningResidueDataItem> residues = new HashSet<>();
            uniqueResidues.getDataItems().forEach((residue) -> {
                List<Integer> sphereIndices = dataItem.getSphereIndices(residue);
                if (sphereIndices.contains(sphereIndex)) {
                    residues.add(residue);
                }
            });
            residuesByKeyframe.put(dataItem.getKeyframe(), residues);
        });
    }

    /**
     * Returns a set of all registered cursors.
     *
     * @return the set of cursors
     */
    public Set<GraphCursor> getCursors() {
        return cursors.keySet();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the precomputed datasets will be pruned.
     */
    @Override
    public void tunnelRemoved(TunnelEvent e) {
        precomputedDatasets.remove(e.getTunnel());
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the precomputed datasets will be pruned.
     */
    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        e.getTunnelResult().getTunnels().forEach((tunnel) -> {
            precomputedDatasets.remove(tunnel);
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void clear() {
        clearDataset(TunnelDataType.AAM);
    }

    /**
     * Resets the value of all cursors to default value.
     */
    private void resetCursors() {
        cursors.keySet().forEach((cursor) -> {
            cursor.setValue(GraphCursor.INVALID_VALUE);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * Stores the current AnimoAminoMiner settings.
     */
    @Override
    public Object save(SaveContext context) throws Exception {
        StorableAnimoAminoMinerSettings storableSettings = new StorableAnimoAminoMinerSettings();

        // Stores the currently active tunnel.
        StorableTunnel storableActiveTunnel = context.getStorable(activeTunnel, StorableTunnel.class);
        if (precomputedDatasets.containsKey(activeTunnel)) {
            storableSettings.activeTunnel = Optional.of(storableActiveTunnel);
        }

        // Stores all precomputed tunnels and their respective datasets.
        Map<StorableTunnel, StorableDataset> datasets = new HashMap<>();
        precomputedDatasets.keySet().forEach((tunnel) -> {
            StorableTunnel storableTunnel = context.getStorable(tunnel, StorableTunnel.class);
            StorableDataset storableDataset = new StorableDataset(precomputedDatasets.get(tunnel), context);
            datasets.put(storableTunnel, storableDataset);
        });
        storableSettings.datasets = datasets;

        // Stores the the MoleCollar folders - TODO move the whole computation into MoleCollarController 
        Map<Tunnel, File> folders = MoleCollarController.getDefault().getSourceFolders();
        Map<StorableTunnel, String> paths = new HashMap<>();
        folders.keySet().forEach((tunnel) -> {
            StorableTunnel storableTunnel = context.getStorable(tunnel, StorableTunnel.class);
            paths.put(storableTunnel, folders.get(tunnel).getAbsolutePath());
        });
        storableSettings.volumes = paths;

        // Stores the cursors. TODO currently support just for one
        cursors.keySet().forEach((cursor) -> {
            storableSettings.cursorPosition = cursor.getValue();
        });

        return storableSettings;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Loads stored AnimoAminoMiner settings and starts computation of the
     * visualization for an active tunnel.
     */
    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableAnimoAminoMinerSettings storableSettings = (StorableAnimoAminoMinerSettings) data;

        // Restores the computed tunnels and their respctive datasets.
        // TODO insert some breaks
        Tunnel storedActiveTunnel = null;
        for (StorableTunnel storableTunnel : storableSettings.datasets.keySet()) {
            for (TunnelResult tunnelResult : tunnelController.getTunnelResults()) {
                for (Tunnel tunnel : tunnelResult.getTunnels()) {
                    if (tunnel.getId() == storableTunnel.id) {
                        // Computes AAM.
                        computeSync(tunnel);
                        storableSettings.datasets.get(storableTunnel).restore(precomputedDatasets.get(tunnel), context);
                        if (storableSettings.activeTunnel.isPresent() && tunnel.getId() == storableSettings.activeTunnel.get().id) {
                            storedActiveTunnel = tunnel;
                        }

                        // Restores the the MoleCollar folders - TODO move the whole computation into MoleCollarController
                        if (storableSettings.volumes.containsKey(storableTunnel)) {
                            Path path = Paths.get(storableSettings.volumes.get(storableTunnel));
                            if (Files.exists(path)) {
                                File file = new File(storableSettings.volumes.get(storableTunnel));
                                MoleCollarController.getDefault().setSourceFolder(tunnel, file);
                            }
                        }
                    }
                }
            }
        }

        // Restores the active tunnel if it was stored.
        if (storedActiveTunnel != null) {
            setActiveTunnel(storedActiveTunnel);
        }

        // Restores the dataset values.
        // Restores the cursors. TODO currently support just for one.
        cursors.keySet().forEach((cursor) -> {
            cursor.setValue(storableSettings.cursorPosition);
            if (cursor.getValue() != GraphCursor.INVALID_VALUE) {
                try {
                    recomputeMoleCollar(cursor, true);
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<List<File>> saveExtraData(boolean saveInputData) throws Exception {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void loadExtraData(File directory) throws Exception {
    }

}
