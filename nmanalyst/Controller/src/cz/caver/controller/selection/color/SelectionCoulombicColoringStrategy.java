package cz.caver.controller.selection.color;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.CacheSurfaceColoringStrategy;
import com.caversoft.color.strategy.ColoringStrategyParameter;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.color.CoulombicColoring;
import com.caversoft.structure.color.CoulombicColoringRangeManager;
import cz.caver.controller.selection.StructureSelection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.vecmath.Vector3f;
import one.util.streamex.StreamEx;
import org.openide.windows.WindowManager;

/**
 * Strategy for coloring selection surface using electrostatic potential field.
 * When computing the electrostatic potential, only the selection atoms are
 * considered.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SelectionCoulombicColoringStrategy extends CacheSurfaceColoringStrategy<StructureSelection>
        implements SelectionSurfaceColoringStrategy {

    /**
     * Default range value.
     */
    private static final float DEFAULT_RANGE = 10f;
    /**
     * Range parameter.
     */
    private static final ColoringStrategyParameter.Float RANGE
            = new ColoringStrategyParameter.Float("Range", DEFAULT_RANGE, 0.1f, null, 0.1f);
    /**
     * Parameters.
     */
    private static final List<ColoringStrategyParameter<?>> PARAMETERS = Collections.singletonList(RANGE);
    /**
     * Warning message.
     */
    private static final String WARNING = "Only charges of selected atoms are considered";
    /**
     * Range manager. 
     */
    private CoulombicColoringRangeManager rangeManager;
    
    /**
     * Creates a new selection Coulombic coloring strategy.
     * 
     * @param controller selection color controller
     * @param type coloring type
     * @param isDefault whether this is a {@code type}'s default strategy
     */
    public SelectionCoulombicColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, SelectionColoringGroup.SURFACE, type, CoulombicColoring.NAME, isDefault);
        // create range manager
        rangeManager = new CoulombicColoringRangeManager(controller);
    }

    @Override
    protected float[] getValues(List<Vertex> vertices, StructureSelection selection, ColorProfile profile) {
        List<Vector3f> positions = StreamEx.of(vertices).map(v -> v.getPosition()).toList();
        List<Vector3f> normals = StreamEx.of(vertices).map(v -> v.getNormal()).toList();
        
        return CoulombicColoring.getCharges(positions, normals,
                0.5f * CoulombicColoring.SURFACE_DISTANCE, selection.getAtoms());
    }

    @Override
    protected List<Color> getColors(List<Vertex> vertices, float[] charges,
            StructureSelection selection, ColorProfile profile) {
        
        float range;
        if (profile.hasUserValue(this, RANGE)) {
            // get user defined range from color profile
            range = getRange(profile);
            // update min and max
            boolean changed = rangeManager.updateRange(selection, profile, charges);
            if (changed) {
                requestRecolor();
            }
        } else {
            // determine range
            CoulombicColoring.Range r = CoulombicColoring.getRange(charges);
            rangeManager.putRange(selection, profile, r);
            // set automatic range as a user value
            range = CoulombicColoring.getRange(charges).getRange();
            setRange(profile, range);
        }
        
        return IntStream.range(0, charges.length)
                .mapToObj(i -> {
                    return CoulombicColoring.getColor(charges[i], range, profile);
                }).collect(Collectors.toList());
    }

    private float getRange(ColorProfile profile) {
        return profile.getParameter(this, RANGE);
    }
    
    private void setRange(ColorProfile profile, float range) {
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            controller.setColoringStrategyParameter(this, profile, RANGE, range);
        });
    }
    
    private void requestRecolor() {
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            controller.fireColoringChanged();
        });
    }
    
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return CoulombicColoring.ELEMENTS;
    }
    
    @Override
    public String getElementDescription(int elementId, Colorable selection) {
        ColorProfile cp = controller.getColorProfile(SelectionColoringGroup.SURFACE, selection);
        float r = getRange(cp);
        
        // display also min and max if whole range info is available
        Optional<CoulombicColoring.Range> range = rangeManager.findRange(selection, cp);
        if (range.isPresent()) {
            float min = range.get().getMin();
            float max = range.get().getMax();
            return CoulombicColoring.getColorElementDescription(elementId, r, min, max);
        }
        
        return CoulombicColoring.getColorElementDescription(elementId, r);
    }
    
    @Override
    public List<ColoringStrategyParameter<?>> getParameters() {
        return PARAMETERS;
    }
    
    @Override
    public Optional<String> getWarning(Colorable colorable) {
        return Optional.of(WARNING);
    }
    
}
