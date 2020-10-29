package cz.caver.visualization.newAPI.filter.gui;

import java.util.Set;
import javax.swing.JPanel;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import java.awt.Dimension;
import lombok.NonNull;

/**
 * The abstract class defining functionality for a single property filter UI.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractFilterUI extends JPanel {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The corresponding property.
     */
    protected final IPropertyID property;
    /**
     * The corresponding data views that are controlled by this filter UI.
     */
    protected final Set<IDataView<? extends IDataItem>> views;
    /**
     * The flag determining whether the data view should be updated live as the GUI is changing.
     */
    protected boolean live = false;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Creates a new {@link AbstractFilterUI} for a specified property and a set of data views.
     *
     * @param property the property
     * @param views    the data views
     */
    public AbstractFilterUI(@NonNull IPropertyID property, @NonNull Set<IDataView<? extends IDataItem>> views) {
        this.property = property;
        this.views = views;
    }

    /**
     * Sets a new value for a flag determining whether the data view should be updated live as the slider is moved.
     *
     * @param selected the new value to be set
     */
    void setLiveUpdate(boolean live) {
        this.live = live;
    }

//==============================================================================
// JComponent
//==============================================================================    
    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getMinimumSize() {
        return getPanelSize();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getMaximumSize() {
        return getPanelSize();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getPreferredSize() {
        return getPanelSize();
    }

//==============================================================================
// Abstract Methods
//==============================================================================    
    /**
     * Resets the filter to the default values.
     */
    public abstract void reset();

    /**
     * Updates the UI based on the the data items in the controlled data views.
     */
    public abstract void update();

    /**
     * Computes the UI panel size.
     */
    protected abstract Dimension getPanelSize();
}
