package com.caversoft.console.variables;

import java.util.Objects;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public abstract class AbstractVariable<T> implements Variable<T>, Comparable<AbstractVariable<T>> {

    protected String name;
    protected Class<T> type;
    protected T value;
    protected String description;
    protected String hint;

    public AbstractVariable(String name, Class<T> type) {
        this(name, type, "", "");
    }
    
    public AbstractVariable(String name, Class<T> type, String description) {
        this(name, type, description, "");
    }
    
    public AbstractVariable(String name, Class<T> type, String description, String hint) {
        this.name = name;
        this.type = type;
        this.description = description;
        this.hint = hint;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Class<T> getType() {
        return type;
    }

    @Override
    public T getValue() {
        return value;
    }

    @Override
    public void setValue(T value) {
        this.value = value;
    }
    
    @Override
    public String toString() {
        return print();
    }
    
    @Override
    public int compareTo(AbstractVariable<T> o) {
        return name.compareTo(o.getName());
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof AbstractVariable<?>)) {
            return false;
        }

        AbstractVariable<?> av = (AbstractVariable<?>) obj;

        return name.equals(av.getName());
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 83 * hash + Objects.hashCode(name);        
        return hash;
    }
    
    @Override
    public String getDescription() {
        return description;
    }
    
    @Override
    public void setDescription(String desc) {
        this.description = desc;
    }
    
    @Override
    public String getHint() {
        return hint;
    }
    
    @Override
    public void setHint(String hint) {
        this.hint = hint;
    }
    
}
