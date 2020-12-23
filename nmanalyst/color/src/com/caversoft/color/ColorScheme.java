package com.caversoft.color;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Color scheme, which is loaded from xml. May not contain all colors (indices can be missing). Only default color scheme defines
 * colors for all indices.
 *
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Jan Stourac <author21@nmanalyst.invalid>
 */
public class ColorScheme {

    /**
     * Type of scheme. Determines whether is scheme built-in or user defined.
     */
    public static enum SchemeType {

        BUILTIN, USER;
    }
    /**
     * Name of default color scheme.
     */
    public static final String DEFAULT_NAME = "Default";
    /**
     * Color scheme name.
     */
    private final String name;
    private final ColorScheme ancestor;
    /**
     * Scheme type. Determines whether is color scheme built-in or user defined.
     */
    private final SchemeType schemeType;
    /**
     * Coloring type name. Determines for which coloring type is the scheme meant.
     */
    private final String coloringType;
    /**
     * Coloring strategy name. Determines, for which coloring strategy is the scheme must be used.
     */
    private final String coloringStrategy;
    /**
     * Colors mapped by indices.
     */
    private final Map<Integer, Color> colorDifferences;
    private Map<Integer, Color> allColors;

    private ColorScheme(Builder b) {
        this.name = b.name;
        this.ancestor = b.ancestor;
        this.schemeType = b.schemeType;
        this.coloringType = b.coloringType;
        this.coloringStrategy = b.coloringStrategy;
        this.colorDifferences = new HashMap<>(b.colorDifferences);
    }

    /**
     * Returns name of scheme.
     *
     * @return name
     */
    public String getName() {
        return name;
    }

    /**
     * Return type of scheme.
     *
     * @return scheme type
     */
    public SchemeType getType() {
        return schemeType;
    }

    /**
     * Returns coloring type name to which scheme belongs.
     *
     * @return coloring type
     */
    public String getColoringTypeName() {
        return coloringType;
    }

    /**
     * Returns coloring strategy name to which scheme belongs.
     *
     * @return coloring strategy name
     */
    public String getColoringStrategyName() {
        return coloringStrategy;
    }

    /**
     * Returns map of all colors (not only differences).
     *
     * @return colors
     */
    public Map<Integer, Color> getColors() {
        if (ancestor == null) {
            return Collections.unmodifiableMap(colorDifferences);
        }

        if (allColors == null) {
            allColors = new HashMap<>();
            allColors.putAll(ancestor.getColors());
            allColors.putAll(colorDifferences);
        }

        return Collections.unmodifiableMap(allColors);
    }

    /**
     * Returns map of color differences between this scheme and default scheme for coloring type and coloring strategy.
     *
     * @return color differences
     */
    public Map<Integer, Color> getColorDifferences() {
        return Collections.unmodifiableMap(colorDifferences);
    }

    /**
     * Updates the scheme with a new color.
     *
     * @param index
     * @param color
     */
    public void setColor(int index, Color color) {
        if (allColors != null) {
            allColors.put(index, color);
        }
        if (colorDifferences != null) {
            colorDifferences.put(index, color);
        }
    }

    public boolean isDefault() {
        return DEFAULT_NAME.equals(name);
    }
    
    @Override
    public String toString() {
        return name;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 23 * hash + (this.name != null ? this.name.hashCode() : 0);
        hash = 23 * hash + (this.colorDifferences != null ? this.colorDifferences.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final ColorScheme other = (ColorScheme) obj;
        if ((this.name == null) ? (other.name != null) : !this.name.equals(other.name)) {
            return false;
        }
        if (this.colorDifferences != other.colorDifferences && (this.colorDifferences == null || !this.colorDifferences.equals(other.colorDifferences))) {
            return false;
        }
        return true;
    }

    /**
     * Builder for ColorScheme.
     */
    public static class Builder {

        private final String name;
        private ColorScheme ancestor;
        private SchemeType schemeType;
        private String coloringType;
        private String coloringStrategy;
        private final Map<Integer, Color> colorDifferences = new HashMap<>();

        public Builder(String name) {
            this.name = name;
        }

        /**
         * Returns name of scheme.
         *
         * @return scheme name
         */
        public String getName() {
            return name;
        }

        /**
         * Sets ancestor of this color scheme (for color differences).
         *
         * @param ancestor
         * @return
         */
        public Builder ancestor(ColorScheme ancestor) {
            this.ancestor = ancestor;
            return this;
        }

        /**
         * Sets scheme type.
         *
         * @param schemeType
         * @return
         */
        public Builder schemeType(SchemeType schemeType) {
            this.schemeType = schemeType;
            return this;
        }

        /**
         * Returns scheme type.
         *
         * @return
         */
        public SchemeType getSchemeType() {
            return schemeType;
        }

        /**
         * Sets coloring type to which scheme belongs..
         *
         * @param coloringType
         * @return
         */
        public Builder coloringType(String coloringType) {
            this.coloringType = coloringType;
            return this;
        }

        /**
         * Returns coloring type to which scheme belongs..
         *
         * @return
         */
        public String getColoringType() {
            return coloringType;
        }

        /**
         * Sets coloring strategy to which scheme belongs...
         *
         * @param coloringStrategy
         * @return
         */
        public Builder coloringStrategy(String coloringStrategy) {
            this.coloringStrategy = coloringStrategy;
            return this;
        }

        /**
         * Returns coloring strategy to which scheme belongs...
         *
         * @return coloring strategy
         */
        public String getColoringStrategy() {
            return coloringStrategy;
        }

        /**
         * Sets color.
         *
         * @param index index of color
         * @param color color
         * @return
         */
        public Builder color(int index, Color color) {
            this.colorDifferences.put(index, color);
            return this;
        }

        /**
         * Adds map of colors to differences.
         *
         * @param colors
         * @return
         */
        public Builder colors(Map<Integer, Color> colors) {
            this.colorDifferences.putAll(colors);
            return this;
        }

        /**
         * Builds immutable ColorScheme object.
         *
         * @return
         */
        public ColorScheme build() {
            return new ColorScheme(this);
        }
    }
    
}
