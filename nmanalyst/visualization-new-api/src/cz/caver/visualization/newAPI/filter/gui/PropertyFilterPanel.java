package cz.caver.visualization.newAPI.filter.gui;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.data.IDataContainerEventListener;
import cz.caver.visualization.newAPI.data.source.IDataSource;
import java.awt.Dimension;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.dataview.IDataViewEventListener;
import cz.caver.visualization.newAPI.properties.CategoricalProperty;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.Property;
import cz.caver.visualization.newAPI.properties.PropertyController;
import cz.caver.visualization.newAPI.properties.ScalarProperty;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
import java.util.Arrays;
import java.util.Set;
import lombok.NonNull;

/**
 * The default GUI interface for setting filter values for given properties.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PropertyFilterPanel extends JPanel implements IDataViewEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The default width of the whole filter panel.
     */
    public static final int DEFAULT_WIDTH = 300;
    /**
     * The set of data views controlled by this panel.
     */
    protected final HashSet<IDataView<? extends IDataItem>> views = new HashSet<>();
    /**
     * The lookup table for GUI elements.
     */
    protected final Map<IPropertyID, AbstractFilterUI> filterUIPanels = new HashMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link PropertyFilterPanel} that can control visibility of data items inside a data view.
     *
     * @param view the view controlled by this panel
     */
    public PropertyFilterPanel(@NonNull IDataView<? extends IDataItem> view) {
        this(Arrays.asList(view));
    }

    /**
     * Constructs a new {@link PropertyFilterPanel} that can control visibility of data items inside a collection of
     * data views.
     *
     * @param views the views controlled by this panel
     */
    public PropertyFilterPanel(@NonNull Collection<IDataView<? extends IDataItem>> views) {
        initComponents();

        // Ensures the BoxLayout inside the panel with individual UI panels.
        filterContentPanel.setLayout(new BoxLayout(filterContentPanel, BoxLayout.PAGE_AXIS));
        filterContentPanel.setBackground(Color.white);

        for (IDataView<? extends IDataItem> view : views) {
            // We need to register the listeners on both the data source and the view itself. 
            view.getDataSource().registerListener(this);
            view.registerListener(this);

            this.views.add(view);
        }
        update();
    }

//==============================================================================
// Methods
//==============================================================================    
    /**
     * Unregisters the view and data source listeners.
     */
    public void dispose() {
        for (IDataView<? extends IDataItem> view : views) {
            view.getDataSource().removeListener(this);
            view.removeListener(this);
        }
    }

    /**
     * Updates the UI in order to reflect current values of all properties.
     */
    protected void update() {
        // Extracts properteis from all data sources.
        Set<IPropertyID> properties = new HashSet<>();
        for (IDataView<? extends IDataItem> view : views) {
            properties.addAll(view.getDataSource().getDataItemsProperties());
        }
        properties.remove(SpecialPropertyID.ID); // Do not use ID

        // Removes obsolete panels....
        for (IPropertyID property : new HashSet<>(filterUIPanels.keySet())) {
            // ... if property is no longer presented.
            if (!properties.contains(property)) {
                filterContentPanel.remove(filterUIPanels.get(property));
                filterUIPanels.remove(property);
            }

            // ... if property has only a single value and therfore there is nothing to filter.
//            if (property instanceof QuantitativeProperty_OLD) {
//                QuantitativeProperty_OLD<IDataItem_OLD> quantitativeProperty = (QuantitativeProperty_OLD) property;
//                if (!validateQuantitativePropertyRange(quantitativeProperty)) {
//                    contentPanel.remove(filterUIPanels.get(property));
//                    filterUIPanels.remove(property);
//                }
//            } else if (property instanceof CategoricalProperty_OLD) {
//                CategoricalProperty_OLD<IDataItem_OLD> categoricalProperty = (CategoricalProperty_OLD) property;
//                if (!validateCategoricalPropertyRange(categoricalProperty)) {
//                    contentPanel.remove(filterUIPanels.get(property));
//                    filterUIPanels.remove(property);
//                }
//            }
        }

        for (final IPropertyID property : properties) {
            if (filterUIPanels.containsKey(property)) {
                // Updates the current UI element.
                filterUIPanels.get(property).update();
            } else {
                AbstractFilterUI filterUI = null;
                Property instance = PropertyController.getDefault().getProperty(property);
                if (instance instanceof ScalarProperty) {
                    filterUI = new SliderFilterUI(property, views);
                } else if (instance instanceof CategoricalProperty) {
                    filterUI = new CheckBoxFilterUI(property, views);
                }
                if (filterUI != null) {
                    filterUIPanels.put(property, filterUI);
                    filterContentPanel.add(filterUI);
                }
            }
        }
    }

    /**
     * Resets all the property filters.
     */
    public void resetFilters() {
        for (IDataView<? extends IDataItem> view : views) {
            view.removePropertyFilters();
        }
        update();
        /*for (AbstractFilterUI filter : filterUIPanels.values()) {
            filter.reset();
        }*/
    }

