package com.caversoft.structure.color.strategy;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColoringType;

/**
 * Strategy for coloring carbons according to hydrophobicity of amino acids.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class CarbonHydrophobicityColoringStrategy extends CarbonResidueColoringStrategy {
    
    public CarbonHydrophobicityColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, ResidueHydrophobicityColoringStrategy.NAME, isDefault);
    }
    
}
