package com.caversoft.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.ColorSchemeManager;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import one.util.streamex.StreamEx;
import org.openide.util.Lookup;

/**
 * Abstract coloring strategy (method for coloring).
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class AbstractColoringStrategy implements ColoringStrategy {

    /**
     * Color scheme manager.
     */
    protected final ColorSchemeManager schemeManager = Lookup.getDefault().lookup(ColorSchemeManager.class);
    /**
     * Color controller.
     */
    protected ColorController controller;
    /**
     * Name of the coloring strategy.
     */
    protected final String name;
    /**
     * Group of the strategy.
     */
    protected final Set<ColoringGroup> groups;
    /**
     * Type of the strategy.
     */
    protected final ColoringType type;
    /**
     * Flag saying, whether the strategy is default among those with the same
     * coloring type.
     */
    protected final boolean isDefault;
    /**
     * Default element comparator.
     */
    protected final Comparator<Integer> DEFAULT_ELEMENT_COMPARATOR = new ElementComparator();
    
    /**
     * Initializes common properties needed by specific coloring strategies.
     * <p>
     * Shortcut to {@link AbstractColoringStrategy(ColorController, Set, ColoringType, String, boolean)}
     * 
     * @param controller color controller
     * @param group group which is colored by this strategy
     * @param type type
     * @param name name
     * @param isDefault default 
     */
    protected AbstractColoringStrategy(ColorController controller, ColoringGroup group,
            ColoringType type, String name, boolean isDefault) {
        
        this(controller, Collections.singleton(group), type, name, isDefault);
    }
    
    /**
     * Initializes common properties needed by specific coloring strategies.
     * 
     * @param controller color controller
     * @param groups groups which are colored by this strategy
     * @param type type
     * @param name name
     * @param isDefault default 
     */
    protected AbstractColoringStrategy(ColorController controller, Set<? extends ColoringGroup> groups,
            ColoringType type, String name, boolean isDefault) {
        
        this.controller = controller;
        this.groups = new HashSet<>(groups);
        this.type = type;
        this.name = name;
        this.isDefault = isDefault;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Set<ColoringGroup> getGroups() {
        return groups;
    }
    
    @Override
    public ColoringType getType() {
        return type;
    }

    @Override
    public boolean isDefault() {
        return isDefault;
    }

    /**
     * Returns color for the given index according to the specified color
     * profile. This color strategy is initialized for the color profile if it
     * was not before.
     * 
     * @param index color index
     * @param profile color profile
     * 
     * @return color for {@code index} and {@code profile}
     */
    @Override
    public Color getColor(int index, ColorProfile profile) {
        if (!profile.hasColoringStrategy(this)) {
            profile.addColoringStrategy(this);
        }
        return getColors(profile).get(index);
    }

    /**
     * Sets color for the the given index to the specified color profile. This
     * color strategy is initialized for the color profile if it was not before.
     * 
     * @param index color index
     * @param color color
     * @param profile color profile
     */
    @Override
    public void setColor(int index, Color color, ColorProfile profile) {
        if (!profile.hasColoringStrategy(this)) {
            profile.addColoringStrategy(this);
        }
        getColors(profile).put(index, color);
    }

    @Override
    public void setColorScheme(ColorScheme scheme, ColorProfile profile) {
        if (!(scheme.getColoringTypeName().equals(type.getName())) || !(scheme.getColoringStrategyName().equals(name))) {
            throw new IllegalArgumentException("Color scheme incompatible with coloring strategy!");
        } else {
            assignColorScheme(scheme, getColors(profile));
        }
    }

    /**
     * Assigns colors from the color scheme to the strategy.
     *
     * @param colorScheme source color scheme
     * @param colors target color array
     */
    protected void assignColorScheme(ColorScheme colorScheme, Map<Integer, Color> colors) {
        Map<Integer, Color> schemeColors = colorScheme.getColors();
        colors.putAll(schemeColors);
    }

    @Override
    public Map<Integer, Color> init() {
        ColorScheme defaultColorScheme = schemeManager.getDefaultColorScheme(this);
        Map<Integer, Color> colors = new HashMap<>();
        if (defaultColorScheme != null) {
            assignColorScheme(defaultColorScheme, colors);
        }
        return colors;
    }

    @Override
    public void prepare() {
        // default impelemantion which does not prepare anything
    }
    
    /**
     * Gets colors related to this strategy from given color profile.
     *
     * @param colorProfile source color profile
     * 
     * @return colors related to this strategy
     */
    protected Map<Integer, Color> getColors(ColorProfile colorProfile) {
        if (!colorProfile.hasColoringStrategy(this)) {
            colorProfile.addColoringStrategy(this);
        }
        return colorProfile.getColors(this);
    }

    /**
     * {@inheritDoc}
     * <p>
     * This default implementation delegates the execution to the
     * {@link Colorable#getPresentElements} method.
     */
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable, ColorProfile profile) {
        return getPresentElements(colorable);
    }

    /**
     * Returns present elements in the entity to be colored.
     * <p>
     * This method is an extension point for specific color strategies so that
     * they do not need to be aware of {@code profile} if they do not want to.
     * See {@link #getPresentElements(Colorable, ColorProfile)}.
     * <p>
     * The default implementation delegates the execution to the
     * {@link Colorable#getPresentElements} method.
     * 
     * @param colorable
     * 
     * @return present color elements
     */
    protected Map<Integer, String> getPresentElements(Colorable colorable) {
        return colorable.getPresentElements(type);
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation treats the element ID as an index to the
     * color profile.
     */
    @Override
    public Color getElementColor(int elementId, ColorProfile profile) {
        return getColor(elementId, profile);
    }

    /**
     * {@inheritDoc}
     * <p>
     * This default implementation treats the element ID as an index to the
     * color profile.
     */
    @Override
    public void setElementColor(int elementId, Color color, ColorProfile profile) {
        setColor(elementId, color, profile);
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation employs {@link #getPresentElements} method.
     * 
     * @param colorable a colorable
     * 
     * @return all colorable elements
     */
    @Override
    public Map<Integer, Color> exportColors(Colorable colorable, ColorProfile profile) {
        Map<Integer, Color> defaultColors = schemeManager.getDefaultColorScheme(this)
                .getColors();
        
        Map<Integer, String> elements = getPresentElements(colorable, profile);
        
        return StreamEx.of(elements.keySet())
                .mapToEntry(id -> getElementColor(id, profile))
                .filterKeyValue((id, c) -> !c.equals(defaultColors.get(id)))
                .toMap();
    }
    
    /**
     * Default implementation of {@link ColoringStrategy#getElementName} method
     * which always returns empty string.
     * 
     * @param elementId
     * 
     * @return empty string
     */
    public String getElementName(int elementId) {
        return "";
    }

    @Override
    public String getElementDescription(int elementId, Colorable colorable) {
        return getElementName(elementId);
    }
    
    /**
     * Default implementation of {@link ColoringStrategy#getElementComparator}
     * method which always returns a comparator that compares values in
     * ascending order.
     * 
     * @return comparator which compares values in ascending order
     */
    @Override
    public Comparator<Integer> getElementComparator() {
        return DEFAULT_ELEMENT_COMPARATOR;
    }

    @Override
    public <T> T getParameter(ColoringStrategyParameter<T> parameter, ColorProfile profile) {
        if (!profile.hasColoringStrategy(this)) {
            profile.addColoringStrategy(this);
        }
        return profile.getParameter(this, parameter);
    }

    @Override
    public void setParameter(ColoringStrategyParameter<?> parameter, ColorProfile profile, Object value) {
        if (!profile.hasColoringStrategy(this)) {
            profile.addColoringStrategy(this);
        }
        profile.setParameter(this, parameter, value);
    }
    
    /**
     * Default implementation of {@link ColoringStrategy#getParameters} which
     * returns an empty list, i.e., a strategy does not have any parameters by
     * default.
     * 
     * @return empty map
     */
    @Override
    public List<ColoringStrategyParameter<?>> getParameters() {
        return Collections.emptyList();
    }

    /**
     * {@inheritDoc}
     * <p>
     * Default implementation {@link ColoringStrategy#getWarning} which returns
     * none warning.
     */
    @Override
    public Optional<String> getWarning(Colorable colorable) {
        return Optional.ofNullable(getWarningImpl(colorable));
    }
    
    /**
     * This method is supposed to be overriden when a coloring strategy needs to
     * display a warning.
     * 
     * @param colorable colorable
     * 
     * @return warning message, {@code null} by default
     */
    protected String getWarningImpl(Colorable colorable) {
        return null;
    }
    
    @Override
    public String toString() {
        return name;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 79 * hash + (this.name != null ? this.name.hashCode() : 0);
        hash = 79 * hash + (this.type != null ? this.type.hashCode() : 0);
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
        final AbstractColoringStrategy other = (AbstractColoringStrategy) obj;
        if ((this.name == null) ? (other.name != null) : !this.name.equals(other.name)) {
            return false;
        }
        if ((this.type == null) ? (other.type != null) : !this.type.equals(other.type)) {
            return false;
        }
        return true;
    }
    
    private static class ElementComparator implements Comparator<Integer> {
        
        @Override
        public int compare(Integer o1, Integer o2) {
            return o1.compareTo(o2);
        }
        
    };
    
}
