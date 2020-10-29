package com.caversoft.structure.color;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColorListener;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.utilities.CodeUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Utility class from coulombic coloring which associates minimum and maximum
 * charges with color profiles.
 * 
 * @atuhor <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class CoulombicColoringRangeManager implements ColorListener {
    
    /**
     * Ranges.
     */
    private Map<Colorable, Map<ColorProfile, CoulombicColoring.Range>> ranges = new HashMap<>();

    public CoulombicColoringRangeManager(ColorController controller) {
        controller.addColorListener(this);
    }
    
    public void putRange(Colorable colorable, ColorProfile profile, CoulombicColoring.Range range) {
        getRanges(colorable).put(profile, range);
    }
    
    public Optional<CoulombicColoring.Range> findRange(Colorable colorable, ColorProfile profile) {
        return Optional.ofNullable(
                getRanges(colorable).get(profile));
    }
    
    public boolean updateRange(Colorable colorable, ColorProfile profile, float[] charges) {
        CodeUtils.checkEmpty(charges, "charges");
        
        Optional<CoulombicColoring.Range> range = findRange(colorable, profile);
        if (range.isPresent()) {
            // find min and max charges
            float min = charges[0];
            float max = charges[0];
            for (float ch : charges) {
                if (ch < min) {
                    min = ch;
                } else if (ch > max) {
                    max = ch;
                }
            }
            
            getRanges(colorable).put(profile,
                    new CoulombicColoring.Range(min, max, range.get().getRange()));
            
            // check whether range changed
            return Math.abs((range.get().getMax() - range.get().getMin()) - (max - min)) > 0.1f;
        }
        
        return true;
    }
    
    private Map<ColorProfile, CoulombicColoring.Range> getRanges(Colorable colorable) {
        return ranges.computeIfAbsent(colorable, k -> new HashMap<>());
    }
    
    @Override
    public void colorableAdded(Colorable colorable) {
        // nothing
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        ranges.remove(colorable);
    }

    @Override
    public void activeColorableChanged(Colorable colorable) {
        // nothing
    }

    @Override
    public void coloringChanged(ColoringGlobalType type) {
        // nothing
    }

    @Override
    public void coloringGroupRegistered() {
        // nothing
    }
    
}
