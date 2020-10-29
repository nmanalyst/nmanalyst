package cz.caver.visualization.newAPI.filter.gui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.PropertyController;
import cz.caver.visualization.newAPI.filter.FilterOperation;
import cz.caver.visualization.newAPI.filter.PropertyValuesFilter;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import java.util.LinkedHashMap;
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
    private final LinkedHashMap<JCheckBox, PropertyValue> checkBoxes = new LinkedHashMap<>();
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
     * When invoked the dataset filters will be updated accordingly.
     *
     * @param value    the property value
     * @param selected the flag indicating whether the check box is selected or unselected
     */
    private void checkBoxClicked() {
        HashSet<PropertyValue> values = new HashSet<>();
        for (JCheckBox checkBox : checkBoxes.keySet()) {
            if (!checkBox.isSelected()) {
                values.add(checkBoxes.get(checkBox));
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
        for (JCheckBox checkBox : checkBoxes.keySet()) {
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
        // Removes the preivous checkboxes - TODO remove only the not needed boxes.
        for (JCheckBox checkBox : checkBoxes.keySet()) {
            checkBoxPanel.remove(checkBox);
        }
        if (allCheckBox != null) {
            checkBoxPanel.remove(allCheckBox);
        }
        checkBoxes.clear();

        final TreeSet<PropertyValue> values = new TreeSet<>();
        final Set<PropertyValue> filteredValues = new HashSet<>();

        views.forEach(view -> {
            PropertyValuesFilter filter = (PropertyValuesFilter) view.getPropertyFilter(property);
            values.addAll(view.getDataSource().getUniqueValues(property));
            filteredValues.addAll(filter.getValues());
        });

        // Creates the 'All' checkbox.
        allCheckBox = new JCheckBox();
        allCheckBox.setText("(All)");
        allCheckBox.setBackground(Color.white);
        allCheckBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                for (JCheckBox checkBox : checkBoxes.keySet()) {
                    checkBox.setSelected(allCheckBox.isSelected());
                }
                checkBoxClicked();
            }
        });
        checkBoxPanel.add(allCheckBox);

        // Creates the individual checkboxes for all values.
        for (PropertyValue value : values) {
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
        }

        // Sets correct value fro the main checkbox.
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
        for (JCheckBox checkBox : checkBoxes.keySet()) {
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
        for (JCheckBox checkbox : checkBoxes.keySet()) {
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
