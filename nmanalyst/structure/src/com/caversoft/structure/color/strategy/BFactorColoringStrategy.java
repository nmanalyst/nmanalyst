package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.color.strategy.ColoringStrategyParameter;
import com.caversoft.core.utilities.PromiseUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.algorithm.BFactorManager;
import com.caversoft.structure.primary.Atom;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import net.tascalate.concurrent.Promise;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Strategy for coloring atoms by their B-factor (movement of atoms throughout
 * the trajectory).
 *
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class BFactorColoringStrategy extends AbstractAtomColoringStrategy {
    
    public static enum Scale {
        
        LINEAR("Linear"),
        LOGARITHIMIC("Logarithimic");
        
        private final String name;

        private Scale(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
        
    }
    
    public static final int MINIMUM_COLOR_ID = 1;
    public static final int MEAN_COLOR_ID = 2;
    public static final int MAXIMUM_COLOR_ID = 3;
    public static final int UNKNOWN_COLOR_ID = 4;
    
    public static final String UNIT = "Å\u00B2";
    
    public static final Scale DEFAULT_SCALE = Scale.LINEAR;
    
    public static final ColoringStrategyParameter<Scale> SCALE
            = new ColoringStrategyParameter.Enum<>("Scale", Scale.class, DEFAULT_SCALE, Scale.class);
    
    /**
     * Log.
     */
    private Log log = new Log(BFactorColoringStrategy.class);
    /**
     * B-factor coloring parameters.
     */
    private static final List<ColoringStrategyParameter<?>> PARAMETERS = Collections.singletonList(SCALE);
    /**
     * B-factor coloring color elements.
     */
    private static final Map<Integer, String> ELEMENTS;
    /**
     * B-factor manager.
     */
    private static BFactorManager bFactorManager = Lookup.getDefault().lookup(BFactorManager.class);
    /**
     * Coloring refresh.
     */
    private AtomicBoolean refresh = new AtomicBoolean(false);
    
    static {
        ELEMENTS = Collections.unmodifiableMap(new HashMap<Integer, String>() {
            {
                put(MINIMUM_COLOR_ID, "Minimum");
                put(MEAN_COLOR_ID, "Mean");
                put(MAXIMUM_COLOR_ID, "Maximum");
                put(UNKNOWN_COLOR_ID, "Unknown");
            }
        });
    }
    
    public BFactorColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, "B-factor", isDefault);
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
        // returns first, second or third color - Illegal Argument Exception otherwise
        // first color is for highest, second for average and third for lowest temperature factor
        if (i <= 4) {
            return super.getColor(i, colorProfile);
        } else {
            throw new IllegalArgumentException("Color for given element not defined");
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
        // sets first, second or third color - Illegal Argument Exception otherwise
        // colors are loaded from default colorScheme or according to user choice
        if (i <= 4) {
            super.setColor(i, color, colorProfile);
        } else {
            throw new IllegalArgumentException("Color for given element not defined");
        }
    }

    /**
     * Returns color of the atom according to the value of its partial charge.
     *
     * @param atom - atom for which the color is determined
     * @param colorProfile - color profile used for coloring (border colors
     * used)
     * 
     * @return color of the atom interpolated according to chosen color profile
     * and determined according to its B-factor (temperature factor)
     */
    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        Structure s = atom.getStructure();
        if (s.isDynamic()) {
            return getDynamicsColor(atom, colorProfile);
        } else {
            // color by temperature factor
            float tf = atom.getTemperatureFactor();
            if (!s.hasTemperatureFactors() || tf <= 0f) {
                // temperature factor not assigned (e.g., added atoms)
                return getColor(UNKNOWN_COLOR_ID, colorProfile);
            }
            return getColor(tf, s.getMinTemperatureFactor(), s.getMaxTemperatureFactor(), colorProfile);
        }
    }

    private Color getDynamicsColor(Atom atom, ColorProfile cp) {
        if (!atom.getResidue().isAminoAcid()) {
            // color only amino acids
            return getColor(UNKNOWN_COLOR_ID, cp);
        }
        
        Promise<Map<Atom, Float>> bFactors = bFactorManager.getBFactors(atom.getStructure());
        if (!bFactors.isDone()) {
            // B-factors are not computed yet
            requestRefreshWhenComplete(bFactors);
            return getColor(UNKNOWN_COLOR_ID, cp);
        }

        if (bFactors.isCancelled()) {
            // computation cancelled
            return getColor(UNKNOWN_COLOR_ID, cp);
        }
        
        float bf;
        try {
            bf = bFactors.get().get(atom);
        } catch (InterruptedException | ExecutionException ex) {
            // computation did not succeed (unknown reason)
            log.error(ex);
            return getColor(UNKNOWN_COLOR_ID, cp);
        }
        
        // gets the actual data from the structure
        float maxBFactor = bFactorManager.getMaxBFactor(atom.getStructure());
        float minBFactor = bFactorManager.getMinBFactor(atom.getStructure());
        
        return getColor(bf, minBFactor, maxBFactor, cp);
    }
    
    private Color getColor(float value, float min, float max, ColorProfile cp) {
        // apply logarithimic scale if set
        Scale scale = getParameter(SCALE, cp);
        if (scale == Scale.LOGARITHIMIC) {
            value = (float) Math.log10(value);
            min = (float) Math.log10(min);
            max = (float) Math.log10(max);
        }
        // compute color according to range
        float mean = min + 0.5f * (max - min);
        if (value > mean) {
            float ratio = (value - mean) / (max - mean);
            return Color.interpolate(getColor(MEAN_COLOR_ID, cp), getColor(MAXIMUM_COLOR_ID, cp), ratio);
        } else if (value < mean) {
            float ratio = (value - min) / (mean - min);
            return Color.interpolate(getColor(MINIMUM_COLOR_ID, cp), getColor(MEAN_COLOR_ID, cp), ratio);
        } else {
            return getColor(MEAN_COLOR_ID, cp);
        }
    }
    
    private void requestRefreshWhenComplete(Promise<?> p) {
        if (!refresh.getAndSet(true)) {
            // schedule coloring refresh if not scheduled yet
            p.whenComplete((bf, t) -> {
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    try {
                        if (t == null) {
                            controller.fireColoringChanged();
                        }
                    } finally {
                        refresh.set(false);
                    }
                });
            });
        }
    }
    
    @Override
    public void prepare() {
        // reset cancelled computations
        Structure structure = (Structure) controller.getActiveColorable();
        Promise<?> p = bFactorManager.getBFactors(structure);
        if (p != null && PromiseUtils.cancelledOrFailed(p)) {
            bFactorManager.resetBFactors(structure);
        }
    }

    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return ELEMENTS;
    }

    private static String elementDescription(Float value, boolean log) {
        if (value != null) {
            if (log) {
                return String.format("(log) %.1f %s", value, UNIT);
            } else {
                return String.format("%.1f %s", value, UNIT);
            }
        }
        return "N/A " + UNIT;
    }

    @Override
    public String getElementDescription(int elementId, Colorable colorable) {
        if (!(colorable instanceof Structure)) {
            log.warn("Cannot get description for colorable of type: " + colorable.getClass().getName());
            return "";
        }
        
        return getColorElementDescription(
                this, elementId, (Structure) colorable, controller.getActiveColorProfiles());
    }

    public static String getColorElementDescription(ColoringStrategy strategy,
            int elementId, Structure structure, Set<ColorProfile> colorProfiles) {
        Float min = null;
        Float max = null;
        
        if (structure.isDynamic()) {
            if (!bFactorManager.hasBFactors(structure)) {
                return "";
            }
            min = bFactorManager.getMinBFactor(structure);
            max = bFactorManager.getMaxBFactor(structure);
        } else if (structure.hasTemperatureFactors()) {
            min = structure.getMinTemperatureFactor();
            max = structure.getMaxTemperatureFactor();
        }
        
        Float mean = (min != null) ? min + 0.5f * (max - min) : null;
        
        List<Scale> scales = colorProfiles.stream()
                .map(cp -> strategy.getParameter(SCALE, cp))
                .distinct()
                .collect(Collectors.toList());
        
        switch (elementId) {
            case MINIMUM_COLOR_ID:
                return elementDescription(min, false);
            case MEAN_COLOR_ID:
                if (scales.size() == 1) {
                    if (mean != null && scales.get(0) == Scale.LOGARITHIMIC) {
                        mean = (float) Math.pow(10, Math.log10(min) + 0.5f * Math.log10(max) - Math.log10(min));
                        return elementDescription(mean, true);
                    } else {
                        return elementDescription(mean, false);
                    }
                } else {
                    // colorings use different scales
                    return "N/A " + UNIT;
                }
            case MAXIMUM_COLOR_ID:
                return elementDescription(max, false);
            default:
                return "";
        }
    }
    
    @Override
    public List<ColoringStrategyParameter<?>> getParameters() {
        return PARAMETERS;
    }
    
}
