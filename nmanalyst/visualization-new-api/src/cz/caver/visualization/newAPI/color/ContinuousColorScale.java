package cz.caver.visualization.newAPI.color;

import com.caversoft.color.Color;
import com.caversoft.log.Log;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import java.util.Map;
import java.util.TreeMap;
import lombok.NonNull;

/**
 * The definition of continuous color scale. Note that this color scale requires that the property values to have double
 * representation.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ContinuousColorScale implements IColorScale {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The map defining the color borders for this color scale.
     */
    TreeMap<Double, Color> colors = new TreeMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a continuous color scale with two colors on range between (0,1).
     *
     * @param min the color corresponding to the lower bound
     * @param max the color corresponding to the upper bound
     */
    public ContinuousColorScale(@NonNull Color min, @NonNull Color max) {
        colors.put(0.0, min);
        colors.put(1.0, max);
    }

//==============================================================================
// IColorScale
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method extracts the double value from the provided property and calls {@link #getColor(double)} method.
     */
    @Override
    public Color getColor(PropertyValue value) {
        return getColor(value.doubleValue());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Color getColor(double value) {
        double lowerBoundValue = colors.firstKey();
        double upperBoundValue = colors.lastKey();

        if (value < lowerBoundValue || value > upperBoundValue) {
            Log.get(ContinuousColorScale.class).warn("The value ('" + value + "') specified for the color scale was out of range [" + lowerBoundValue + " - " + upperBoundValue + "].");
            return Color.DEFAULT_COLOR;
        }

        if (colors.containsKey(value)) {
            return colors.get(value);
        } else {
            Map.Entry<Double, Color> floorEntry = colors.floorEntry(value);
            Map.Entry<Double, Color> ceilingEntry = colors.ceilingEntry(value);

            return Color.interpolate(
                    floorEntry.getValue(),
                    ceilingEntry.getValue(),
                    (float) ((value - floorEntry.getKey()) / ceilingEntry.getKey())
            );
        }
    }

}
