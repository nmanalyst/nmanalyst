package cz.caver.controller.selection.color;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.strategy.ColoringStrategyAdapter;
import com.caversoft.structure.color.strategy.AtomColoringStrategy;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.selection.GlobalSelection;
import java.util.Collections;
import java.util.Set;

/**
 * This class adapts a structure atom coloring strategy in order to color a
 * selection's atoms in the structure's manner.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SelectionAtomColoringAdapter extends ColoringStrategyAdapter<AtomColoringStrategy>
        implements SelectionAtomColoringStrategy {

    /**
     * Supported coloring groups (all).
     */
    private static final Set<ColoringGroup> GROUPS
            = Collections.unmodifiableSet(SelectionColoringGroup.ALL_COLORING_GROUPS);
    
    /**
     * Creates a new selection coloring strategy instance which delegates the
     * coloring to the supplied {@code delegate}.
     * 
     * @param delegate a strategy to which this strategy delegates
     */
    public SelectionAtomColoringAdapter(AtomColoringStrategy delegate) {
        super(delegate);
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * The color for the atom is returned using the atom coloring strategy to
     * which this strategy delegates.
     */
    @Override
    public Color getColor(Atom atom, GlobalSelection selection, ColorProfile colorProfile) {
        return delegate.getColor(atom, colorProfile);
    }

    @Override
    public Set<ColoringGroup> getGroups() {
        return GROUPS;
    }
    
}
