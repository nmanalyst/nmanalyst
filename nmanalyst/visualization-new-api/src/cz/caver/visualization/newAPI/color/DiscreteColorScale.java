package cz.caver.visualization.newAPI.color;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import cz.caver.visualization.newAPI.properties.values.ScalarValue;
import java.util.HashMap;

/**
 * The discrete color defined by one-to-one association between property values and colors.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DiscreteColorScale implements IColorScale {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The list of categorical values and their colors.
     */
    HashMap<PropertyValue, Color> colors = new HashMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a continuous color scale with two colors on range between (0,1).
     */
    public DiscreteColorScale() {
    }

//==============================================================================
// Methods
//==============================================================================    
    /**
     * Assigns a specific color to a property value. Note that if there was a color already assigned to the given value,
     * it will be replaced.
     *
     * @param value the value
     * @param color the color to be assigned
     */
    public void addColor(PropertyValue value, Color color) {
        colors.put(value, color);
    }
//==============================================================================
// IColorScale
//==============================================================================

    /**
     * {@inheritDoc}
     * <p>
     * In case the value is not presented a random bright color is generated and it is stored in the lookup table for
     * the future reference.
     */
    @Override
    public Color getColor(PropertyValue value) {
        if (!colors.containsKey(value)) {
            if (colors.size() == 0) {
                colors.put(value, Color.ORANGE);
            } else if (colors.size() == 1) {
                colors.put(value, Color.BLACK);
            } else {
                colors.put(value, Color.randomBright());
            }
        }
        return colors.get(value);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method wraps the provided value by {@link ScalarValue} and calls {@link #getColor(PropertyValue)} method.
     */
    @Override
    public Color getColor(double value) {
        return getColor(new ScalarValue(value));
    }

}
