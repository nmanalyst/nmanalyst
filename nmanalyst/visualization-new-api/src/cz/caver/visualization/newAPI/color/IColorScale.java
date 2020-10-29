package cz.caver.visualization.newAPI.color;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;

/**
 * The common super-interface for all color scales.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IColorScale {

    /**
     * Returns a color for a specified property value.
     *
     * @param value the value for which the color is requested
     *
     * @return the color
     */
    public Color getColor(PropertyValue value);
    
    /**
     * Returns a color for a specified double value.
     *
     * @param value the value for which the color is requested
     *
     * @return the color
     */
    public Color getColor(double value);
}
