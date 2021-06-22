package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ElementColoringStrategy;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;

/**
 * Strategy for coloring atoms.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface AtomColoringStrategy extends ElementColoringStrategy<Atom, Structure> {

    /**
     * Returns color for an {@code atom}.
     * 
     * @param atom atom
     * @param profile color profile
     * 
     * @return color for {@code atom}
     */
    Color getColor(Atom atom, ColorProfile profile);
    
}
