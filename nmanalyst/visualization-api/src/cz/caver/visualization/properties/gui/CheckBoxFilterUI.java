package cz.caver.visualization.properties.gui;

import com.caversoft.core.utilities.CodeUtils;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The UI for setting a single property filter.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CheckBoxFilterUI extends AbstractFilterUI<CategoricalProperty_OLD<IDataItem_OLD>> {

    /**
     * The list of all property check boxes.
     */
    private final List<JCheckBox> checkBoxes = new ArrayList<>();
    /**
     * The main all checkbox.
     */
    private JCheckBox allCheckBox = null;

    /**
     * Creates a new filter panel for a specified property and controlled
     * dataset.
     *
     * @param property the controlled property
     * @param datasets the controlled datasets
     * @throws IllegalArgumentException if {@code property} is {@code null}
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
    public CheckBoxFilterUI(final CategoricalProperty_OLD<IDataItem_OLD> property, Set<IDataset<? extends IDataItem_OLD>> datasets) throws IllegalArgumentException {
        super(CodeUtils.requireNonNull(property, "properties"), CodeUtils.requireNonNull(datasets, "datasets"));

        labelPanel = new javax.swing.JPanel();

        initComponents();

        propertyNameLabel.setText(String.format("%s", property.getName()));

        checkBoxPanel.setLayout(new BoxLayout(checkBoxPanel, BoxLayout.Y_AXIS));
        checkBoxPanel.setBackground(Color.white); // just so I could keep the orange color in NetBeans GUI editor :)

        update();
    }

    /**
     * Invoked when a user clicks at a check box.
     * <p>
     * When invoked the dataset filters will be updated accordingly.
     *
     * @param value the property value
     * @param selected the flag indicating whether the check box is selected or
     * unselected
     */
    private void checkBoxClicked(String value, boolean selected) {
        datasets.forEach(dataset -> {
            dataset.setCategoricalFilter(property, value, selected);
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final void update() {
        // Removes the preivous checkboxes.
        // TODO remove only the not needed boxes.
        for (JCheckBox checkBox : checkBoxes) {
            checkBoxPanel.remove(checkBox);
        }
        if (allCheckBox != null) {
            checkBoxPanel.remove(allCheckBox);
        }

        final TreeSet<String> values = new TreeSet();
        final Set<String> selectedValues = new HashSet();
        datasets.forEach(dataset -> {
            values.addAll(dataset.getPropertyCategoricalValues(PropertyController_OLD.getDefault().getIdentifier(property), false));
            selectedValues.addAll(dataset.getCategoricalFilter(property));
        });

        // The estimated pannel height.
        int height = labelPanel.getPreferredSize().height + getInsets().top + getInsets().bottom; // this should be about 20

        // Creates the all checkbox.
        allCheckBox = new JCheckBox();
        allCheckBox.setText("(All)");
        allCheckBox.setBackground(Color.white);
        allCheckBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                for (JCheckBox checkBox : checkBoxes) {
                    checkBox.setSelected(allCheckBox.isSelected());
                    checkBoxClicked(checkBox.getText(), checkBox.isSelected());
                }
            }
        });
        checkBoxPanel.add(allCheckBox);
        height += allCheckBox.getPreferredSize().height;

        // Creates the individual checkboxes for all values.
        for (String value : values) {
            final JCheckBox checkBox = new JCheckBox();
            checkBox.setText(value);
            checkBox.setBackground(Color.white);
            checkBox.setSelected(selectedValues.contains(value));
            checkBoxes.add(checkBox);

            checkBox.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    checkBoxClicked(checkBox.getText(), checkBox.isSelected());
                    // Sets correct value fro the main checkbox.
                    updateMainCheckBox();
                }
            });

            checkBoxPanel.add(checkBox);
            height += checkBox.getPreferredSize().height;
        }

        // Sets correct value fro the main checkbox.
        updateMainCheckBox();

        // Sets the proper sizes.
        Dimension dimension = new Dimension(PropertyFilterPanel.WIDTH - getInsets().left - getInsets().right, height);
        Dimension minimumDimension = new Dimension(0, dimension.height);
        this.setMinimumSize(minimumDimension);
        this.setPreferredSize(dimension);
        this.setMaximumSize(dimension);
        checkBoxPanel.setMinimumSize(minimumDimension);
        checkBoxPanel.setPreferredSize(dimension);
        checkBoxPanel.setMaximumSize(dimension);
    }

    /**
     * Updates the main (all) check box based on the current status of other
     * property check boxes.
     * <p>
     * If any of the other check boxes is not selected the main check will be
     * also unselected. If all the other check boxes are selected then the main
     * check box will be also selected.
     */
    private void updateMainCheckBox() {
        for (JCheckBox checkBox : checkBoxes) {
            if (!checkBox.isSelected()) {
                allCheckBox.setSelected(false);
                return;
            }
        }
        allCheckBox.setSelected(true);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked all check boxes will be selected and the appropriate
     * listeners will be notified
     */
    @Override
    public void reset() {
        allCheckBox.setSelected(true);
        for (JCheckBox checkBox : checkBoxes) {
            if (!checkBox.isSelected()) {
                checkBox.setSelected(true);
                checkBoxClicked(checkBox.getText(), checkBox.isSelected());
            }
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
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

        javax.swing.GroupLayout checkBoxPanelLayout = new javax.swing.GroupLayout(checkBoxPanel);
        checkBoxPanel.setLayout(checkBoxPanelLayout);
        checkBoxPanelLayout.setHorizontalGroup(
            checkBoxPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        checkBoxPanelLayout.setVerticalGroup(
            checkBoxPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 169, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(labelPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 290, Short.MAX_VALUE)
                .addGap(0, 0, 0))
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
