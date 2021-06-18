package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.primary.Atom;
import java.util.HashMap;
import java.util.Map;

/**
 * Strategy for coloring atoms by their temperature factor.
 *
 * @author Júlia Murínová <author19@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * 
 * @deprecated Superseded by {@link BFactorColoringStrategy}.
 */
@Deprecated
public class TemperatureFactorColoringStrategy extends AbstractAtomColoringStrategy {

    /**
     * determines scale for the colors interpolation used in coloring strategy.
     */
    private final int TEMPERATURE_FACTOR_COLOR_COUNT = 20;
    /**
     * Dividing factor according to the scale defined
     */
    private float p = 1 / (TEMPERATURE_FACTOR_COLOR_COUNT / 2f);
    /**
     * Arrays containing interpolated colors for higher and lower temperature
     * that average.
     */
    private Color[] positiveColorsList;
    private Color[] negativeColorsList;

    public TemperatureFactorColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, "Temperature factor", isDefault);
        // creates arrays for interpolated colors
        positiveColorsList = new Color[TEMPERATURE_FACTOR_COLOR_COUNT];
        negativeColorsList = new Color[TEMPERATURE_FACTOR_COLOR_COUNT];
    }

    /**
     * Gets color from the used color profile according to its index
     *
     * @param i - index of color
     * @param colorProfile - used color profile
     * 
     * @return Vector3f color of the profile with the subjected index
     */
    @Override
    public Color getColor(int i, ColorProfile colorProfile) {
        // returns first, second, third or fourth color - Illegal Argument Exception otherwise
        // first color is for highest, second for average, third for lowest temperature factor and fourth for undefined temperature
        if (i <= 4) {
            return super.getColor(i, colorProfile);
        } else {
            throw new IllegalArgumentException("Color not defined");
        }
    }

    /**
     * Sets color for the color profile according to its index
     *
     * @param i - index of color
     * @param color - color to be set
     * @param colorProfile - used color profile
     */
    @Override
    public void setColor(int i, Color color, ColorProfile colorProfile) {
        // sets first, second, third or fourth color - Illegal Argument Exception otherwise
        // colors are loaded from default colorScheme or according to user choice
        if (i <= 4) {
            super.setColor(i, color, colorProfile);
            prepareColors(colorProfile.getColors(this));
        } else {
            throw new IllegalArgumentException("Color not defined");
        }
    }

    /**
     * Gets color of the atom according to the value of its temperature factor
     *
     * @param atom - atom for which the color is determined
     * @param colorProfile - color profile used for coloring (border colors
     * used)
     * 
     * @return Vector3f color of the atom interpolated according to chosen color
     * profile and determined according to its temperature factor
     */
    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        // gets the actual data from the structure
        float maxTemperature = (atom.getStructure()).getMaxTemperatureFactor();
        float minTemperature = (atom.getStructure()).getMinTemperatureFactor();
        float temperature = atom.getTemperatureFactor();
        // computes the average value
        float average = (maxTemperature - minTemperature) / 2f;

        // returns the correct interpolated color according to temperature factor of atom for those with higher value that average
        // if temperature factor is negative, it means it is not defined (atoms computed additionaly)
        if (temperature == -1f) {
            return getColor(4, colorProfile);
        } else if (temperature > average) {
            for (int i = 0; i < (TEMPERATURE_FACTOR_COLOR_COUNT / 2); i++) {
                if ((temperature >= maxTemperature * i * p) && (temperature <= maxTemperature * (i + 1) * p)) {
                    return positiveColorsList[i + 1];
                }
            }
            return getColor(1, colorProfile);
        } else if (temperature < average) {
            // returns the correct interpolated color according to temperature factor of atom for those with lower value that average
            for (int i = 0; i < (TEMPERATURE_FACTOR_COLOR_COUNT / 2); i++) {
                if ((temperature >= average * i * p) && (temperature <= average * (i + 1) * p)) {
                    return negativeColorsList[i];
                }
            }
            return getColor(2, colorProfile);
        } else {
            // otherwise returns neutral color
            return getColor(2, colorProfile);
        }
    }

    @Override
    public void assignColorScheme(ColorScheme colorScheme, Map<Integer, Color> colors) {
        super.assignColorScheme(colorScheme, colors);
        prepareColors(colors);
    }

    /**
     * Sets the labels for the three border colors and the undefined one.
     * 
     * @param colorable
     * 
     * @return 
     */
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return new HashMap<Integer, String>() {
            {
                put(1, "High factor");
                put(2, "Average factor");
                put(3, "Low factor");
                put(4, "Unknown factor");
            }
        };
    }

    private void prepareColors(Map<Integer, Color> schemeColors) {
        // assign RGB colors according to chosen ColorProfile - used for interpolation
        float maxRed = schemeColors.get(1).getR();
        float maxGreen = schemeColors.get(1).getG();
        float maxBlue = schemeColors.get(1).getB();

        float neutralRed = schemeColors.get(2).getR();
        float neutralGreen = schemeColors.get(2).getG();
        float neutralBlue = schemeColors.get(2).getB();

        float minRed = schemeColors.get(3).getR();
        float minGreen = schemeColors.get(3).getG();
        float minBlue = schemeColors.get(3).getB();

        // fills in the array of interpolated negative colors - from minimal color to neutral
        // uses half of the whole defined scale and the divider computed before
        for (int i = 0; i < (TEMPERATURE_FACTOR_COLOR_COUNT / 2); i++) {
            negativeColorsList[i] = new Color(neutralRed * i * p + minRed * (1.0f - i * p),
                    neutralGreen * i * p + minGreen * (1.0f - i * p),
                    neutralBlue * i * p + minBlue * (1.0f - i * p));
        }

        // fills in the array of interpolated positive colors - from neutral color to maximal one
        // uses half of the whole defined scale and the divider computed before
        for (int k = 1; k < ((TEMPERATURE_FACTOR_COLOR_COUNT / 2) + 1); k++) {
            positiveColorsList[k] = new Color(maxRed * k * p + neutralRed * (1.0f - k * p),
                    maxGreen * k * p + neutralGreen * (1.0f - k * p),
                    maxBlue * k * p + neutralBlue * (1.0f - k * p));
        }
    }
    
}
