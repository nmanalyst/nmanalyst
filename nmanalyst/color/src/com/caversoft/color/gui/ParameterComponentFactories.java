package com.caversoft.color.gui;

import com.caversoft.color.strategy.ColoringStrategyParameter;
import java.awt.Dimension;
import java.util.stream.Stream;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JSpinner;
import javax.swing.SpinnerModel;
import javax.swing.SpinnerNumberModel;
import org.openide.modules.OnStart;

/**
 * This class provides basic component factories for coloring strategy
 * parameters.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@OnStart
public class ParameterComponentFactories implements Runnable {
    
    @Override
    public void run() {
        // float parameter factory
        DefaultColoringPanel.addParameterComponentFactory(
                ColoringStrategyParameter.Float.class,
                p -> {
                    ColoringStrategyParameter.Float fp = (ColoringStrategyParameter.Float) p;

                    SpinnerModel sm = new SpinnerNumberModel(
                            fp.getDefaultValue(),
                            fp.getMin(), fp.getMax(),
                            fp.getStep());

                    JSpinner spinner = new JSpinner(sm);
                    spinner.setEditor(new JSpinner.NumberEditor(spinner, "0.0"));
                    
                    return new ColoringStrategyParameterComponent<Float>(spinner, fp) {
                        @Override
                        public Float getValue() {
                            return (Float) spinner.getValue();
                        }

                        @Override
                        public void setValue(Object value) {
                            spinner.setValue(value);
                        }
                    };
                });
        
        // enum parameter factory
        DefaultColoringPanel.addParameterComponentFactory(
                ColoringStrategyParameter.Enum.class,
                p -> {
                    ColoringStrategyParameter.Enum<?> ep = (ColoringStrategyParameter.Enum<?>) p;

                    DefaultComboBoxModel<Object> cbm = new DefaultComboBoxModel<>();
                    Stream.of(ep.getValues())
                            .forEach(cbm::addElement);
                    cbm.setSelectedItem(ep.getDefaultValue());

                    JComboBox<Object> comboBox = new JComboBox<>(cbm);
                    
                    return new ColoringStrategyParameterComponent<Enum<?>>(comboBox, ep) {
                        @Override
                        public Enum<?> getValue() {
                            return (Enum<?>) comboBox.getSelectedItem();
                        }
                        
                        @Override
                        public void setValue(Object value) {
                            comboBox.setSelectedItem(value);
                        }
                    };
                });
    }
    
}
