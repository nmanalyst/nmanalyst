package cz.caver.visualization.controllers;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.core.controller.AbstractController;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import org.openide.util.Lookup;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.workspace.IntermediateDataset;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceDataListener;
import cz.caver.workspace.WorkspaceListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The abstract class extending {@link AbstractController} with an additional functionality for dealing with various visualizations.
 * <p>
 * For instance, it stores all datasets or allows to work with various {@link GenericProperty} objects through the instance of {@link PropertyController_OLD}.
 * <p>
 * Note that a proper @ServiceProvider(service = XXX.class) annotation has to be still defined in the extending class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractVisController extends AbstractController implements WorkspaceListener, WorkspaceDataListener {

    /**
     * The map of all datasets containing data that are supposed to be fetch directly to respective visualizations.
     * <p>
     * The map is private in order to enforce calling {@link #setDataset(IDataType,IDataset)} method.
     */
    private final Map<IDataType, IDataset<? extends IDataItem_OLD>> datasets = new HashMap<>();
    /**
     * The map of all datasets that were recently restored from the workspace.
     */
    protected Map<IDataType, IntermediateDataset> intermediateDatasets = new HashMap<>();
    /**
     * The controller instance storing all registered properties.
     */
    protected final PropertyController_OLD propertyController = Lookup.getDefault().lookup(PropertyController_OLD.class);
    /**
     * The instance of workspace controller.
     */
    protected WorkspaceController workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);

    /**
     * Constructs a new controller with a single asynchronous request allowed to run at time.
     */
    public AbstractVisController() {
        this(1);
    }

    /**
     * Constructs a new controller with defined amount of asynchronous requests allowed to run in parallel.
     *
     * @param throughtput the maximal count of asynchronous requests allowed to run in parallel
     */
    public AbstractVisController(int throughtput) {
        super(throughtput);
    }

    /**
     * Returns a stored dataset that corresponds to a given data type.
     * <p>
     * The only difference between {@link #getIDataset(IVisType)} and {@link #getDataset(IVisType)} is that {@link #getDataset(IVisType)} method is using generic to allow an easy conversion.
     *
     * @param dataType the data type
     * @return the dataset; can be {@code NULL}
     */
    public IDataset<? extends IDataItem_OLD> getIDataset(IDataType dataType) {
        return datasets.get(dataType);
    }

    /**
     * Returns a stored dataset that corresponds to a given data type.
     * <p>
     * The only difference between {@link #getIDataset(IVisType)} and {@link #getDataset(IVisType)} is that {@link #getDataset(IVisType)} method is using generic to allow an easy conversion.
     *
     * @param <E> the type of the dataset to return
     * @param dataType the data type
     * @return the dataset; can be {@code NULL}
     */
    public <E extends IDataset<? extends IDataItem_OLD>> E getDataset(IDataType dataType) {
        return (E) getIDataset(dataType);
    }

    /**
     * Returns a first found dataset. Useful when there is only one dataset stored in the controller.
     * <p>
     * The method is using generic to allow an easy conversion.
     *
     * @param <E> the type of the dataset to return
     * @return the first found dataset or {@code null} if none found
     */
    public <E extends IDataset<? extends IDataItem_OLD>> E getFirstDataset() {
        if (!datasets.isEmpty()) {
            return (E) datasets.values().iterator().next();
        } else {
            return null;
        }
    }

    /**
     * Returns a map of all stored datasets and their corresponding visualization types.
     *
     * @return the map of stored datasets
     */
    public Map<IDataType, IDataset<? extends IDataItem_OLD>> getDatasets() {
        return datasets;
    }

    /**
     * Clears a dataset for a visualization specified by its type.
     * <p>
     * All listeners are notified about the change.
     *
     * @param visType the visualization type
     *
     * @see #setDataset
     */
    public void clearDataset(IDataType visType) {
        if (getDataset(visType) != null) {
            setDataset(visType, null);
        }
    }

    /**
     * Uploads a new dataset for a specified data type.
     * <p>
     * The default implementation stores the new dataset and notifies all listeners that a dataset was changed.
     *
     * @param type the data type
     * @param dataset the new dataset to be set; can be {@code null}
     */
    public void setDataset(IDataType type, IDataset<? extends IDataItem_OLD> dataset) {
        if (this.datasets.get(type) != dataset) { // checks only the object reference
            this.datasets.put(type, dataset);
            fireOnDatasetReplacedEvent(type);
        }
    }

    /**
     * Notifies all relevant listeners that a dataset of a specific data type was changed.
     *
     * @param dataType the data type identifying the changed dataset
     */
    protected void fireOnDatasetReplacedEvent(IDataType dataType) {
        if (getNotify()) {
            getSpecificListeners(VisualizationEventListener.class).stream()
                    .filter((listener) -> (listener.getDataType() == dataType))
                    .forEachOrdered((listener) -> {
                        listener.onDatasetReplaced(dataType, datasets.get(dataType));
                    });
        }
    }

    /**
     * Invoked when the filter values are changed. It is supposed to be used to recompute the visible data.
     * <p>
     * By default there is no reactions.
     */
