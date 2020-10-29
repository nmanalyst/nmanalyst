package cz.caver.controller.selection.color;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ElementColoringStrategy;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.selection.GlobalSelection;

/**
 * Strategy for coloring atoms in selections.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface SelectionAtomColoringStrategy extends ElementColoringStrategy<Atom, GlobalSelection> {
    
    /**
     * Returns color for an {@code atom} according to the {@code selection}
     * which contains the {@code atom}.
     * 
     * @param atom atom
     * @param selection selection
     * @param profile color profile
     * 
     * @return color for {@code atom}
     */
    @Override
    Color getColor(Atom atom, GlobalSelection selection, ColorProfile profile);
    
}
