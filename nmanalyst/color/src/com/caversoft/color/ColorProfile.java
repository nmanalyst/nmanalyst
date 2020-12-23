package com.caversoft.color;

import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.color.strategy.ColoringStrategyParameter;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.util.Lookup;

/**
 * Color profile summarizes current color settings for all elements of a single
 * structure or selection.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ColorProfile {

    /**
     * Log.
     */
    protected Logger log = Logger.getLogger(getClass().getName());
    /**
     * Color controller.
     */
    protected ColorController colorController;
    /**
     * Coloring strategies in use. (Must ask specifically for their coloring
     * type).
     */
    protected Map<ColoringType, ColoringStrategy> currentStrategies;
    /**
     * Active coloring strategy. Profile implicitly returns colors assigned by
     * this strategy when not asking for any coloring type.
     */
    protected ColoringStrategy coloringStrategy;
    /**
     * Colors mapped according to coloring types and strategies.
     */
    protected Map<ColoringType, Map<ColoringStrategy, Map<Integer, Color>>> strategies;
    /**
     * Parameters used by coloring strategies, e.g., thresholds.
     */
    protected Map<ColoringStrategy, Map<ColoringStrategyParameter<?>, Object>> parameters;
    protected Map<ColoringStrategy, Set<ColoringStrategyParameter<?>>> userParameters;
    /**
     * Active coloring scheme.
     */
    protected ColorScheme activeScheme;
    /**
     * Flag for current scheme changed.
     */
    protected boolean schemeChanged;
    /**
     * Corresponding coloring group.
     */
    protected ColoringGroup coloringGroup;

    /**
     * Creates new color profile according to colorController specified.
     *
     * @param controller specific color controller
     * @param group coloring group
     */
    public ColorProfile(ColorController controller, ColoringGroup group) {
        this(controller, group, true);
    }

    /**
     * Creates new color profile according to color controller specification.
     * This constructor allows to instantiate empty color profile which can be
     * used for deserialization from workspace.
     *
     * @param controller specific color controller
     * @param group
     * @param useDefaultStrategies whether to initialize default coloring
     *   strategies
     */
    public ColorProfile(ColorController controller, ColoringGroup group, boolean useDefaultStrategies) {
        this.colorController = controller;
        strategies = new HashMap<>();
        parameters = new HashMap<>();
        userParameters = new HashMap<>();
        currentStrategies = new HashMap<>();
        this.coloringGroup = group;
        // add default strategies if necessary
        if (useDefaultStrategies) {
            init();
        }
    }

    /**
     * Returns color based on currently active coloring strategy and element
     * index.
     *
     * @param index
     * @return
     */
    public Color getColor(int index) {
        return coloringStrategy.getColor(index, this);
    }

    /**
     * Gets color based on currently used coloring type and element index.
     *
     * @param type
     * @param index
     * @return
     */
    public Color getColor(ColoringType type, int index) {
        return currentStrategies.get(type).getColor(index, this);
    }

    /**
     * Returns color based on given coloring strategy and index.
     *
     * @param strategy
     * @param index
     * @return color for given coloring strategy with given index
     */
    public Color getColor(ColoringStrategy strategy, int index) {
        return strategy.getColor(index, this);
    }

    /**
     * Gets colors related to coloring strategy.
     *
     * @param strategy
     * @return color array belonging to coloring strategy
     */
    public Map<Integer, Color> getColors(ColoringStrategy strategy) {
        return strategies.get(strategy.getType()).get(strategy);
    }

    /**
     * Sets color of some element according to given index and active coloring
     * strategy.
     *
     * @param index element index
     * @param color color to be set
     */
    public void setColor(int index, Color color) {
        coloringStrategy.setColor(index, color, this);
    }

    /**
     * Sets color of some element according to given index and coloring type.
     *
     * @param type
     * @param index element index
     * @param color color to be set
     */
    public void setColor(ColoringType type, int index, Color color) {
        currentStrategies.get(type).setColor(index, color, this);
    }

    /**
     * Sets color of some element according to given coloring strategy.
     *
     * @param strategy
     * @param index element index
     * @param color color to be set
     */
    public void setColor(ColoringStrategy strategy, int index, Color color) {
        strategy.setColor(index, color, this);
    }

    public <T> T getParameter(ColoringStrategy strategy, ColoringStrategyParameter<T> parameter) {
        Object value = getParameters(strategy).get(parameter);
        return parameter.getType().cast(value);
    }
    
    /**
     * Sets {@code value} as a {@code parameter}'s value for the {@code strategy}
     * and marks the value it as user provided.
     * <p>
     * For more info on user the provided parameter see {@link }.
     * 
     * @param strategy
     * @param parameter
     * @param value 
     */
    public void setParameter(ColoringStrategy strategy, ColoringStrategyParameter<?> parameter, Object value) {
        setParameter(strategy, parameter, value, true);
    }
    
    private void setParameter(ColoringStrategy strategy, ColoringStrategyParameter<?> parameter, Object value, boolean user) {
        if (parameter.getType().isInstance(value)) {
            getParameters(strategy).put(parameter, value);
            if (user) {
                getUserParameters(strategy).add(parameter);
            }
        } else {
            log.log(Level.SEVERE, "Value of type {0} does not match coloring strategy parameter {1} of type {2}",
                    new Object[] { value.getClass().getName(), parameter.getName(), parameter.getType().getName() });
        }
    }
    
    /**
     * Returns whether a {@code strategy}'s {@code parameter} has a user
     * provided value.
     * 
     * @param strategy coloring strategy
     * @param parameter coloring strategy parameter
     * 
     * @return {@code true} if the value is user provided, {@code false}
     *   otherwise
     */
    public boolean hasUserValue(ColoringStrategy strategy, ColoringStrategyParameter<?> parameter) {
        return getUserParameters(strategy).contains(parameter);
    }
    
    private Map<ColoringStrategyParameter<?>, Object> getParameters(ColoringStrategy strategy) {
        return parameters.computeIfAbsent(strategy, cs -> new HashMap<>()); 
    }
    
    private Set<ColoringStrategyParameter<?>> getUserParameters(ColoringStrategy strategy) {
        return userParameters.computeIfAbsent(strategy, cs -> new HashSet<>());
    }
    
    /**
     * Sets given color scheme to active or currently used strategy.
     *
     * @param scheme
     */
    public void setColorScheme(ColorScheme scheme) {
        activeScheme = scheme;
        if (coloringStrategy.getName().equals(scheme.getColoringStrategyName())) {
            coloringStrategy.setColorScheme(scheme, this);
        } else if (currentStrategies.get(colorController.getColoringType(scheme.getColoringTypeName())).getName().equals(scheme.getColoringStrategyName())) {
            // tries to set the color scheme to currently used strategy
            ColoringStrategy strategy = currentStrategies.get(colorController.getColoringType(scheme.getColoringTypeName()));
            strategy.setColorScheme(scheme, this);
        }
    }

    /**
     * Gets all active coloring strategies.
     *
     * @return all active coloring strategies
     */
    public Collection<ColoringStrategy> getCurrentColoringStrategies() {
        return currentStrategies.values();
    }

    /**
     * Gets the currently active coloring strategy for given coloring type.
     *
     * @param type coloring type
     * @return currently active strategy for given coloring type
     */
    public ColoringStrategy getCurrentColoringStrategy(ColoringType type) {
        return currentStrategies.get(type);
    }

    /**
     * Gets coloring strategy based on given coloring type.
     *
     * @param type coloring type
     * @return coloring strategy based on given coloring type
     */
    public ColoringStrategy getColoringStrategy(ColoringType type) {
        return currentStrategies.get(type);
    }

    /**
     * Gets an active strategy.
     *
     * @return An active coloring strategy.
     */
    public ColoringStrategy getColoringStrategy() {
        return coloringStrategy;
    }

    /**
     * Gets an active coloring scheme. Note: might be {@code null}.
     * <p>
     * TODO think about using Optional
     *
     * @return active scheme, or {@code null} if there are no schemes associated
     *   with the current strategy
     */
    public ColorScheme getActiveScheme() {
        return activeScheme;
    }

    /**
     * Gets an active rendering strategy group.
     *
     * @return An active rendering strategy group.
     */
    public ColoringGroup getColoringGroup() {
        return coloringGroup;
    }

    /**
     * Sets active coloring strategy
     *
     * @param type
     */
    public void setColoringStrategy(ColoringType type) {
        coloringStrategy = currentStrategies.get(type);
    }

    public boolean isSchemeChanged() {
        return schemeChanged;
    }

    public void setSchemeChanged(boolean schemeChanged) {
        this.schemeChanged = schemeChanged;
    }

    /**
     * Sets active coloring strategy.
     *
     * @param strategy
     */
    public void setColoringStrategy(ColoringStrategy strategy) {
        addColoringStrategy(strategy);
        addCurrentColoringStrategy(strategy);
        coloringStrategy = strategy;
        ColorSchemeManager manager = Lookup.getDefault().lookup(ColorSchemeManager.class);
        activeScheme = manager.getDefaultColorScheme(strategy);
    }

    /**
     * Gets all coloring strategies contained in the profile.
     *
     * @return all coloring strategies
     */
    public Map<ColoringType, Map<ColoringStrategy, Map<Integer, Color>>> getColoringStrategies() {
        return Collections.unmodifiableMap(strategies);
    }

    /**
     * @return type of current coloring strategy.
     */
    public ColoringType getColoringType() {
        return coloringStrategy.getType();
    }

    /**
     * Adds default coloring strategy for each existing coloring type. Sets
     * these coloring strategies as currently used. Activates strategy with
     * coloring type with highest priority.
     */
    private void init() {
        for (ColoringType coloringType : colorController.getColoringTypes()) {
            ColoringStrategy defaultStrategy = colorController.getDefaultColoringStrategy(coloringType);
            addColoringStrategy(defaultStrategy);
            addCurrentColoringStrategy(defaultStrategy);
        }
    }

    /**
     * Adds coloring strategy to the profile.
     *
     * @param strategy
     */
    public void addColoringStrategy(ColoringStrategy strategy) {
        Map<ColoringStrategy, Map<Integer, Color>> typeStrategies = strategies.get(strategy.getType());
        if (typeStrategies == null) {
            // add coloring type
            typeStrategies = new HashMap<>();
            strategies.put(strategy.getType(), typeStrategies);
        }
        // lazy strategy initialization
        if (!typeStrategies.containsKey(strategy)) {
            // color array for the strategy is generated and stored
            typeStrategies.put(strategy, strategy.init());
            // parameters are set to default values
            strategy.getParameters().forEach(p -> {
                setParameter(strategy, p, p.getDefaultValue(), false);
            });
        }
    }

    /**
     * Assigns active coloring strategy.
     *
     * @param strategy coloring strategy to be assigned as active.
     */
    public void addCurrentColoringStrategy(ColoringStrategy strategy) {
        currentStrategies.put(strategy.getType(), strategy);
    }

    public boolean hasColoringStrategy(ColoringStrategy strategy) {
        if (!strategies.containsKey(strategy.getType())) {
            return false;
        }
        return strategies.get(strategy.getType()).containsKey(strategy);
    }

    void copy(ColorProfile other) {
        colorController = other.colorController;
        strategies.clear();

        for (Map.Entry<ColoringType, Map<ColoringStrategy, Map<Integer, Color>>> tmp1 : other.strategies.entrySet()) {
            strategies.put(tmp1.getKey(), new HashMap<>());
            for (Map.Entry<ColoringStrategy, Map<Integer, Color>> tmp2 : tmp1.getValue().entrySet()) {
                strategies.get(tmp1.getKey()).put(tmp2.getKey(), new HashMap<>());
                for (Map.Entry<Integer, Color> tmp3 : tmp2.getValue().entrySet()) {
                    strategies.get(tmp1.getKey()).get(tmp2.getKey()).put(tmp3.getKey(), new Color(tmp3.getValue()));
                }
            }
        }

        currentStrategies.clear();
        currentStrategies.putAll(other.currentStrategies);

        coloringStrategy = other.coloringStrategy;
        activeScheme = other.activeScheme;
        schemeChanged = other.schemeChanged;
        coloringGroup = other.coloringGroup;
    }
    
}
