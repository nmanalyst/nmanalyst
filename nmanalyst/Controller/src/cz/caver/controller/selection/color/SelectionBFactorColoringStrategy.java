package cz.caver.controller.selection.color;

import com.caversoft.color.ColorController;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.core.utilities.PromiseUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.algorithm.BFactorManager;
import com.caversoft.structure.color.strategy.BFactorColoringStrategy;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.StructureSelection;
import java.util.Set;
import java.util.stream.Collectors;
import net.tascalate.concurrent.Promise;
import org.openide.util.Lookup;

/**
 * Strategy for coloring selections according to atomic B-factors.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SelectionBFactorColoringStrategy extends SelectionAtomColoringAdapter {
    
    /**
     * Color controller.
     */
    private SelectionColorController controller;
    /**
     * B-factors manager.
     */
    private BFactorManager bFactorManager = Lookup.getDefault().lookup(BFactorManager.class);
    
    public SelectionBFactorColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(new BFactorColoringStrategy(controller, type, isDefault));
        this.controller = (SelectionColorController) controller;
    }

    @Override
    public void prepare() {
        // reset cancelled computations
        GlobalSelection selection = (GlobalSelection) controller.getActiveColorable();
        selection.getStructureSelections().keySet().forEach(this::prepareBFactors);
    }
    
    private void prepareBFactors(Structure s) {
        Promise<?> p = bFactorManager.getBFactors(s);
        if (p != null && PromiseUtils.cancelledOrFailed(p)) {
            bFactorManager.resetBFactors(s);
        }
    }

    @Override
    public String getElementDescription(int elementId, Colorable colorable) {
        if (!(colorable instanceof GlobalSelection)) {
            return "";
        }
        
        GlobalSelection gs = (GlobalSelection) colorable;
        
        Set<StructureSelection> selections = gs.getStructureSelections().values().stream()
                .filter(ss -> !ss.isEmpty())
                .collect(Collectors.toSet());
        
        if (selections.isEmpty()) {
            return "";
        } else if (selections.size() > 1) {
            // atoms are colored according to their structures instead of common range
            return (elementId < BFactorColoringStrategy.UNKNOWN_COLOR_ID) ? "N/A" : "";
        }
        
        StructureSelection ss = selections.stream().findAny().get();
        Structure structure = ss.getStructure();
        
        return BFactorColoringStrategy.getColorElementDescription(
                this, elementId, structure, controller.getActiveColorProfiles());
    }
    
}
