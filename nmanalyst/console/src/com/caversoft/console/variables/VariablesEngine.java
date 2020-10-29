package com.caversoft.console.variables;

import com.caversoft.console.variables.exceptions.MultipleVariablesFoundException;
import com.caversoft.console.variables.exceptions.NamespaceNotExistsException;
import com.caversoft.console.variables.exceptions.VariableExistsException;
import com.caversoft.console.variables.exceptions.VariableNotFoundException;
import com.caversoft.console.variables.exceptions.WrongValueException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = VariablesEngine.class)
public class VariablesEngine {

    /**
     * Variables sorted by names.
     */
    private Map<String, Variable<?>> variables = new TreeMap<>();
    /**
     * Listeners.
     */
    private Set<VariableListener> listeners = new HashSet<>();
    
    public void addVariable(Variable<?> variable) throws VariableExistsException {
        if (variables.containsKey(variable.getName())) {
            throw new VariableExistsException(variable.getName());
        }

        variables.put(variable.getName(), variable);
    }

    public Variable<?> getVariable(String name) throws VariableNotFoundException, MultipleVariablesFoundException {
        List<Variable<?>> foundVariables = new ArrayList<>();
        
        if (variables.containsKey(name)) {
            foundVariables.add(variables.get(name));            
        } else {         
            // maybe there exists another variable(s) in namespace(s) i.e., "tunnels.variable"
            for (String key : variables.keySet()) {
                if (key.endsWith("." + name)) {
                    foundVariables.add(variables.get(key));
                }
            }
        }
        
        if (foundVariables.isEmpty()) {                      
            throw new VariableNotFoundException(name);
        } else if (foundVariables.size() > 1) {
            throw new MultipleVariablesFoundException(VariableUtils.getVariableNames(foundVariables));
        }
        
        Variable<?> variable = foundVariables.get(0);
        // TODO remove
        //fireVariableUpdateRequest(variable);
        
        return variable;
    }
    
    public <T> Variable<T> getVariable(String name, Class<T> type) throws VariableNotFoundException,
            MultipleVariablesFoundException {
        Variable<?> var = getVariable(name);
        if (!var.getType().isAssignableFrom(type)) {
            throw new VariableNotFoundException(name, type);
        }
        
        // the type is known so that it is safe to set the value
        @SuppressWarnings("unchecked")
        Variable<T> typedVar = (Variable<T>) var;
        
        return typedVar;
    }

    public <T> T getVariableValue(String variable, Class<T> type) throws VariableNotFoundException,
            MultipleVariablesFoundException {
        Variable<T> var = getVariable(variable, type);
        return var.getValue();
    }
    
    public <T> void setVariableValue(String variable, T value) throws VariableNotFoundException,
            MultipleVariablesFoundException, WrongValueException {
        @SuppressWarnings("unchecked")
        Class<T> type = (Class<T>) value.getClass();
        
        Variable<T> var = getVariable(variable, type);
        setVariableValue(var, value);
    }

    public <T> void setVariableValue(Variable<T> variable, T value) throws WrongValueException {
        T oldValue = variable.getValue();
        variable.setValue(value);
        
        // fire only when different value is set
        if (!Objects.equals(oldValue, value)) {
            fireVariableChanged(variable);
        }
    }
    
    public void parseVariableValue(String variable, String value) throws VariableNotFoundException,
            MultipleVariablesFoundException, WrongValueException {
        Variable<?> var = getVariable(variable);
        Object oldValue = var.getValue();
        var.parseValue(value);
        
        // fire only when different value is set
        if (!Objects.equals(oldValue, var.getValue())) {
            fireVariableChanged(var);
        }
    }

    /**
     * Returns the list of all variables.
     * @return 
     */
    public Set<String> getAllVariables() {
        return Collections.unmodifiableSet(variables.keySet());
    }
    
    /**
     * Get a list of all variables belonging to the given namespace.
     * @param namespace
     * @return
     * @throws NamespaceNotExistsException 
     */
    public Set<String> getAllVariablesInNamespace(String namespace) throws NamespaceNotExistsException {
        Set<String> found = new TreeSet<>();
        
        for (String var : variables.keySet()) {
            if (var.startsWith(namespace + ".")) {
                found.add(var);
            }
        }
        
        if (found.isEmpty()) {
            throw new NamespaceNotExistsException(namespace);
        }
        
        return found;
    }
    
    /**
     * Gets all known namespaces.
     * @return 
     */
    public Set<String> getAvailableNamespaces() {
        Set<String> namespaces = new TreeSet<>();
        
        for (String key : variables.keySet()) {
            if (key.contains(VariablesList.NAMESPACE_SEPARATOR)) {
                namespaces.add(key.substring(0, key.indexOf(VariablesList.NAMESPACE_SEPARATOR)));
            }
        }
        
        return namespaces;
    }
    
    public void addListener(VariableListener listener) {       
        listeners.add(listener);
    }
    
    private void fireVariableChanged(Variable<?> variable) {
        for (VariableListener listener : listeners) {
            listener.variableChanged(variable);
        }
    }
    
    private void fireVariableUpdateRequest(Variable<?> variable) {
        for (VariableListener listener : listeners) {
            listener.variableUpdateRequest(variable);
        }
    }
    
}
