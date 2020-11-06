package cz.caver.visualization.newAPI.filter.gui;

import cz.caver.gui.rangeslider.RangeSlider;
import cz.caver.visualization.newAPI.axis.AxisRange;
import cz.caver.visualization.newAPI.axis.ContinuousAxis;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.PropertyController;
import cz.caver.visualization.newAPI.filter.FilterOperation;
import cz.caver.visualization.newAPI.filter.PropertyRangeFilter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.text.DecimalFormat;
import java.util.Set;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import lombok.NonNull;

/**
 * The UI for setting a single property filter.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SliderFilterUI extends AbstractFilterUI {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The scaling factor for property values - the higher number the higher precision on slider.
     */
    private final double PRECISION_FACTOR = 100;
    /**
     * The range slider.
     */
    private final RangeSlider rangeSlider = new RangeSlider();
    /**
     * The maximum property range.
     */
    private AxisRange range = new AxisRange(0, 0);
    /**
     * The flag used to suppress the events in initialization phase.
     */
    private boolean notify;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Creates a new {@link CheckBoxFilterUI} for a specified property and a set of controlled data views.
     *
     * @param property the controlled property
     * @param views    the controlled data views
     */
    public SliderFilterUI(@NonNull IPropertyID property, @NonNull Set<IDataView<? extends IDataItem>> views) {
        super(property, views);
        initComponents();

        // Sets layout for range slider.
        rangeSliderPanel.setLayout(new BorderLayout());
        rangeSliderPanel.add(rangeSlider);
        rangeSlider.setBackground(getBackground());

        // Sets listeners.
        rangeSlider.getModel().addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                filterRangeChanged(true);
            }
        });
        minValueSpinner.getModel().addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                filterRangeChanged(false);
            }
        });
        maxValueSpinner.getModel().addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                filterRangeChanged(false);
            }
        });

        propertyNameLabel.setText(PropertyController.getDefault().getProperty(property).getName());
        update();
    }

//==============================================================================
// Methods
//==============================================================================    
    /**
     * Invoked when slider, min or max spinner value is changed.
     * <p>
     * When invoked the property filter threshold will be updated. Additionally, the values of the spinners and slider
     * will be synchronized.
     *
     * @param spinner the flag determining whether the method was invoked due to the slider changed or sinner change
     *
     */
    private void filterRangeChanged(boolean spinner) {
        if (notify) {
            AxisRange filterRange = null;
            if (spinner) {
                double minValue = rangeSlider.getValue() / PRECISION_FACTOR;
                double maxValue = rangeSlider.getUpperValue() / PRECISION_FACTOR;

                // As the slider can get outside the boundaries the correction is needed.
                minValue = Math.min(minValue, range.getEnd());
                minValue = Math.max(minValue, range.getStart());
                maxValue = Math.min(maxValue, range.getEnd());
                maxValue = Math.max(maxValue, range.getStart());
                // Suppresses the data view notifications in order to avoid multiple redrawings.
                minValueSpinner.setValue(minValue);
                maxValueSpinner.setValue(maxValue);
                filterRange = new AxisRange(minValue, maxValue);
            } else {
                double minValue = (double) minValueSpinner.getValue();
                double maxValue = (double) maxValueSpinner.getValue();
                if (maxValue > minValue) {
                    filterRange = new AxisRange(minValue, maxValue);
                }
            }
            if (filterRange != null && (!rangeSlider.getValueIsAdjusting() || live)) {
                for (IDataView<? extends IDataItem> view : views) {
                    view.addFilter(
                            new PropertyRangeFilter(
                                    property,
                                    filterRange,
                                    invertCheckBox.isSelected() ? FilterOperation.REMOVE : FilterOperation.REMOVE_COMPLEMENT));
                }
            }
        }
    }