//    public void onFilterChanged() {
//    }
    /**
     * Validates a data item against a property and its current filter threshold.
     *
     * @param dataitem the residue to be validated
     * @param property the property that should be used to validate residue
     * @return {@code true} if the specified residue is above the current filter threshold; {@code false} otherwise
     * @throws IllegalArgumentException if {@code dataItem} is (@code null)
     * @throws IllegalArgumentException if {@code property} is (@code null)
     */
//    public boolean validateDataItem(AbstractDataItem dataItem, GenericProperty property) throws IllegalArgumentException {
//        CodeUtils.checkNull(dataItem, "dataItem");
//        CodeUtils.checkNull(property, "property");
//        if (dataItem.getPropertyValue(property) >= property.getThreshold()) {
//            return !property.hasInvertedFilterThreshold();
//        } else {
//            return property.hasInvertedFilterThreshold();
//        }
//    }
    /**
     * Exports the current dataset into a CSV file on a separate thread.
     *
     * @param file the csv file for export
     * @param type the type identifying the dataset to export
     *
     * @throws IllegalArgumentException if {@code file} is {@code null}
     * @throws IllegalArgumentException if {@code type} is {@code null}
     */
    public void exportDataset(File file, IDataType type) throws IllegalArgumentException {
        CodeUtils.requireNonNull(file, "file");
        CodeUtils.requireNonNull(type, "type");

        runAsyncTask("Exporting dataset.", new Runnable() {
            @Override
            public void run() {
                getDataset(type).exportCSV(file);
            }
        });
    }

    /**
     * Imports the data item properties from a CSV file on a separate thread.
     *
     * @param file the csv file for import
     * @param type the type identifying the dataset to import
     * @param dataset the instance of dataset that will be filled
     *
     * @param <T> the type of data items that will be created during the import
     * @return the imported dataset
     *
     * @throws IllegalArgumentException if {@code file} is {@code null}
     * @throws IllegalArgumentException if {@code type} is {@code null}
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
    public <T extends IDataItem_OLD> IDataset<T> importDataset(File file, IDataType type, IDataset<T> dataset) throws IllegalArgumentException {
        CodeUtils.requireNonNull(file, "file");
        CodeUtils.requireNonNull(type, "type");
        CodeUtils.requireNonNull(dataset, "dataset");

        runAsyncTask("Importing dataset.", () -> {
            dataset.importCSV(file);
            setDataset(type, dataset);
        });

        return dataset;
    }

    /**
     * {@inheritDoc}
     * <p>
     * TODO some extra JavaDoc
     */
    @Override
    public List<List<File>> saveExtraData(boolean saveInputData) throws Exception {
        List<List<File>> result = new ArrayList<>();

        File exportDir = workspaceController.createTempDirectory("export_datasets");

        for (IDataType type : getDatasets().keySet()) {
            IDataset<IDataItem_OLD> dataset = getDataset(type);
            if (dataset != null) {
                File file = new File(exportDir.getAbsolutePath() + File.separator + type);
                result.add(Arrays.asList(new File[]{dataset.exportCSV(file)})); // this will force csv extension to the file
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     * <p>
     * TODO some extra JavaDoc
     */
    @Override
    public void loadExtraData(File directory) throws Exception {
        intermediateDatasets.clear();
    }

}
