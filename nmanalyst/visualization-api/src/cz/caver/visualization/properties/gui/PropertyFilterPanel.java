package cz.caver.visualization.properties.gui;

import com.caversoft.color.Color;
import cz.caver.visualization.dataset.DatasetEventListener;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.collections.CollectionUtils;
import cz.visitlab.visualization.properties.IPropertyID;

/**
 * The default GUI interface for setting filter values for given properties.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PropertyFilterPanel extends JPanel implements DatasetEventListener {

    /**
     * The default width of the whole filter panel.
     */
    public static final int WIDTH = 300;
    /**
     * The map of properties and their corresponding datasets controlled by this
     * panel.
     */
    protected final LinkedHashMap<GenericProperty, HashSet<IDataset<? extends IDataItem_OLD>>> properties = new LinkedHashMap<>();
    /**
     * The lookup table for GUI elements.
     */
    protected final Map<GenericProperty, AbstractFilterUI<GenericProperty>> filterUIPanels = new HashMap<>();

    /**
     * Constructs a new filter panel that can control visibility of data items
     * inside a given dataset based on a given set of properties.
     * <p>
     * This constructor requires only property identifiers.
     *
     * @param dataset the dataset controlled by this panel
     * @param properties the set of properties defined using identifiers
     * @throws IllegalArgumentException if {@code properties} is {@code null}
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
    public PropertyFilterPanel(IDataset<? extends IDataItem_OLD> dataset, IPropertyID... properties) throws IllegalArgumentException {
         Assert.nonNullArgument(properties, "properties");

        List<GenericProperty> instances = new ArrayList<>();
        for (IPropertyID propertyID : properties) {
            GenericProperty property = PropertyController_OLD.getDefault().getProperty(propertyID);
            if (property != null) {
                instances.add(property);
            }
        }

        init(dataset, instances);
    }

    /**
     * Constructs a new filter panel that can control visibility of data items
     * inside a given dataset based on a given set of properties.
     * <p>
     * This constructor requires actual property instances.
     *
     * @param dataset the dataset controlled by this panel
     * @param properties the set of properties controlled by this panel
     *
     * @throws IllegalArgumentException if {@code properties} is {@code null}
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
    public PropertyFilterPanel(IDataset<? extends IDataItem_OLD> dataset, Collection<GenericProperty> properties) throws IllegalArgumentException {
        init( Assert.nonNullArgument(dataset, "dataset"),  Assert.nonNullArgument(properties, "properties"));
    }

    /**
     * Initializes a new filter panel. This method should be called only from a
     * constructor.
     *
     * @param dataset the dataset controlled by this panel
     * @param properties the set of properties controlled by this panel
     */
    private void init(IDataset<? extends IDataItem_OLD> dataset, Collection<GenericProperty> properties) {
        initComponents();

        addProperties(dataset, properties);

        setMinimumSize(new Dimension(WIDTH, 0));
        setPreferredSize(new Dimension(WIDTH, 0));
        setMaximumSize(new Dimension(WIDTH, 99999));

        // Creates the scrollable panel.
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.PAGE_AXIS));
        contentPanel.setBackground(Color.white);

        contentPanel.setMinimumSize(new Dimension(0, 0));
        contentPanel.setMaximumSize(new Dimension(WIDTH, 99999));

        // Sets the layout.
        update();
    }

    /**
     * Updates the set of properties controlled by this panel.
     *
     * @param dataset the dataset associated with the given set of properties
     * @param properties the set of additional properties that should be
     * controlled by this panel
     *
     * @throws IllegalArgumentException if {@code properties} is {@code null}
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
    public final void addProperties(IDataset<? extends IDataItem_OLD> dataset, Collection<GenericProperty> properties) throws IllegalArgumentException {
         Assert.nonNullArgument(dataset, "dataset");
         Assert.nonNullArgument(properties, "properties");
        dataset.registerListener(this);

        properties.forEach((property) -> {
            CollectionUtils.addToMapOfHashSets(this.properties, property, dataset);
        });

        update();
    }

    /**
     * Updates the set of properties controlled by this panel.
     *
     *
     * @param dataset the dataset associated with the given set of properties
     * @param properties the set of additional properties that should be
     * controlled by this panel
     *
     * @throws IllegalArgumentException if {@code properties} is {@code null}
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
    public final void addProperties(IDataset dataset, IPropertyID... properties) throws IllegalArgumentException {
         Assert.nonNullArgument(dataset, "dataset");
         Assert.nonNullArgument(properties, "properties");
        dataset.registerListener(this);

        for (IPropertyID propertyID : properties) {
            GenericProperty property = PropertyController_OLD.getDefault().getProperty(propertyID);
            if (dataset.getDataItemsProperties().contains(property)) {
                CollectionUtils.addToMapOfHashSets(this.properties, property, dataset);
            }
        }

        update();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        filters = new javax.swing.JPanel();
        jScrollPane = new javax.swing.JScrollPane();
        contentPanel = new javax.swing.JPanel();
        resetButton = new javax.swing.JButton();
        liveCheckBox = new javax.swing.JCheckBox();

        setBackground(new java.awt.Color(255, 255, 255));

        filters.setBackground(new java.awt.Color(255, 255, 255));

        jScrollPane.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        contentPanel.setBackground(new java.awt.Color(255, 255, 255));

        javax.swing.GroupLayout contentPanelLayout = new javax.swing.GroupLayout(contentPanel);
        contentPanel.setLayout(contentPanelLayout);
        contentPanelLayout.setHorizontalGroup(
            contentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 765, Short.MAX_VALUE)
        );
        contentPanelLayout.setVerticalGroup(
            contentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 528, Short.MAX_VALUE)
        );

        jScrollPane.setViewportView(contentPanel);

        javax.swing.GroupLayout filtersLayout = new javax.swing.GroupLayout(filters);
        filters.setLayout(filtersLayout);
        filtersLayout.setHorizontalGroup(
            filtersLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 436, Short.MAX_VALUE)
        );
        filtersLayout.setVerticalGroup(
            filtersLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 243, Short.MAX_VALUE)
        );

        org.openide.awt.Mnemonics.setLocalizedText(resetButton, org.openide.util.NbBundle.getMessage(PropertyFilterPanel.class, "PropertyFilterPanel2.resetButton.text")); // NOI18N
        resetButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                resetButtonActionPerformed(evt);
            }
        });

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
     * Updates the UI in order to reflect current values of all properties.
     */
    protected void update() {
        // Removes obsolete panels....
        for (GenericProperty property : new HashSet<>(filterUIPanels.keySet())) {
            // ... if property is no longer presented.
            if (!properties.keySet().contains(property)) {
                contentPanel.remove(filterUIPanels.get(property));
                filterUIPanels.remove(property);
            }

            // ... if property has only a single value and therfore there is nothing to filter.
            if (property instanceof QuantitativeProperty_OLD) {
                QuantitativeProperty_OLD<IDataItem_OLD> quantitativeProperty = (QuantitativeProperty_OLD) property;
                if (!validateQuantitativePropertyRange(quantitativeProperty)) {
                    contentPanel.remove(filterUIPanels.get(property));
                    filterUIPanels.remove(property);
                }
            } else if (property instanceof CategoricalProperty_OLD) {
                CategoricalProperty_OLD<IDataItem_OLD> categoricalProperty = (CategoricalProperty_OLD) property;
                if (!validateCategoricalPropertyRange(categoricalProperty)) {
                    contentPanel.remove(filterUIPanels.get(property));
                    filterUIPanels.remove(property);
                }
            }
        }

        for (final GenericProperty property : properties.keySet()) {
            if (filterUIPanels.containsKey(property)) {
                // Updates the current UI element.
                filterUIPanels.get(property).update();
            } else {
                AbstractFilterUI filterUI = null;
                if (property instanceof QuantitativeProperty_OLD) {
                    QuantitativeProperty_OLD<IDataItem_OLD> quantitativeProperty = (QuantitativeProperty_OLD) property;
                    if (validateQuantitativePropertyRange(quantitativeProperty)) {
                        filterUI = new SliderFilterUI(quantitativeProperty, properties.get(property));
                    }
                } else if (property instanceof CategoricalProperty_OLD) {
                    CategoricalProperty_OLD<IDataItem_OLD> categoricalProperty = (CategoricalProperty_OLD) property;
                    if (validateCategoricalPropertyRange(categoricalProperty)) {
                        filterUI = new CheckBoxFilterUI(categoricalProperty, properties.get(property));
                    }
                }
                if (filterUI != null) {
                    filterUIPanels.put(property, filterUI);
                    contentPanel.add(filterUI);
                }
            }
        }

        // Sets the prerrefered height.
        int height = 0;
        for (AbstractFilterUI<GenericProperty> panel : filterUIPanels.values()) {
            height += panel.getPreferredSize().height;
        }
        contentPanel.setPreferredSize(new Dimension(0, height));
    }

    /**
     * Validates the quantitative property.
     *
     * @return {@code true} if the range value across all datasets is greater
     * then zero; {@code false} otherwise
     */
    private boolean validateQuantitativePropertyRange(QuantitativeProperty_OLD<IDataItem_OLD> property) {
        return properties.get(property).stream().
                anyMatch((dataset) -> (dataset.getPropertyValuesRange(property, false).getLength() > 0));
    }

    /**
     * Validates the categorical property.
     *
     * @return {@code true} if there is more then one categorical value to
     * filter across all datasets; {@code false} otherwise
     */
    private boolean validateCategoricalPropertyRange(CategoricalProperty_OLD<IDataItem_OLD> property) {
        return properties.get(property).stream().
                anyMatch((dataset) -> (dataset.getPropertyCategoricalValues(property, false).size() > 1));
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be refreshed.
     */
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
        // Extracts properties from the dataset.
        // TODO it is only a hot fix - as this goes agains the contstructor.
        // Probably remove properties from consctructor and keep only dataset. 
        addProperties(dataset, dataset.getDataItemsProperties());
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
    }

    /**
     * Resets all the filters filters.
     */
    public void resetFilters() {
        for (AbstractFilterUI<GenericProperty> filter : filterUIPanels.values()) {
            filter.reset();
        }
    }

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
     * When invoked the live status will be updated in individual filter UI
     * panels.
     *
     * @param evt the event responsible for invoking this method
     */
    private void liveCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_liveCheckBoxActionPerformed
        for (AbstractFilterUI<GenericProperty> filter : filterUIPanels.values()) {
            filter.setLiveUpdate(liveCheckBox.isSelected());
        }
    }//GEN-LAST:event_liveCheckBoxActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    protected javax.swing.JPanel contentPanel;
    protected javax.swing.JPanel filters;
    private javax.swing.JScrollPane jScrollPane;
    private javax.swing.JCheckBox liveCheckBox;
    private javax.swing.JButton resetButton;
    // End of variables declaration//GEN-END:variables

}