//==============================================================================
// IDataViewEventListener
//==============================================================================    
    /**
     * {@inheritDoc}
     * <p>
     * When the container is a data source we update the filters since they are computed from the source data items.
     */
    @Override
    public void onDataContainerModified(@NonNull IDataContainer<? extends IDataItem> container, @NonNull Collection<? extends IDataItem> added, @NonNull Collection<? extends IDataItem> removed) {
        // here we need to updated only if the container is a data source
        if (container instanceof IDataSource) {
            update();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * No reaction mapped to this event yet.
     */
    @Override
    public void onDataItemsVisibilityModified(IDataView<? extends IDataItem> view, Collection<? extends IDataItem> items) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * No reaction mapped to this event yet.
     */
    @Override
    public void onDataItemsSelectionModified(IDataView<? extends IDataItem> view, Collection<? extends IDataItem> items) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI is updated to reflect the changes.
     */
    @Override
    public void onFiltersModified(IDataView<? extends IDataItem> view) {
        update();
    }

//==============================================================================
// JComponent
//==============================================================================    
    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(DEFAULT_WIDTH, 0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getMaximumSize() {
        return new Dimension(DEFAULT_WIDTH, Integer.MAX_VALUE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(DEFAULT_WIDTH + 20, (int) getParent().getSize().getHeight());
    }

//==============================================================================
// Generated Code
//==============================================================================
    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        filters = new javax.swing.JPanel();
        jScrollPane = new javax.swing.JScrollPane();
        filterContentPanel = new javax.swing.JPanel();
        resetButton = new javax.swing.JButton();
        liveCheckBox = new javax.swing.JCheckBox();

        setBackground(new java.awt.Color(255, 255, 255));

        filters.setBackground(new java.awt.Color(255, 255, 255));

        jScrollPane.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        filterContentPanel.setBackground(new java.awt.Color(255, 255, 255));
        jScrollPane.setViewportView(filterContentPanel);

        javax.swing.GroupLayout filtersLayout = new javax.swing.GroupLayout(filters);
        filters.setLayout(filtersLayout);
        filtersLayout.setHorizontalGroup(
            filtersLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane, javax.swing.GroupLayout.Alignment.TRAILING)
        );
        filtersLayout.setVerticalGroup(
            filtersLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 243, Short.MAX_VALUE)
        );

        resetButton.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(resetButton, org.openide.util.NbBundle.getMessage(PropertyFilterPanel.class, "PropertyFilterPanel2.resetButton.text_1")); // NOI18N
        resetButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                resetButtonActionPerformed(evt);
            }
        });

        liveCheckBox.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(liveCheckBox, org.openide.util.NbBundle.getMessage(PropertyFilterPanel.class, "PropertyFilterPanel.liveCheckBox.text")); // NOI18N
        liveCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                liveCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(filters, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addComponent(resetButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(0, 0, 0)
                .addComponent(liveCheckBox))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(resetButton)
                    .addComponent(liveCheckBox))
                .addGap(0, 0, 0)
                .addComponent(filters, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(0, 0, 0))
        );
    }// </editor-fold>//GEN-END:initComponents

    /**
     * Invoked when a user clicks at the reset button.
     * <p>
     * When invoked the filters will be rest to default values.
     *
     * @param evt the event responsible for invoking this method
     */

    private void resetButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_resetButtonActionPerformed
        resetFilters();
    }//GEN-LAST:event_resetButtonActionPerformed

    /**
     * Invoked when a user clicks at the live check box.
     * <p>
     * When invoked the live status will be updated in individual filter UI panels.
     *
     * @param evt the event responsible for invoking this method
     */
    private void liveCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_liveCheckBoxActionPerformed
        for (AbstractFilterUI filter : filterUIPanels.values()) {
            filter.setLiveUpdate(liveCheckBox.isSelected());
        }
    }//GEN-LAST:event_liveCheckBoxActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    protected javax.swing.JPanel filterContentPanel;
    protected javax.swing.JPanel filters;
    private javax.swing.JScrollPane jScrollPane;
    private javax.swing.JCheckBox liveCheckBox;
    private javax.swing.JButton resetButton;
    // End of variables declaration//GEN-END:variables

}