//==============================================================================
// AbstractFilterUI
//============================================================================== 
    /**
     * {@inheritDoc}
     */
    @Override
    public final void update() {
        notify = false; // Suppresses the outgoing notifications.
        // Finds the overall range.
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double filterMin = Double.POSITIVE_INFINITY;
        double filterMax = Double.NEGATIVE_INFINITY;

        boolean selectInvertChecbox = false;
        for (IDataView<? extends IDataItem> view : views) {
            ContinuousAxis axis = (ContinuousAxis) view.getDataSource().getAxis(property, false);
            PropertyRangeFilter filter = (PropertyRangeFilter) view.getPropertyFilter(property);

            min = Math.min(min, axis.getRange().getStart());
            max = Math.max(max, axis.getRange().getEnd());

            AxisRange filterRange = filter.getRange();
            filterMin = Math.min(filterMin, filterRange.getStart());
            filterMax = Math.max(filterMax, filterRange.getEnd());
            selectInvertChecbox = filter.getOperation() == FilterOperation.REMOVE; // the value should be the same for all views
        }
        range = new AxisRange(min, max);

        DecimalFormat formater = new DecimalFormat("#0.0");
        minimumLabel.setText(formater.format(range.getStart()));
        maximumLabel.setText(formater.format(range.getEnd()));

        // The slider will be little bit outsided the boundaries.
        rangeSlider.setMinimum((int) Math.floor(range.getStart() * PRECISION_FACTOR));
        rangeSlider.setMaximum((int) Math.ceil(range.getEnd() * PRECISION_FACTOR));
        rangeSlider.setValue((int) Math.floor(filterMin * PRECISION_FACTOR));
        rangeSlider.setUpperValue((int) Math.floor(filterMax * PRECISION_FACTOR));

        SpinnerNumberModel minSpinnerModel = (SpinnerNumberModel) minValueSpinner.getModel();
        minSpinnerModel.setMinimum(range.getStart());
        minSpinnerModel.setMaximum(range.getEnd());
        minSpinnerModel.setValue(filterMin);

        SpinnerNumberModel maxSpinnerModel = (SpinnerNumberModel) maxValueSpinner.getModel();
        maxSpinnerModel.setMinimum(range.getStart());
        maxSpinnerModel.setMaximum(range.getEnd());
        maxSpinnerModel.setValue(filterMax);

        invertCheckBox.setSelected(selectInvertChecbox);
        notify = true;

        revalidate();
        repaint();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked it resets the slider value to the minimum and sets inverted to false.
     */
    @Override
    public void reset() {
        // The change events will take care of propagating the new values to the data view.
        rangeSlider.setValue(rangeSlider.getMinimum());
        rangeSlider.setUpperValue(rangeSlider.getMaximum());

        SpinnerNumberModel spinner = (SpinnerNumberModel) minValueSpinner.getModel();
        spinner.setValue(spinner.getMinimum());

        invertCheckBox.setSelected(false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Dimension getPanelSize() {
        return new Dimension(PropertyFilterPanel.DEFAULT_WIDTH, 80);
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

        sliderPanel = new javax.swing.JPanel();
        minimumLabel = new javax.swing.JLabel();
        rangeSliderPanel = new javax.swing.JPanel();
        maximumLabel = new javax.swing.JLabel();
        exactValuePanel = new javax.swing.JPanel();
        propertyNameLabel = new javax.swing.JLabel();
        controllsPanel = new javax.swing.JPanel();
        minValueSpinner = new javax.swing.JSpinner();
        maxValueSpinner = new javax.swing.JSpinner();
        invertCheckBox = new javax.swing.JCheckBox();

        setBackground(new java.awt.Color(255, 255, 255));
        setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 10, 5, 10));
        setMinimumSize(new java.awt.Dimension(300, 50));
        setPreferredSize(new java.awt.Dimension(300, 50));
        setLayout(new java.awt.BorderLayout());

        sliderPanel.setBackground(new java.awt.Color(255, 255, 255));
        sliderPanel.setMinimumSize(new java.awt.Dimension(84, 50));
        sliderPanel.setLayout(new javax.swing.BoxLayout(sliderPanel, javax.swing.BoxLayout.LINE_AXIS));

        org.openide.awt.Mnemonics.setLocalizedText(minimumLabel, org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.minimumLabel.text_1")); // NOI18N
        sliderPanel.add(minimumLabel);

        rangeSliderPanel.setBackground(new java.awt.Color(255, 102, 0));
        rangeSliderPanel.setMinimumSize(new java.awt.Dimension(0, 95));

        javax.swing.GroupLayout rangeSliderPanelLayout = new javax.swing.GroupLayout(rangeSliderPanel);
        rangeSliderPanel.setLayout(rangeSliderPanelLayout);
        rangeSliderPanelLayout.setHorizontalGroup(
            rangeSliderPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        rangeSliderPanelLayout.setVerticalGroup(
            rangeSliderPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 95, Short.MAX_VALUE)
        );

        sliderPanel.add(rangeSliderPanel);

        org.openide.awt.Mnemonics.setLocalizedText(maximumLabel, org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.maximumLabel.text_1")); // NOI18N
        maximumLabel.setToolTipText(org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.maximumLabel.toolTipText")); // NOI18N
        sliderPanel.add(maximumLabel);

        add(sliderPanel, java.awt.BorderLayout.CENTER);

        exactValuePanel.setBackground(new java.awt.Color(255, 255, 255));
        exactValuePanel.setLayout(new javax.swing.BoxLayout(exactValuePanel, javax.swing.BoxLayout.Y_AXIS));

        org.openide.awt.Mnemonics.setLocalizedText(propertyNameLabel, org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.propertyNameLabel.text_1")); // NOI18N
        propertyNameLabel.setToolTipText(org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.propertyNameLabel.toolTipText")); // NOI18N
        exactValuePanel.add(propertyNameLabel);

        controllsPanel.setBackground(new java.awt.Color(255, 255, 255));
        controllsPanel.setToolTipText(org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.controllsPanel.toolTipText")); // NOI18N
        controllsPanel.setMinimumSize(new java.awt.Dimension(0, 0));
        controllsPanel.setLayout(new javax.swing.BoxLayout(controllsPanel, javax.swing.BoxLayout.LINE_AXIS));

        minValueSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0d, null, null, 0.10000000149011612d));
        controllsPanel.add(minValueSpinner);

        maxValueSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0d, null, null, 1.0d));
        controllsPanel.add(maxValueSpinner);

        invertCheckBox.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(invertCheckBox, org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.invertCheckBox.text")); // NOI18N
        invertCheckBox.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                invertCheckBoxStateChanged(evt);
            }
        });
        invertCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                invertCheckBoxActionPerformed(evt);
            }
        });
        controllsPanel.add(invertCheckBox);

        exactValuePanel.add(controllsPanel);

        add(exactValuePanel, java.awt.BorderLayout.PAGE_START);
    }// </editor-fold>//GEN-END:initComponents

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the property threshold will be inverted.
     *
     * @param evt {@inheritDoc}
     */
    private void invertCheckBoxStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_invertCheckBoxStateChanged

    }//GEN-LAST:event_invertCheckBoxStateChanged

    private void invertCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_invertCheckBoxActionPerformed
        filterRangeChanged(false);
    }//GEN-LAST:event_invertCheckBoxActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel controllsPanel;
    private javax.swing.JPanel exactValuePanel;
    private javax.swing.JCheckBox invertCheckBox;
    private javax.swing.JSpinner maxValueSpinner;
    private javax.swing.JLabel maximumLabel;
    private javax.swing.JSpinner minValueSpinner;
    private javax.swing.JLabel minimumLabel;
    private javax.swing.JLabel propertyNameLabel;
    private javax.swing.JPanel rangeSliderPanel;
    private javax.swing.JPanel sliderPanel;
    // End of variables declaration//GEN-END:variables

}
