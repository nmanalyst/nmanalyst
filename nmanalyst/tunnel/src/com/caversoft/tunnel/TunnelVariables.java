package com.caversoft.tunnel;

import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.console.variables.VariableUtils;
import com.caversoft.console.variables.VariablesEngine;
import com.caversoft.console.variables.VariablesList;
import com.caversoft.console.variables.exceptions.MultipleVariablesFoundException;
import com.caversoft.console.variables.exceptions.VariableExistsException;
import com.caversoft.console.variables.exceptions.VariableNotFoundException;
import com.caversoft.console.variables.exceptions.WrongValueException;
import com.caversoft.console.variables.types.BoundBooleanVariable;
import com.caversoft.console.variables.types.BoundDoubleVariable;
import com.caversoft.console.variables.types.BoundIntegerVariable;
import com.caversoft.console.variables.types.BoundStringVariable;
import com.caversoft.console.variables.types.IntArrayVariable;
import com.caversoft.console.variables.types.StringArrayVariable;
import com.caversoft.log.Log;
import com.caversoft.tunnel.controller.TunnelController;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Properties;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.openide.util.Lookup;

/**
 * Tunnel console variables.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TunnelVariables {
    
    private static Log log = new Log(TunnelVariables.class);
    
    // variables for tunnel computation
    public static final String NAMESPACE = "tunnels";
    
    public static enum Variable {
        
        probeRadius,
        maximumDistance,
        desiredRadius,
        approximation,
        shellDepth,
        shellRadius,
        clusteringThreshold,
        fromFrame,
        toFrame,
        sparsity,
        startingResidues,
        startingAtoms,
        preferredTargetDir,
        includedResidueTypes,
        excludedResidueTypes,
        excludedResidues,
        excludedAtoms,
        saveVisualization;
        
        private final String name;
        private final String description;

        private Variable() {
            Properties vp = getVariableProperties();
            String key = name();
            name = vp.getProperty(key + ".name");
            description = vp.getProperty(key + ".description");
        }
        
        public String getFullName() {
            return String.format("%s%s%s", NAMESPACE, VariablesList.NAMESPACE_SEPARATOR, name);
        }
        
        public String getDescription() {
            return description;
        }
        
    }
    
    private static Properties variableProperties;
    
    static void init() {
        VariablesEngine ve = Lookup.getDefault().lookup(VariablesEngine.class);
        TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
        Caver3Params cp = tc.getParams();
        try {
            // tunnel computation variables
            addDoubleVariable(ve, Variable.probeRadius, cp, Caver3Params.Property.minProbeRadius);
            addDoubleVariable(ve, Variable.maximumDistance, cp, Caver3Params.Property.maxDistance);
            addDoubleVariable(ve, Variable.desiredRadius, cp, Caver3Params.Property.desiredRadius);
            addIntegerVariable(ve, Variable.approximation, cp, Caver3Params.Property.approximationNumber);
            addDoubleVariable(ve, Variable.shellDepth, cp, Caver3Params.Property.shellDepth);
            addDoubleVariable(ve, Variable.shellRadius, cp, Caver3Params.Property.shellRadius);
            addDoubleVariable(ve, Variable.clusteringThreshold, cp, Caver3Params.Property.clusteringThreshold);
            addIntegerVariable(ve, Variable.fromFrame, cp, Caver3Params.Property.startFrame);
            addIntegerVariable(ve, Variable.toFrame, cp, Caver3Params.Property.endFrame);
            addIntegerVariable(ve, Variable.sparsity, cp, Caver3Params.Property.sparsity);
            PreferredTargetDirAdapter ptda = new PreferredTargetDirAdapter(cp);
            addStringVariable(ve, Variable.preferredTargetDir, ptda, Caver3Params.Property.preferredTargetDir);
            ve.addVariable(new StartingAtoms(cp));
            ve.addVariable(new StartingResidues(cp));
            ve.addVariable(new IncludedResidueTypes(cp));
            ve.addVariable(new ExcludedResidueTypes(cp));
            ve.addVariable(new ExcludedResidues(cp));
            ve.addVariable(new ExcludedAtoms(cp));
            addBooleanVariable(ve, Variable.saveVisualization, cp, Caver3Params.Property.saveVisualization);
        } catch (VariableExistsException ex) {
            log.error("Error registering tunnel variables", ex);
        }
    }
    
    private static Properties getVariableProperties() {
        if (variableProperties == null) {
            variableProperties = new Properties();
            try {
                variableProperties.load(TunnelVariables.class.getResourceAsStream("TunnelVariables.properties"));
            } catch (IOException ex) {
                // never happens
            }
        }
        return variableProperties;
    }
    
    private static void addBooleanVariable(VariablesEngine ve, Variable variable, Object bean, Enum<?> property)
            throws VariableExistsException {
        ve.addVariable(new BoundBooleanVariable(variable.getFullName(), variable.getDescription(), bean, property.name()));
    }
    
    private static void addDoubleVariable(VariablesEngine ve, Variable variable, Object bean, Enum<?> property)
            throws VariableExistsException {
        ve.addVariable(new BoundDoubleVariable(variable.getFullName(), variable.getDescription(), bean, property.name()));
    }
    
    private static void addIntegerVariable(VariablesEngine ve, Variable variable, Object bean, Enum<?> property)
            throws VariableExistsException {
        ve.addVariable(new BoundIntegerVariable(variable.getFullName(), variable.getDescription(), bean, property.name()));
    }
    
    private static void addStringVariable(VariablesEngine ve, Variable variable, Object bean, Enum<?> property)
            throws VariableExistsException {
        ve.addVariable(new BoundStringVariable(variable.getFullName(), variable.getDescription(), bean, property.name()));
    }
    
    public static class PreferredTargetDirAdapter {
        
        private final Caver3Params caverParams;
        private PropertyChangeListener listener;

        public PreferredTargetDirAdapter(Caver3Params caverParams) {
            this.caverParams = caverParams;
            this.caverParams.addPropertyChangeListener(Caver3Params.Property.preferredTargetDir,
                    (PropertyChangeEvent evt) -> {
                if (listener != null) {
                    String oldValue = ((File) evt.getOldValue()).getPath();
                    String newValue = ((File) evt.getNewValue()).getPath();
                    listener.propertyChange(new PropertyChangeEvent(this,
                            Caver3Params.Property.preferredTargetDir.name(), oldValue, newValue));
                }
            });
        }
        
        public String getPreferredTargetDir() {
            return caverParams.getPreferredTargetDir().getPath();
        }
        
        public void setPreferredTargetDir(String preferredTargetDir) {
            caverParams.setPreferredTargetDir(new File(preferredTargetDir));
        }
        
        public void addPropertyChangeListener(PropertyChangeListener listener) {
            this.listener = listener;
        }
        
        public void addPropertyChangeListener(String property, PropertyChangeListener listener) {
            this.listener = listener;
        }
        
        public void removePropertyChangeListener(PropertyChangeListener listener) {
            this.listener = null;
        }
        
        public void removePropertyChangeListener(String property, PropertyChangeListener listener) {
            this.listener = null;
        }
        
    }
    
    private static class StartingResidues extends StringArrayVariable {
        
        private final Caver3Params caverParams;
        
        public StartingResidues(Caver3Params params) {
            super(Variable.startingResidues.getFullName(), Variable.startingResidues.getDescription());
            this.caverParams = params;
            this.caverParams.addPropertyChangeListener(Caver3Params.Property.startingResidues,
                    (PropertyChangeEvent evt) -> {
                log.debug("propertyChange: " + evt);
                VariableUtils.trySetValue(StartingResidues.this, getStartingResiduesValue());
            });
            // init value
            value = getStartingResiduesValue();
        }

        private String[] getStartingResiduesValue() {
            return StartingResidues.this.caverParams
                            .getStartingResidues().toArray(new String[0]);
        }
        
        @Override
        public void parseValue(String value) throws WrongValueException {
            log.debug("parseValue: " + value);
            super.parseValue(value);
            caverParams.setStartingResidues(new HashSet<>(Arrays.asList(this.value)));
        }

        @Override
        public void setValue(String[] value) {
            log.debug("setValue: " + StringUtils.join(value, ' '));
            super.setValue(value);
            caverParams.setStartingResidues(new HashSet<>(Arrays.asList(this.value)));
        }
        
    }
    
    private static class StartingAtoms extends StringArrayVariable {
        
        private final Caver3Params caverParams;
        
        public StartingAtoms(Caver3Params params) {
            super(Variable.startingAtoms.getFullName(), Variable.startingAtoms.getDescription());
            this.caverParams = params;
            this.caverParams.addPropertyChangeListener(Caver3Params.Property.startingAtoms,
                    (PropertyChangeEvent evt) -> {
                log.debug("propertyChange: " + evt);
                VariableUtils.trySetValue(StartingAtoms.this, getStartingAtomsValue());
            });
            // init value
            value = getStartingAtomsValue();
        }

        private String[] getStartingAtomsValue() {
            return StartingAtoms.this.caverParams.getStartingAtoms().stream()
                    .map(a -> Integer.toString(a)).toArray(String[]::new);
        }
        
        @Override
        public void parseValue(String value) throws WrongValueException {
            log.debug("parseValue: " + value);
            super.parseValue(value);
            caverParams.setStartingAtoms(Arrays.stream(this.value)
                    .map(Integer::parseInt).collect(Collectors.toSet()));
        }

        @Override
        public void setValue(String[] value) {
            log.debug("setValue: " + StringUtils.join(value, ' '));
            super.setValue(value);
            caverParams.setStartingAtoms(Arrays.stream(this.value)
                    .map(Integer::parseInt).collect(Collectors.toSet()));
        }
        
    }
    
    private static class IncludedResidueTypes extends StringArrayVariable {
        
        private final Caver3Params caverParams;
        
        public IncludedResidueTypes(Caver3Params params) {
            super(Variable.includedResidueTypes.getFullName(), Variable.includedResidueTypes.getDescription());
            this.caverParams = params;
            this.caverParams.addPropertyChangeListener(Caver3Params.Property.includedResidueTypes,
                    (PropertyChangeEvent evt) -> {
                VariableUtils.trySetValue(IncludedResidueTypes.this, getIncludedResidueTypesValue());
            });
            // init value
            value = getIncludedResidueTypesValue();
        }

        private String[] getIncludedResidueTypesValue() {
            return IncludedResidueTypes.this.caverParams
                            .getIncludedResidueTypes().toArray(new String[0]);
        }
        
        @Override
        public void parseValue(String value) throws WrongValueException {
            super.parseValue(value);
            caverParams.setIncludedResidueTypes(new HashSet<>(Arrays.asList(this.value)));
        }

        @Override
        public void setValue(String[] value) {
            super.setValue(value);
            caverParams.setIncludedResidueTypes(new HashSet<>(Arrays.asList(this.value)));
        }
        
    }
    
    private static class ExcludedResidueTypes extends StringArrayVariable {

        private final Caver3Params caverParams;
        
        public ExcludedResidueTypes(Caver3Params params) {
            super(Variable.excludedResidueTypes.getFullName(), Variable.excludedResidueTypes.getDescription());
            this.caverParams = params;
            this.caverParams.addPropertyChangeListener(Caver3Params.Property.excludedResidueTypes,
                    (PropertyChangeEvent evt) -> {
                VariableUtils.trySetValue(ExcludedResidueTypes.this, getExcludedResidueTypesValue());
            });
            // init value
            value = getExcludedResidueTypesValue();
        }

        private String[] getExcludedResidueTypesValue() {
            return ExcludedResidueTypes.this.caverParams
                            .getExcludedResidueTypes().toArray(new String[0]);
        }
        
        @Override
        public void parseValue(String value) throws WrongValueException {
            super.parseValue(value);
            caverParams.setExcludedResidueTypes(new HashSet<>(Arrays.asList(this.value)));
        }

        @Override
        public void setValue(String[] value) {
            super.setValue(value);
            caverParams.setExcludedResidueTypes(new HashSet<>(Arrays.asList(this.value)));
        }
        
        @Override
        public String print() {
            VariablesEngine ve = Lookup.getDefault().lookup(VariablesEngine.class);
            try {
                ExcludedResidues er
                        = (ExcludedResidues) ve.getVariable(Variable.excludedResidues.getFullName());
                
                StringBuilder sb = new StringBuilder();
                sb.append(super.print());
                sb.append("\n");
                sb.append(er.printMe());
                
                return sb.toString();
            } catch (VariableNotFoundException | MultipleVariablesFoundException ex) {
                // should not happen
                return "";
            }
        }
        
        String printMe() {
            return super.print();
        }
        
    }
    
    private static class ExcludedResidues extends StringArrayVariable {
        
        private final Caver3Params caverParams;
        
        public ExcludedResidues(Caver3Params params) {
            super(Variable.excludedResidues.getFullName(), Variable.excludedResidues.getDescription());
            this.caverParams = params;
            this.caverParams.addPropertyChangeListener(Caver3Params.Property.excludedResidues,
                    (PropertyChangeEvent evt) -> {
                VariableUtils.trySetValue(ExcludedResidues.this, getExcludedResiduesValue());
            });
            // init value
            value = getExcludedResiduesValue();
        }
        
        private String[] getExcludedResiduesValue() {
            return ExcludedResidues.this.caverParams
                            .getExcludedResidues().toArray(new String[0]);
        }

        @Override
        public void parseValue(String value) throws WrongValueException {
            super.parseValue(value);
            caverParams.setExcludedResidues(new HashSet<>(Arrays.asList(this.value)));
        }

        @Override
        public void setValue(String[] value) {
            super.setValue(value);
            caverParams.setExcludedResidues(new HashSet<>(Arrays.asList(this.value)));
        }
        
        @Override
        public String print() {
            VariablesEngine ve = Lookup.getDefault().lookup(VariablesEngine.class);
            try {
                ExcludedResidueTypes ert
                        = (ExcludedResidueTypes) ve.getVariable(Variable.excludedResidueTypes.getFullName());
                
                StringBuilder sb = new StringBuilder();
                sb.append(ert.printMe());
                sb.append("\n");
                sb.append(super.print());
                
                return sb.toString();
            } catch (VariableNotFoundException | MultipleVariablesFoundException ex) {
                // should not happen
                return "";
            }
        }
        
        String printMe() {
            return super.print();
        }
        
    }
    
    private static class ExcludedAtoms extends IntArrayVariable {
        
        private final Caver3Params caverParams;
        
        public ExcludedAtoms(Caver3Params params) {
            super(Variable.excludedAtoms.getFullName(), Variable.excludedAtoms.getDescription());
            this.caverParams = params;
            this.caverParams.addPropertyChangeListener(Caver3Params.Property.excludedAtoms,
                    (PropertyChangeEvent evt) -> {
                VariableUtils.trySetValue(ExcludedAtoms.this, getExcludedAtomsValue());
            });
            // init value
            value = getExcludedAtomsValue();
        }

        private int[] getExcludedAtomsValue() {
            return ExcludedAtoms.this.caverParams
                    .getExcludedAtoms().stream().mapToInt(Integer::intValue).toArray();
        }
        
        @Override
        public void parseValue(String value) throws WrongValueException {
            super.parseValue(value);
            caverParams.setExcludedAtoms(Arrays.stream(this.value).boxed().collect(Collectors.toSet()));
        }

        @Override
        public void setValue(int[] value) {
            super.setValue(value);
            caverParams.setExcludedAtoms(Arrays.stream(this.value).boxed().collect(Collectors.toSet()));
        }
        
    }
    
}
