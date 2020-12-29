package cz.visitlab.visualization.filter.gui;

import cz.visitlab.core.collections.SymetricalHashMap;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.filter.FilterOperation;
import cz.visitlab.visualization.filter.PropertyValuesFilter;
import cz.visitlab.visualization.properties.values.PropertyValue;
import lombok.NonNull;

/**
 * The UI for setting a single property filter.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CheckBoxFilterUI extends AbstractFilterUI {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The list of all property check boxes and their respective values.
     */
    private final SymetricalHashMap<JCheckBox, PropertyValue> checkBoxes = new SymetricalHashMap<>();
    /**
     * The 'All' checkbox.
     */
    private JCheckBox allCheckBox = null;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Creates a new {@link CheckBoxFilterUI} for a specified property and a set of controlled data views.
     *
     * @param property the controlled property
     * @param views    the controlled data views
     */
    public CheckBoxFilterUI(@NonNull IPropertyID property, @NonNull Set<IDataView<? extends IDataItem>> views) {
        super(property, views);
        labelPanel = new javax.swing.JPanel();

        initComponents();
        propertyNameLabel.setText(PropertyController.getDefault().getProperty(property).getName());

        checkBoxPanel.setLayout(new BoxLayout(checkBoxPanel, BoxLayout.Y_AXIS));
        checkBoxPanel.setBackground(Color.white); // just so I could keep the orange color in NetBeans GUI editor :)

        update();
    }

//==============================================================================
// Methods
//==============================================================================    
    /**
     * Invoked when a user clicks at a check box.
     * <p>
     * When invoked the data view filters will be updated accordingly.
     */
    private void checkBoxClicked() {
        HashSet<PropertyValue> values = new HashSet<>();
        for (JCheckBox checkBox : checkBoxes.getAllFirst()) {
            if (!checkBox.isSelected()) {
                values.add(checkBoxes.getSecond(checkBox));
            }
        }
        views.forEach(view -> {
            view.addFilter(new PropertyValuesFilter(property, values, FilterOperation.REMOVE));
        });
    }

    /**
     * Updates the main (all) check box based on the current status of other property check boxes.
     * <p>
     * If any of the other check boxes is not selected the main check will be also unselected. If all the other check
     * boxes are selected then the main check box will be also selected.
     */
    private void updateMainCheckBox() {
        for (JCheckBox checkBox : checkBoxes.getAllFirst()) {
            if (!checkBox.isSelected()) {
                allCheckBox.setSelected(false);
                return;
            }
        }
        allCheckBox.setSelected(true);
    }

//==============================================================================
// AbstractFilterUI
//==============================================================================    
    /**
     * {@inheritDoc}
     */
    @Override
    public final void update() {
        // Extracts the properties and their values from the controlled views.
        final TreeSet<PropertyValue> values = new TreeSet<>();
        final Set<PropertyValue> filteredValues = new HashSet<>();
        views.forEach(view -> {
            values.addAll(view.getDataSource().getUniqueValues(property));
            PropertyValuesFilter filter = (PropertyValuesFilter) view.getPropertyFilter(property);
            filteredValues.addAll(filter.getValues());
        });

        // Creates the 'All' checkbox.
        if (allCheckBox == null) {
            allCheckBox = new JCheckBox();
            allCheckBox.setText("(All)");
            allCheckBox.setBackground(Color.white);
            allCheckBox.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    for (JCheckBox checkBox : checkBoxes.getAllFirst()) {
                        checkBox.setSelected(allCheckBox.isSelected());
                    }
                    checkBoxClicked();
                }
            });
            checkBoxPanel.add(allCheckBox);
        }

        // Removes the preivous checkboxes if no longer necessary.
        for (JCheckBox checkBox : checkBoxes.getAllFirst()) {
            if (!values.contains(checkBoxes.getSecond(checkBox))) {
                checkBoxPanel.remove(checkBox);
                checkBoxes.removeFirst(checkBox);
            }
        }

        // Creates the individual checkboxes for all values (if needed).
        for (PropertyValue value : values) {
            if (!checkBoxes.containsSecond(value)) {
                final JCheckBox checkBox = new JCheckBox();
                checkBox.setText(value.stringValue());
                checkBox.setBackground(Color.white);
                checkBox.setSelected(!filteredValues.contains(value));
                checkBoxes.put(checkBox, value);
                checkBox.addActionListener(evt -> {
                    checkBoxClicked();
                    updateMainCheckBox();
                });
                checkBoxPanel.add(checkBox);
            }else{
                checkBoxes.getFirst(value).setSelected(!filteredValues.contains(value));
            }
        }

        // Sets correct value for the main checkbox.
        updateMainCheckBox();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked all check boxes will be selected and the appropriate listeners will be notified
     */
    @Override
    public void reset() {
        allCheckBox.setSelected(true);
        for (JCheckBox checkBox : checkBoxes.getAllFirst()) {
            if (!checkBox.isSelected()) {
                checkBox.setSelected(true);
            }
        }
        checkBoxClicked();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Dimension getPanelSize() {
        int height = labelPanel.getPreferredSize().height + getInsets().top + getInsets().bottom; // this should be about 30
        height += allCheckBox.getPreferredSize().height;
        for (JCheckBox checkbox : checkBoxes.getAllFirst()) {
            height += checkbox.getPreferredSize().height;
        }

        return new Dimension(PropertyFilterPanel.DEFAULT_WIDTH, height);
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

        labelPanel = new javax.swing.JPanel();
        propertyNameLabel = new javax.swing.JLabel();
        checkBoxPanel = new javax.swing.JPanel();

        setBackground(new java.awt.Color(255, 255, 255));
        setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 5, 5, 5));
        setMinimumSize(new java.awt.Dimension(300, 50));
        setPreferredSize(new java.awt.Dimension(300, 50));

        labelPanel.setBackground(new java.awt.Color(255, 255, 255));
        labelPanel.setMaximumSize(new java.awt.Dimension(32767, 20));
        labelPanel.setMinimumSize(new java.awt.Dimension(0, 20));
        labelPanel.setPreferredSize(new java.awt.Dimension(337, 20));

        org.openide.awt.Mnemonics.setLocalizedText(propertyNameLabel, org.openide.util.NbBundle.getMessage(CheckBoxFilterUI.class, "CheckBoxFilterUI.propertyNameLabel.text")); // NOI18N

        javax.swing.GroupLayout labelPanelLayout = new javax.swing.GroupLayout(labelPanel);
        labelPanel.setLayout(labelPanelLayout);
        labelPanelLayout.setHorizontalGroup(
            labelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(labelPanelLayout.createSequentialGroup()
                .addComponent(propertyNameLabel)
                .addGap(0, 218, Short.MAX_VALUE))
        );
        labelPanelLayout.setVerticalGroup(
            labelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(labelPanelLayout.createSequentialGroup()
                .addComponent(propertyNameLabel)
                .addGap(0, 0, 0))
        );

        checkBoxPanel.setBackground(new java.awt.Color(255, 153, 0));

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(labelPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 290, Short.MAX_VALUE)
            .addComponent(checkBoxPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(labelPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(checkBoxPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel checkBoxPanel;
    private javax.swing.JPanel labelPanel;
    private javax.swing.JLabel propertyNameLabel;
    // End of variables declaration//GEN-END:variables

}
