/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.color.ColorController;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.color.SelectionAtomColoringAdapter;
import java.util.Optional;

/**
 * Strategy for coloring selections using classification from the watergate
 * paper.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SelectionNMAColoringStrategy extends SelectionAtomColoringAdapter {

    public SelectionNMAColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(new NormalModeColoringStrategy(controller, type, isDefault));
    }

    @Override
    public Optional<String> getWarning(Colorable colorable) {
        if (colorable instanceof GlobalSelection == false) {
            return Optional.empty();
        }

        GlobalSelection gs = (GlobalSelection) colorable;
        return gs.getStructureSelections().keySet().stream()
                .map(ss -> ((NormalModeColoringStrategy) delegate).getWarning(ss))
                .filter(w -> w.isPresent())
                .findAny().orElse(Optional.empty());
    }

}
