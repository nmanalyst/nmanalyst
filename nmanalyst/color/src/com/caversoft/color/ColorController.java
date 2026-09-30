package com.caversoft.color;

import com.caversoft.color.gui.ColorTopComponent;
import com.caversoft.color.gui.ColoringPanel;
import com.caversoft.color.gui.ColoringPanelFactory;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.color.strategy.ColoringStrategyComparator;
import com.caversoft.color.strategy.ColoringStrategyParameter;
import com.caversoft.color.strategy.StorableColoringStrategy;
import com.caversoft.configuration.Configuration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Base class providing a common implementation for specific color controllers.
 * <p>
 * TODO employ generic types
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class ColorController {

    /**
     * Controller global coloring type.
     */
    protected ColoringGlobalType coloringGlobalType;
    /**
     * Corresponding coloring (GUI) panel.
     */
    protected ColoringPanel panel;
    /**
     * Configuration.
     */
    protected Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    /**
     * Registered listeners for color events.
     */
    protected List<ColorListener> colorListeners;
    /**
     * Last unique coloring type ID.
     */
    protected int coloringTypeIdCounter;
    /**
     * List of all registered coloring groups.
     */
    protected Set<ColoringGroup> coloringGroups;
    /**
     * List of all active coloring groups.
     */
    protected Map<Colorable, Set<ColoringGroup>> activeColoringGroups;
    /**
     * Active colorable.
     */
    protected Colorable activeColorable;
    /**
     * Map of registered coloring strategies mapped by their coloring type, specifying, which elements are colored by
     * the strategy. Coloring strategy determines the algorithm according to which the assignment of colors to objects
     * is performed. Coloring strategies are mapped by their coloring types and names.
     */
    protected Map<ColoringType, Map<String, ColoringStrategy>> coloringStrategies;
    /**
     * Color profiles mapped by related controllable entities.
     */
    protected final Map<Colorable, Set<ColorProfile>> colorProfiles;
    /**
     * Currently active color profiles mapped by related controllable entities.
     */
    protected final Set<ColorProfile> activeColorProfiles;
    /**
     * Comparator which compares strategies by name.
     */
    private static final ColoringStrategyComparator COMPARATOR = new ColoringStrategyComparator();

    public ColorController() {
        colorListeners = new ArrayList<>();
        coloringTypeIdCounter = 0;
        coloringStrategies = new HashMap<>();
        coloringGroups = new HashSet<>();
        activeColoringGroups = new HashMap<>();
        coloringGlobalType = ColoringGlobalType.UNKNOWN;

        colorProfiles = new HashMap<>();
        activeColorProfiles = new HashSet<>();
        panel = null;
    }

    /**
     * Sets a color to an element in all active color profiles.
     * <p>
     * The color will be updated only if the new color is different from the currently set color. The listeners are
     * notified at the end of the method if at least one of the profiles is updated.
     * <p>
     * TODO this is stateful method, better remove
     *
     * @param elementId ID of colored element
     * @param color     new color
     */
    public void setColor(int elementId, Color color) {
        boolean changed = false;
        for (ColorProfile cp : activeColorProfiles) {
            // change a color
            Color current = cp.getColoringStrategy().getElementColor(elementId, cp);
            if (!current.equals(color)) {
                cp.getColoringStrategy().setElementColor(elementId, color, cp);
                changed = true;
            }
        }
        if (changed) {
            fireColoringChanged();
        }
    }

    /**
     * Sets a color to an element in each color profile of a given colorable.
     * <p>
     * The color will be updated only if it is different from the currently set color. The listeners are notified at the
     * end of the method if at least one of the profiles is updated.
     *
     * @param colorable colorable entity
     * @param type      the coloring type
     * @param elementId ID of colored element
     * @param color     new color
     */
    public void setColor(Colorable colorable, ColoringType type, int elementId, Color color) {
        boolean changed = false;
        for (ColorProfile profile : colorProfiles.get(colorable)) {
            // Do we need this?
            //setColoringStrategyToProfile(currentColoringStrategy, profile);
            //profile.setColor(type, elementId, color);
            Color current = profile.getColoringStrategy(type).getElementColor(elementId, profile);
            if (current == null || !current.equals(color)) {
                profile.getColoringStrategy(type).setElementColor(elementId, color, profile);
                changed = true;
            }
        }
        if (changed) {
            fireColoringChanged();
        }
    }

    /**
     * Sets given color scheme to all active color profiles.
     *
     * @param scheme new color scheme
     */
    public void applyColorScheme(ColorScheme scheme) {
        for (ColorProfile colorProfile : activeColorProfiles) {
            setColoringStrategyToProfile(coloringStrategies.get(getColoringType(scheme.getColoringTypeName())).get(scheme.getColoringStrategyName()), colorProfile);
            colorProfile.setColorScheme(scheme);
        }
        fireColoringChanged();
    }

    /**
     * Sets current coloring strategy to given color profile.
     *
     * @param profile color profile
     *
     * @return {@code true} if the strategy, and thus the coloring, was changed, {@code false} otherwise
     */
    private boolean setColoringStrategyToProfile(ColoringStrategy strategy, ColorProfile profile) {
        if (profile.getColoringStrategy() != strategy) {
            profile.setColoringStrategy(strategy);
            return true;
        }
        return false;
    }

    /**
     * Sets a current coloring strategy to currently active color profiles.
     *
     * @param strategy coloring strategy
     *
     * @return {@code true} if the strategy, and thus the coloring, was changed, {@code false} otherwise
     */
    private boolean setColoringStrategyToActiveProfiles(ColoringStrategy strategy) {
        boolean changed = false;
        for (ColorProfile cp : activeColorProfiles) {
            boolean ch = setColoringStrategyToProfile(strategy, cp);
            changed = changed || ch;
        }
        return changed;
    }

    /**
     * Sets a current coloring strategy to currently active color profiles.
     *
     * @param colorable
     */
    public void applyCurrentSettingsToColorable(Colorable colorable) {
        for (ColoringGroup group : activeColoringGroups.get(activeColorable)) {
            ColorProfile current = getColorProfile(group, activeColorable);

            if (colorable != activeColorable) {
                for (ColorProfile cp : colorProfiles.get(colorable)) {
                    if (cp.getColoringGroup().equals(group)) {
                        cp.copy(current);
                    }
                }
            }
        }
        fireColoringChanged();
    }

    /**
     * Sets given coloring strategy to all currently active color profiles. A coloring changed event is fired only when
     * the strategy is changed.
     *
     * @param strategy coloring strategy to be set
     */
    public void applyColoringStrategy(ColoringStrategy strategy) {
        boolean changed = setColoringStrategyToActiveProfiles(strategy);
        strategy.prepare();
        if (changed) {
            fireColoringChanged();
        }
    }

    /**
     * Sets a given coloring strategy to a colorable's color profiles. A coloring changed event is fired regardless
     * whether the {@code strategy} was changed or not.
     *
     * @param strategy  coloring strategy to be set
     * @param colorable
     */
    public void setColoringStrategy(ColoringStrategy strategy, Colorable colorable) {
        for (ColorProfile cp : colorProfiles.get(colorable)) {
            cp.setColoringStrategy(strategy);
            fireColoringChanged();
        }
    }

    /**
     * Sets a parameter for a coloring {@code strategy}. A coloring changed event is fired only when a value of the
     * parameter changed.
     *
     * @param strategy  coloring strategy
     * @param profile   color profile to which the parameter value will be set
     * @param parameter parameter
     * @param value     value
     */
    public void setColoringStrategyParameter(ColoringStrategy strategy, ColorProfile profile,
            ColoringStrategyParameter<?> parameter, Object value) {

        boolean changed = setColoringStrategyParameterImpl(
                strategy, Collections.singleton(profile), parameter, value);
        if (changed) {
            fireColoringChanged();
        }
    }

    /**
     * Sets parameters for a coloring {@code strategy}. A coloring changed event is fired only when a value of some
     * parameter changed.
     *
     * @param strategy   coloring strategy
     * @param groups     coloring groups for which the parameters will be set
     * @param parameters parameters
     */
    public void setColoringStrategyParameters(ColoringStrategy strategy, Set<ColoringGroup> groups,
            Map<ColoringStrategyParameter<?>, Object> parameters) {

        Set<ColorProfile> profiles = groups.stream()
                .map(g -> getColorProfile(g, activeColorable))
                .collect(Collectors.toSet());

        boolean changed = false;
        for (Map.Entry<ColoringStrategyParameter<?>, Object> p : parameters.entrySet()) {
            changed = changed
                    || setColoringStrategyParameterImpl(strategy, profiles, p.getKey(), p.getValue());
        }
        if (changed) {
            fireColoringChanged();
        }
    }

    private boolean setColoringStrategyParameterImpl(ColoringStrategy strategy, Set<ColorProfile> profiles,
            ColoringStrategyParameter<?> parameter, Object value) {

        boolean changed = false;
        for (ColorProfile cp : profiles) {
            // diff value
            Object oldValue = strategy.getParameter(parameter, cp);
            if (!oldValue.equals(value)) {
                strategy.setParameter(parameter, cp, value);
                changed = true;
            }
        }
        return changed;
    }

    /**
     * Registers a new coloring type.
     *
     * @param priority coloring type priority
     * @param name     name of the coloring type
     * @param hidden
     *
     * @return
     */
    public ColoringType registerColoringType(int priority, String name, boolean hidden) {
        ColoringType coloringType = new ColoringType(generateColoringTypeId(), priority, name, hidden);
        coloringStrategies.put(coloringType, new HashMap<>());
        return coloringType;
    }

    /**
     * Generates a new unique coloring type ID.
     *
     * @return ID for newly registered coloring type ID
     */
    private int generateColoringTypeId() {
        return coloringTypeIdCounter++;
    }

    /**
     * Gets coloring type with given name.
     *
     * @param name name of the desired coloring type
     *
     * @return coloring type with given name or null in case such coloring type doesn't exist
     */
    public ColoringType getColoringType(String name) {
        for (ColoringType coloringType : coloringStrategies.keySet()) {
            if (coloringType.getName().equals(name)) {
                return coloringType;
            }
        }
        return null;
    }

    /**
     * Returns default coloring type for which there exists a strategy which supports the specified coloring groups.
     *
     * @param groups
     *
     * @return default coloring type
     *
     * @throws NoSuchElementException when there was no strategy registered which supports the specified coloring groups
     */
    public ColoringType getDefaultColoringType(Set<ColoringGroup> groups) {
        return filteredColoringTypes(groups)
                .findFirst().get();
    }

    /**
     * Gets all registered coloring types.
     *
     * @return all registered coloring types sorted by IDs
     */
    public List<ColoringType> getColoringTypes() {
        List<ColoringType> coloringTypes = new ArrayList<>();
        for (ColoringType type : coloringStrategies.keySet()) {
            if (!type.isHidden()) {
                coloringTypes.add(type);
            }
        }
        Collections.sort(coloringTypes);
        return coloringTypes;
    }

    public List<ColoringType> getColoringTypes(Set<ColoringGroup> groups) {
        return filteredColoringTypes(groups)
                .collect(Collectors.toList());
    }

    private Stream<ColoringType> filteredColoringTypes(Set<ColoringGroup> groups) {
        return coloringStrategies.values().stream()
                .flatMap(css -> css.values().stream()) // flatten to stream of all strategies
                .filter(cs -> cs.getGroups().containsAll(groups)) // keep strategies supporting all groups
                .map(cs -> cs.getType())
                .filter(ct -> !ct.isHidden())
                .distinct()
                .sorted();
    }

    public void registerColoringGroup(ColoringGlobalType globalType, ColoringGroup group) {
        int oldSize = coloringGroups.size();
        if (coloringGlobalType == globalType) {
            coloringGroups.add(group);
            if (oldSize < coloringGroups.size()) {
                // we need to fire the event only if a new group is registered
                fireColoringGroupRegistered();
            }
        }
    }

    public void assignColoringProfile(Colorable colorable, ColorProfile profile) {
        if (!colorProfiles.containsKey(colorable)) {
            colorProfiles.put(colorable, new HashSet<>());
        }
        colorProfiles.get(colorable).add(profile);
    }

    /**
     * Returns all coloring groups.
     *
     * @return coloring groups
     */
    public Set<ColoringGroup> getColoringGroups() {
        return Collections.unmodifiableSet(coloringGroups);
    }

    /**
     * Returns active coloring groups for colorable objects.
     *
     * @return active coloring groups by colorables
     */
    public Map<Colorable, Set<ColoringGroup>> getActiveColoringGroups() {
        return activeColoringGroups;
    }

    /**
     * Sets given coloring groups to an active colorable.
     *
     * @param coloringGroups
     */
    public void setActiveColoringGroups(Set<ColoringGroup> coloringGroups) {
        activeColoringGroups.put(activeColorable, coloringGroups);
        refreshActiveColorProfiles();
    }

    /**
     * Gets a coloring strategy based on its type and name.
     *
     * @param coloringType
     * @param coloringStrategyName
     *
     * @return coloring strategy with given type and name
     */
    public ColoringStrategy getColoringStrategy(ColoringType coloringType, String coloringStrategyName) {
        return coloringStrategies.get(coloringType).get(coloringStrategyName);
    }

    /**
     * Gets all coloring strategies under one coloring type filtered by supported coloring groups.
     *
     * @param groups supported coloring groups
     * @param type   coloring type
     *
     * @return strategies sharing given coloring type
     */
    public List<ColoringStrategy> getColoringStrategies(Set<ColoringGroup> groups, ColoringType type) {
        List<ColoringStrategy> all = coloringStrategies.get(type).values().stream()
                .filter(cs -> cs.getGroups().containsAll(groups))
                .sorted(COMPARATOR)
                .collect(Collectors.toList());

        List<ColoringStrategy> sorted = new ArrayList<>();
        // default strategy is added as first
        for (ColoringStrategy strategy : all) {
            if (strategy.isDefault()) {
                sorted.add(strategy);
                break;
            }
        }
        // rest of the strategies is added in sorted order
        for (ColoringStrategy strategy : all) {
            if (!strategy.isDefault()) {
                sorted.add(strategy);
            }
        }

        return sorted;
    }

    /**
     * Gets default coloring strategy for given coloring type.
     *
     * @param coloringType coloring type
     *
     * @return default coloring strategy for given coloring type or {@code null} in case such strategy doesn't exist
     */
    public ColoringStrategy getDefaultColoringStrategy(ColoringType coloringType) {
        for (ColoringStrategy strategy : coloringStrategies.get(coloringType).values()) {
            if (strategy.isDefault()) {
                return strategy;
            }
        }
        return null;
    }

    /**
     * Active color profile for a given colorable.
     *
     * @param colorable colorable entity
     */
    public void setActiveColorable(Colorable colorable) {
        if (activeColorable != colorable) {
            activeColorable = colorable;
            activeColorProfiles.clear();

            if (colorable != null) {
                boolean added = false;

                if (!activeColoringGroups.containsKey(colorable)) {
                    // if a colorable is added for the first time all coloring groups are associated with it
                    activeColoringGroups.put(colorable, coloringGroups);
                    added = true;
                }

                // for each active rendering strategy add an active profile
                activeColorProfiles.clear();
                for (ColoringGroup group : activeColoringGroups.get(colorable)) {
                    activeColorProfiles.add(getColorProfile(group, colorable));
                }

                if (added) {
//                fireColorableAdded(colorable);
                }
            }

            fireActiveColorableChanged(activeColorable);
        }
    }

    /**
     * Adds a colorable. Listeners are notified about the addition.
     *
     * @param <T>
     * @param colorable
     * @param factory
     * @param defaultStrategyType
     */
    protected <T extends ColorProfile> void addColorable(Colorable colorable,
            ColorProfileFactory<T> factory, ColoringType defaultStrategyType) {

        for (ColoringGroup group : getColoringGroups()) {
            // new color profile is created
            ColorProfile colorProfile = factory.newColorProfile(this, group, true);
            // default coloring strategy is set
            colorProfile.setColoringStrategy(getDefaultColoringStrategy(defaultStrategyType));
            // color profile is assigned to currently added selection in color controller
            assignColoringProfile(colorable, colorProfile);
        }

        fireColorableAdded(colorable);
    }

    /**
     * Removes colorable. Listeners are notified about the removal.
     *
     * @param colorable
     */
    protected void removeColorable(Colorable colorable) {
        colorProfiles.remove(colorable);
        activeColoringGroups.remove(colorable);

        // NOTE: this is probablly redundant since the same values will be set by events calling from GUI
        if (activeColorable == colorable) {
            activeColorProfiles.clear();
            activeColorable = null;
        }

        fireColorableRemoved(colorable);
    }

    /**
     * Refreshes active color profiles according to active rendering strategies
     */
    protected void refreshActiveColorProfiles() {
        activeColorProfiles.clear();
        setActiveColorable(activeColorable);
    }

    /**
     * Gets currently active color profiles.
     *
     * @return currently active color profiles
     */
    public Set<ColorProfile> getActiveColorProfiles() {
        return activeColorProfiles;
    }

    /**
     * Gets color profile of given entity for a given rendering strategy.
     *
     * @param coloringGroup
     * @param colorable     entity with stored color profile
     *
     * @return color profile belonging to given entity
     */
    public ColorProfile getColorProfile(ColoringGroup coloringGroup, Colorable colorable) {
        if (!colorProfiles.containsKey(colorable)) {
            return null;
        }
        for (ColorProfile profile : colorProfiles.get(colorable)) {
            if (profile.getColoringGroup().equals(coloringGroup)) {
                return profile;
            }
        }
        return null;
    }

    public Set<ColorProfile> getColorProfiles(Colorable colorable) {
        return colorProfiles.get(colorable);
    }

    public boolean hasActiveColorProfiles() {
        return !activeColorProfiles.isEmpty();
    }

    /**
     * Registers a new coloring strategy to the color controller.
     *
     * @param strategy coloring strategy to be added
     */
    public void registerColoringStrategy(ColoringStrategy strategy) {
        // if coloring type is not registered yet, it is registered
        if (!coloringStrategies.containsKey(strategy.getType())) {
            coloringStrategies.put(strategy.getType(), new HashMap<>());
        }
        coloringStrategies.get(strategy.getType()).put(strategy.getName(), strategy);
    }

    /**
     * Registers a color event listener.
     *
     * @param listener color event listener to be registered
     */
    public void addColorListener(ColorListener listener) {
        colorListeners.add(listener);
    }

    /**
     * Unregisters a color event listener.
     *
     * @param listener color event listener to be unregistered
     */
    public void removeColorListener(ColorListener listener) {
        colorListeners.remove(listener);
    }

    private void fireColorableAdded(Colorable colorable) {
        colorListeners.forEach(l -> l.colorableAdded(colorable));
    }

    private void fireColorableRemoved(Colorable colorable) {
        colorListeners.forEach(l -> l.colorableRemoved(colorable));
    }

    private void fireActiveColorableChanged(Colorable colorable) {
        colorListeners.forEach(l -> l.activeColorableChanged(colorable));
    }

    /**
     * Lets all the registered event listeners know that coloring (strategy or colors) has been changed.
     */
    public void fireColoringChanged() {
        for (ColorListener listener : colorListeners) {
            listener.coloringChanged(coloringGlobalType);
        }
    }

    /**
     * Lets all the registered event listeners know that a new rendering strategy has been registered.
     */
    public void fireColoringGroupRegistered() {
        for (ColorListener listener : colorListeners) {
            listener.coloringGroupRegistered();
        }
    }

    /**
     * Lets notify all active profiles that their scheme has been changed
     */
    public void colorChanged() {
        for (ColorProfile profile : activeColorProfiles) {
            profile.setSchemeChanged(true);
        }
    }

    /**
     * Adds a custom coloring panel to the coloring window. The panel is created in a deferred manner using
     * {@code factory}.
     *
     * @param factory factory method which is used to create the panel
     */
    protected void registerColoringPanel(ColoringPanelFactory factory) {
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            panel = factory.newColoringPanel(this);
            // add panel to color window
            ColorTopComponent ctc = (ColorTopComponent) WindowManager.getDefault().findTopComponent(ColorTopComponent.ID);
            ctc.registerColoringPanel(panel);
        });
    }

    public ColoringPanel getPanel() {
        return panel;
    }

    public ColoringStrategy getColoringStrategy(String coloringType, String name) {
        ColoringType type = getColoringType(coloringType);
        if (type != null) {
            return getColoringStrategy(type, name);
        }
        return null;
    }

    protected ColoringStrategy getDefaultColoringStrategy(String coloringType) {
        ColoringType type = getColoringType(coloringType);
        if (type != null) {
            return getDefaultColoringStrategy(type);
        }
        return null;
    }

    /**
     * Returns active colorable or {@code null} if none is active, e.g., when there is no structure (selection, etc.).
     *
     * @return active colorable or {@code null} if none
     */
    public Colorable getActiveColorable() {
        return activeColorable;
    }

    /**
     * Enables color controllers to add their color schemes to {@link ColorSchemeManager}.
     *
     * @param resource
     */
    protected void addColorSchemes(String resource) {
        ColorSchemeManager.getDefault().loadColorSchemes(resource);
    }

    /*
     * Workspace implementation.
     */
    /**
     * Loads a color profile from the specified storable profile and a factory method which creates a specific color
     * profile for a specific color controller.
     *
     * @param <T>             specific color profile type
     * @param storableProfile storable profile
     * @param factory         specific color profile factory
     *
     * @return loaded color profile
     */
    protected <T extends ColorProfile> T loadColorProfile(StorableColorProfile storableProfile, ColorProfileFactory<T> factory) {
        // get log, TODO Log API
        Logger log = Logger.getLogger(getClass().getName());

        // create new color profile
        T profile = factory.newColorProfile(this, storableProfile.coloringGroup, false);

        // load all strategies
        for (StorableColoringStrategy scs : storableProfile.strategies) {
            ColoringStrategy strategy = getColoringStrategy(scs.coloringType, scs.name);
            if (strategy != null) {
                profile.addColoringStrategy(strategy);
            } else {
                ColoringStrategy defaultStrategy = getDefaultColoringStrategy(scs.coloringType);
                if (defaultStrategy != null) {
                    profile.addColoringStrategy(defaultStrategy);
                } else {
                    log.log(Level.WARNING, "Default coloring strategy for type {0} not found", scs.coloringType);
                }
            }
        }

        // load current strategies
        for (StorableColoringStrategy scs : storableProfile.currentStrategies) {
            ColoringStrategy strategy = getColoringStrategy(scs.coloringType, scs.name);
            if (strategy != null) {
                profile.addCurrentColoringStrategy(strategy);
            } else {
                ColoringStrategy defaultStrategy = getDefaultColoringStrategy(scs.coloringType);
                if (defaultStrategy != null) {
                    profile.addCurrentColoringStrategy(defaultStrategy);
                } else {
                    log.log(Level.WARNING, "Default coloring strategy for type {0} not found", scs.coloringType);
                }
            }
        }

        // load active strategy
        StorableColoringStrategy sas = storableProfile.activeStrategy;
        ColoringStrategy activeStrategy = getColoringStrategy(sas.coloringType, sas.name);
        if (activeStrategy != null) {
            profile.setColoringStrategy(activeStrategy);
            // re-set active color scheme
            if (storableProfile.activeScheme.isPresent()) {
                ColorScheme scheme = ColorSchemeManager.getDefault()
                        .getColorScheme(activeStrategy, storableProfile.activeScheme.get());
                if (scheme != null) {
                    profile.setColorScheme(scheme);
                }
            }
            // re-load strategy colors
            sas.colors.forEach((id, color) -> {
                activeStrategy.setColor(id, color, profile);
            });
        } else {
            ColoringStrategy defaultStrategy = getDefaultColoringStrategy(sas.coloringType);
            if (defaultStrategy != null) {
                profile.setColoringStrategy(defaultStrategy);
            } else {
                log.log(Level.WARNING, "Default coloring strategy for type {0} not found", sas.coloringType);
            }
        }

        return profile;
    }

    /**
     * This factory enables color controllers to share the loadColorProfile method.
     *
     * @param <T>
     */
    protected static interface ColorProfileFactory<T extends ColorProfile> {

        T newColorProfile(ColorController controller, ColoringGroup group, boolean useDefaultStrategies);

    }

}
