package cz.caver.visualization.properties.gui;

import com.caversoft.core.utilities.CodeUtils;
import java.util.Set;
import javax.swing.JPanel;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The abstract class defining functionality for a single property filter UI.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of the property
 */
public abstract class AbstractFilterUI<T extends GenericProperty> extends JPanel {

    /**
     * The corresponding property.
     */
    protected final T property;
    /**
     * The corresponding datasets which are controlled by this filter UI.
     */
    protected final Set<IDataset<? extends IDataItem_OLD>> datasets;

    /**
     * The flag determining whether the dataset should be updated live as the
     * GUI is changing.
     */
    protected boolean live = false;

    /**
     * Creates a new filter panel for a specified property and a set of
     * controlled datasets.
     *
     * @param property the controlled property
     * @param datasets the controlled datasets
     * @throws IllegalArgumentException if {@code property} is {@code null}
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
    public AbstractFilterUI(final T property, Set<IDataset<? extends IDataItem_OLD>> datasets) throws IllegalArgumentException {
        this.property = CodeUtils.requireNonNull(property, "properties");
        this.datasets = CodeUtils.requireNonNull(datasets, "datasets");
    }

    /**
     * Sets a new value for a flag determining whether the dataset should be
     * updated live as the slider is moved.
     *
     * @param selected the new value to be set
     */
    void setLiveUpdate(boolean live) {
        this.live = live;
    }

    /**
     * Resets the filter to the default values.
     */
    public abstract void reset();

    /**
     * Updates the UI based on the current dataset.
     */
    public abstract void update();

}
