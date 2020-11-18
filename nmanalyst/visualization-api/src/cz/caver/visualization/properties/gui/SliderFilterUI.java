package cz.caver.visualization.properties.gui;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.gui.rangeslider.RangeSlider;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.text.DecimalFormat;
import java.util.Set;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import org.jfree.data.Range;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The UI for setting a single property filter.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SliderFilterUI extends AbstractFilterUI<QuantitativeProperty_OLD<IDataItem_OLD>> {

    /**
     * The scaling factor for property values - the higher number the higher
     * precision on slider.
     */
    private final double PRECISION_FACTOR = 100;
    /**
     * The range slider.
     */
    private final RangeSlider rangeSlider = new RangeSlider();
    /**
     * The current range.
     */
    private Range range = new Range(0, 0);
    /**
     * The flag used to suppress the events in initialization phase.
     */
    private boolean notify;

    /**
     * Creates a new filter panel for a specified property and controlled
     * datasets.
     *
     * @param property the controlled property
     * @param datasets the controlled datasets
     * @throws IllegalArgumentException if {@code property} is {@code null}
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
    public SliderFilterUI(final QuantitativeProperty_OLD<IDataItem_OLD> property, Set<IDataset<? extends IDataItem_OLD>> datasets) throws IllegalArgumentException {
        super(CodeUtils.requireNonNull(property, "properties"), CodeUtils.requireNonNull(datasets, "datasets"));

        initComponents();

        // Set layout for range slider.
        rangeSliderPanel.setLayout(new BorderLayout());
        rangeSliderPanel.add(rangeSlider);
        rangeSlider.setBackground(getBackground());

        // Make sure that some important values are not overriden by NetBeans GUI modeler.
        this.setPreferredSize(new Dimension(0, 80));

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

        propertyNameLabel.setText(String.format("%s", property.getName()));
        update();
    }

    /**
     * Sets a new dataset to be controlled by this filter.
     *
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
//    public void setDataset(AbstractVisDataset dataset) throws IllegalArgumentException {
//        this.dataset = CodeUtils.checkNull(dataset, "dataset");
//        update();
//    }
    /**
     * {@inheritDoc}
     */
    @Override
    public final void update() {
        notify = false; // Suppresses the outgoing notifications.
        // Finds the overall range
        double min = Double.MAX_VALUE;
        double max = Double.MIN_VALUE;
        double filterMin = Double.MAX_VALUE;
        double filterMax = Double.MIN_VALUE;
        for (IDataset dataset : datasets) {
            QuantitativeProperty_OLD quantitativeProperty = (QuantitativeProperty_OLD) property;
            Range datasetRange = dataset.getPropertyValuesRange(PropertyController_OLD.getDefault().getIdentifier(property), false);
            min = Math.min(min, datasetRange.getLowerBound());
            max = Math.max(max, datasetRange.getUpperBound());

            Range filterRange = dataset.getRangeFilter(property);
            filterMin = Math.min(filterMin, filterRange.getLowerBound());
            filterMax = Math.max(filterMax, filterRange.getUpperBound());
        }
        range = new Range(min, max);

        DecimalFormat formater = new DecimalFormat("#0.0");
        minimumLabel.setText(formater.format(range.getLowerBound()));
        maximumLabel.setText(formater.format(range.getUpperBound()));

        // The slider will be little bit outsided the boundaries.
        rangeSlider.setMinimum((int) Math.floor(range.getLowerBound() * PRECISION_FACTOR));
        rangeSlider.setMaximum((int) Math.ceil(range.getUpperBound() * PRECISION_FACTOR));
        rangeSlider.setValue((int) Math.floor(filterMin * PRECISION_FACTOR));
        rangeSlider.setUpperValue((int) Math.floor(filterMax * PRECISION_FACTOR));

        SpinnerNumberModel minSpinnerModel = (SpinnerNumberModel) minValueSpinner.getModel();
        minSpinnerModel.setMinimum(range.getLowerBound());
        minSpinnerModel.setMaximum(range.getUpperBound());
        minSpinnerModel.setValue(filterMin);

        SpinnerNumberModel maxSpinnerModel = (SpinnerNumberModel) maxValueSpinner.getModel();
        maxSpinnerModel.setMinimum(range.getLowerBound());
        maxSpinnerModel.setMaximum(range.getUpperBound());
        maxSpinnerModel.setValue(filterMax);

        invertCheckBox.setSelected(datasets.iterator().next().hasInvertedFilterRange(property)); // TODO fix that only first is included
        notify = true;
    }

    /**
     * Invoked when slider, min or max spinner value is changed.
     * <p>
     * When invoked the property filter threshold will be updated. Additionally,
     * the values of the spinners and slider will be synchronized.
     *
     * @param spinner the flag determining whether the method was invoked due to
     * the slider changed or sinner change
     *
     */
    private void filterRangeChanged(boolean spinner) {
        if (notify) {
            Range filterRange = null;
            if (spinner) {
                double minValue = rangeSlider.getValue() / PRECISION_FACTOR;
                double maxValue = rangeSlider.getUpperValue() / PRECISION_FACTOR;

                // As the slider can get outside the boundaries the correction is needed.
                minValue = Math.min(minValue, range.getUpperBound());
                minValue = Math.max(minValue, range.getLowerBound());
                maxValue = Math.min(maxValue, range.getUpperBound());
                maxValue = Math.max(maxValue, range.getLowerBound());
                // Suppresses the dataset notifications in order to avoid multiple redrawings.
                minValueSpinner.setValue(minValue);
                maxValueSpinner.setValue(maxValue);
                filterRange = new Range(minValue, maxValue);
            } else {
                double minValue = (double) minValueSpinner.getValue();
                double maxValue = (double) maxValueSpinner.getValue();
                if (maxValue > minValue) {
                    filterRange = new Range(minValue, maxValue);
                }
            }
            if (filterRange != null && (!rangeSlider.getValueIsAdjusting() || live)) {
                for (IDataset dataset : datasets) {
                    dataset.setRangeFilter(property, filterRange);
                }
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked it resets the slider value to the minimum and sets inverted
     * to false.
     */
    @Override
    public void reset() {
        // The change events will take care of propagating the new values to the dataset.
        rangeSlider.setValue(rangeSlider.getMinimum());
        rangeSlider.setUpperValue(rangeSlider.getMaximum());

        SpinnerNumberModel spinner = (SpinnerNumberModel) minValueSpinner.getModel();
        spinner.setValue(spinner.getMinimum());

        invertCheckBox.setSelected(false);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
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
        controlsPanel = new javax.swing.JPanel();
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

        org.openide.awt.Mnemonics.setLocalizedText(minimumLabel, org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.minimumLabel.text")); // NOI18N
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

        org.openide.awt.Mnemonics.setLocalizedText(maximumLabel, org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.maximumLabel.text")); // NOI18N
        sliderPanel.add(maximumLabel);

        add(sliderPanel, java.awt.BorderLayout.CENTER);

        exactValuePanel.setBackground(new java.awt.Color(255, 255, 255));
        exactValuePanel.setLayout(new javax.swing.BoxLayout(exactValuePanel, javax.swing.BoxLayout.Y_AXIS));

        org.openide.awt.Mnemonics.setLocalizedText(propertyNameLabel, org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.propertyNameLabel.text")); // NOI18N
        exactValuePanel.add(propertyNameLabel);

        controlsPanel.setBackground(new java.awt.Color(255, 255, 255));
        controlsPanel.setToolTipText(org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.controlsPanel.toolTipText")); // NOI18N
        controlsPanel.setMinimumSize(new java.awt.Dimension(0, 0));
        controlsPanel.setLayout(new javax.swing.BoxLayout(controlsPanel, javax.swing.BoxLayout.LINE_AXIS));

        minValueSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0d, null, null, 0.10000000149011612d));
        controlsPanel.add(minValueSpinner);

        maxValueSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0d, null, null, 1.0d));
        controlsPanel.add(maxValueSpinner);

        invertCheckBox.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(invertCheckBox, org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.invertCheckBox.text")); // NOI18N
        invertCheckBox.setToolTipText(org.openide.util.NbBundle.getMessage(SliderFilterUI.class, "SliderFilterUI.invertCheckBox.toolTipText")); // NOI18N
        invertCheckBox.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                invertCheckBoxStateChanged(evt);
            }
        });
        controlsPanel.add(invertCheckBox);

        exactValuePanel.add(controlsPanel);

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
        datasets.forEach((dataset) -> {
            if (invertCheckBox.isSelected() != dataset.hasInvertedFilterRange(property)) {
                dataset.invertFilterRange(property);
            }
        });
    }//GEN-LAST:event_invertCheckBoxStateChanged

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel controlsPanel;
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
