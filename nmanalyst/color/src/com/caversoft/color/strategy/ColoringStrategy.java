package com.caversoft.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Definition of a coloring strategy. Coloring strategies assign colors to the
 * elements using different algorithms, i.e., the strategy is a method how to
 * color a set of elements.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface ColoringStrategy {

    /**
     * Gets name of the strategy (defining the algorithm used by the strategy
     * for color assignment).
     *
     * @return name of the strategy
     */
    String getName();

    /**
     * Gets the coloring groups of this strategy (which targets can be colored
     * by the strategy).
     * 
     * @return coloring group of the strategy
     */
    Set<ColoringGroup> getGroups();
    
    /**
     * Gets the coloring type of the strategy (which elements are colored by the
     * strategy).
     *
     * @return coloring type of the strategy
     */
    ColoringType getType();

    /**
     * Determines, if given coloring strategy is default for its coloring type.
     *
     * @return {@code true} if the strategy is default w.r.t. its coloring type,
     *   {@code false} otherwise
     */
    boolean isDefault();

    /**
     * Returns color of an element with given index.
     * <p>
     * <b>Note:</b> When a strategy generates colors it needs to do so by
     * overriding this method. Otherwise, unexpected NPEs can occur since this
     * method can be called directly, e.g., by GUI.
     * <p>
     * TODO enables delegation, a more general data mapping in
     * {@link ColorProfile} might be better.
     *
     * @param index element index number
     * @param profile target color profile
     * 
     * @return RGB color of element with given index
     */
    Color getColor(int index, ColorProfile profile);

    /**
     * Sets color of an element with given index.
     * <p>
     * TODO enables delegation, a more general data mapping in
     * {@link ColorProfile} might be better.
     *
     * @param index element index number
     * @param color color to be set
     * @param profile target color profile
     */
    void setColor(int index, Color color, ColorProfile profile);

    /**
     * Maps a color scheme to the color array of a profile.
     *
     * @param scheme color scheme to be set
     * @param profile target color profile
     */
    void setColorScheme(ColorScheme scheme, ColorProfile profile);

    /**
     * Initializes the strategy (sets the default color scheme).
     *
     * @return colors of the strategy with the default color scheme set
     */
    Map<Integer, Color> init();

    /**
     * Prepares the strategy before it is applied. Can be used to, e.g.,
     * recalculate the coloring when canceled before.
     */
    void prepare();
    
    /**
     * Returns present elements in the entity to be colored.
     *
     * @param colorable colorable
     * @param profile color profile
     * 
     * @return present elements to be colored
     */
    Map<Integer, String> getPresentElements(Colorable colorable, ColorProfile profile);
    
    /**
     * Returns color of an element according to its ID.
     * <p>
     * <b>NOTE:</b> The element ID might not correspond to an index of a color
     * within the color profile. This behavior is needed in order to color
     * elements whose ID can not be easily globally defined.
     * See {@link com.caversoft.structure.color.strategy.ChainColoringStrategy}
     * as an example.
     * 
     * @param elementId element ID
     * @param profile color profile
     * 
     * @return element color
     */
    Color getElementColor(int elementId, ColorProfile profile);
    
    /**
     * Sets color of an element according to its ID.
     * <p>
     * <b>NOTE:</b> The element ID might not correspond to an index of a color
     * within the color profile. This behavior is needed in order to color
     * elements whose ID can not be easily globally defined.
     * See {@link com.caversoft.structure.color.strategy.ChainColoringStrategy}
     * as an example.
     * 
     * @param elementId element ID
     * @param color color
     * @param profile color profile
     */
    void setElementColor(int elementId, Color color, ColorProfile profile);
    
    /**
     * Returns description of the colored element.
     *
     * @param elementId
     * @param colorable
     * 
     * @return element description
     */
    String getElementDescription(int elementId, Colorable colorable);
    
    /**
     * Gets comparator which is used to sort the elements, e.g., in color panel.
     * 
     * @return element comparator
     */
    Comparator<Integer> getElementComparator();
    
    /**
     * Exports colors of the {@code colorable}. This method should be used when
     * creating a new color scheme based on current colors set in the
     * {@code profile}.
     * 
     * @param colorable colorable
     * @param profile color profile
     * 
     * @return 
     */
    Map<Integer, Color> exportColors(Colorable colorable, ColorProfile profile);
    
    /**
     * Returns coloring strategy parameter value.
     * <p>
     * TODO enables delegation, a more general data mapping in
     * {@link ColorProfile} might be better.
     * 
     * @param <T> coloring strategy parameter type
     * @param parameter parameter
     * @param profile color profile
     * 
     * @return 
     */
    <T> T getParameter(ColoringStrategyParameter<T> parameter, ColorProfile profile);
    
    /**
     * Sets coloring strategy parameter value.
     * <p>
     * TODO enables delegation, a more general data mapping in
     * {@link ColorProfile} might be better.
     * 
     * @param parameter parameter
     * @param profile color profile
     * @param value value
     */
    void setParameter(ColoringStrategyParameter<?> parameter, ColorProfile profile, Object value);
    
    /**
     * Returns coloring strategy parameters. These parameters enable to specify
     * custom coloring thresholds and scales, e.g., a logarithmic scale.
     * 
     * @return parameters
     */
    List<ColoringStrategyParameter<?>> getParameters();
    
    /**
     * Returns a warning message if a coloring strategy needs to display it.
     * 
     * @param colorable colorable
     * 
     * @return warning message or empty optional if none
     */
    Optional<String> getWarning(Colorable colorable);

}
