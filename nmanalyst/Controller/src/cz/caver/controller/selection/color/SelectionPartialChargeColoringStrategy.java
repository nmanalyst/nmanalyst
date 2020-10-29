package cz.caver.controller.selection.color;

import com.caversoft.color.ColorController;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.color.strategy.PartialChargeColoringStrategy;
import cz.caver.controller.selection.GlobalSelection;
import java.util.Optional;

/**
 * Strategy for coloring selection using partial charge. The strategy emplys
 * {@link PartialChargeColoringStrategy}, but adapts its getWarningImpl method,
 * so that the warning can be generated also for selections.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SelectionPartialChargeColoringStrategy extends SelectionAtomColoringAdapter {

    private PartialChargeColoringStrategy impl;
    
    public SelectionPartialChargeColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(new PartialChargeColoringStrategy(controller, type, isDefault));
        impl = (PartialChargeColoringStrategy) delegate;
    }

    @Override
    public Optional<String> getWarning(Colorable colorable) {
        if (colorable instanceof GlobalSelection == false) {
            return Optional.empty();
        }
        
        GlobalSelection gs = (GlobalSelection) colorable;
        return gs.getStructureSelections().keySet().stream()
                .map(ss -> impl.getWarning(ss))
                .filter(w -> w.isPresent())
                .findAny().orElse(Optional.empty());
    }
    
}
