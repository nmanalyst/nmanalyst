package com.caversoft.color.strategy;

import java.util.Objects;

/**
 * Coloring strategy parameter, e.g., Range.
 * 
 * @param <T> parameter type
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class ColoringStrategyParameter<T> {
    
    protected String name;
    protected Class<T> type;
    protected T defaultValue;

    public ColoringStrategyParameter(String name, Class<T> type, T defaultValue) {
        this.name = name;
        this.type = type;
        this.defaultValue = defaultValue;
    }
    
    public String getName() {
        return name;
    }

    public Class<T> getType() {
        return type;
    }
    
    public T getDefaultValue() {
        return defaultValue;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 17 * hash + Objects.hashCode(this.name);
        hash = 17 * hash + Objects.hashCode(this.type);
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final ColoringStrategyParameter<?> other = (ColoringStrategyParameter<?>) obj;
        if (!Objects.equals(this.name, other.name)) {
            return false;
        }
        if (!Objects.equals(this.type, other.type)) {
            return false;
        }
        return true;
    }
    
    /**
     * Representation of float numeric coloring strategy parameter.
     */
    public static class Float extends Numeric<java.lang.Float> {
        
        public Float(String name, java.lang.Float defaultValue, java.lang.Float min, java.lang.Float max, java.lang.Float step) {
            super(name, java.lang.Float.class, defaultValue, min, max, step);
        }
        
    }
    
    /**
     * Base class for numeric coloring strategy parameters.
     * 
     * @param <T> 
     */
    private abstract static class Numeric<T extends Number & Comparable<T>> extends ColoringStrategyParameter<T> {

        protected T min;
        protected T max;
        protected T step;

        public Numeric(String name, Class<T> type, T defaultValue, T min, T max, T step) {
            super(name, type, defaultValue);
            this.min = min;
            this.max = max;
            this.step = step;
        }

        public T getMin() {
            return min;
        }

        public T getMax() {
            return max;
        }

        public T getStep() {
            return step;
        }
        
    }
    
    /**
     * Representation of {@code enum} type coloring strategy parameter.
     * 
     * @param <T> specific {@code enum} type
     */
    public static class Enum<T extends java.lang.Enum<T>> extends ColoringStrategyParameter<T> {
        
        private T[] values;
        
        public Enum(String name, Class<T> type, T defaultValue, Class<T> clazz) {
            super(name, type, defaultValue);
            values = clazz.getEnumConstants();
        }

        public T[] getValues() {
            return values;
        }
        
    }
    
}
