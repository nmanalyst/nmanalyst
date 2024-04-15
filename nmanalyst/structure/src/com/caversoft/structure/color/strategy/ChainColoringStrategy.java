package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.ColorSchemeManager;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import java.util.Map;
import java.util.Random;
import one.util.streamex.EntryStream;
import one.util.streamex.IntStreamEx;
import org.apache.commons.lang3.StringUtils;
import org.openide.util.Lookup;

/**
 * Strategy for coloring chains. Chain colors are chosen according to the chain
 * identifier such that the coloring is consistent among all user sessions.
 * <p>
 * In order to make the coloring of subsequent chains more predictable, the
 * colors are mapped by <b>color</b> indices. A color index is generated from
 * the unique chain index when the chain name is numeric, or upper- or
 * lower-case only.
 * <p>
 * Finally, there is the {@link #getColor(Chain, ColorProfile)} method provided,
 * so that it is easier to obtain a color also for a general purpose.
 * 
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ChainColoringStrategy extends AbstractAtomColoringStrategy {

    private static final String NAME = "Chain identifier";
    private static final int COLOR_COUNT = 700;
    
    private static Random random = new Random(0);

    public ChainColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, NAME, isDefault);
    }

    /**
     * Utility method which enables to get chain color for the purpose of
     * general coloring, e.g., tooltip or sequence symbols coloring
     * 
     * @param chain chain
     * @param colorProfile color profile
     * 
     * @return chain color
     */
    public static Color getColor(Chain chain, ColorProfile colorProfile) {
        if (colorProfile ==  null){
            return Color.DEFAULT_COLOR;
        }
        int elementId = StructureHelper.toChainIdentifierIndex(chain.getIdentifier());
        int index = toColorIndex(elementId);
        // effectively delegates to instance of this strategy
        return colorProfile.getColor(StructureColorController.getDefault().CHAIN_COLORING_TYPE, index);
    }
    
    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        int elementId = StructureHelper.toChainIdentifierIndex(atom.getChain().getIdentifier());
        return getElementColor(elementId, colorProfile);
    }
    
    @Override
    public Color getColor(int index, ColorProfile colorProfile) {
        // initializes colors and prevents infinite recursion
        Color color = super.getColor(index, colorProfile);        
        if (color == null) {
            // there is more then 700 different colors in default color scheme, lets pick one
            int colorIdx = random.nextInt(COLOR_COUNT + 1);
            color = super.getColor(colorIdx, colorProfile);
            
            // add new color
            setColor(index, color, colorProfile);
            
            // update default color scheme with new color
            ColorSchemeManager colorSchemeManager = Lookup.getDefault().lookup(ColorSchemeManager.class);
            ColorScheme defaultScheme = colorSchemeManager.getDefaultColorScheme(this);
            defaultScheme.setColor(index, color);
        }
        
        return color;
    }

    @Override
    public Color getElementColor(int elementId, ColorProfile profile) {
        int index = toColorIndex(elementId);
        return getColor(index, profile);
    }
    
    @Override
    public void setElementColor(int elementId, Color color, ColorProfile profile) {
        int index = toColorIndex(elementId);
        setColor(index, color, profile);
    }
    
    @Override
    public Map<Integer, Color> exportColors(Colorable colorable, ColorProfile profile) {
        // needs to export colors since they are stored by color indices in profile
        return EntryStream.of(super.exportColors(colorable, profile))
                .mapKeys(ChainColoringStrategy::toColorIndex)
                .toMap();
    }
    
    private static int toColorIndex(int index) {
        String identifier = StructureHelper.toChainIdentifier(index);
        
        if (StringUtils.isNumeric(identifier) && identifier.charAt(0) != '0') {
            // number, return value
            return Integer.parseInt(identifier);
        } else if (StringUtils.isAllUpperCase(identifier)) {
            // all upper case, hash upper letters
            return IntStreamEx.range(0, identifier.length())
                    .map(i -> {
                        int base = (int) Math.pow(26, identifier.length() - i - 1);
                        return (identifier.charAt(i) - 'A') * base;
                    }).sum();
        } else if (StringUtils.isAllLowerCase(identifier)) {
            // all upper case, hash lower letters
            return IntStreamEx.range(0, identifier.length())
                    .map(i -> {
                        int base = (int) Math.pow(26, identifier.length() - i - 1);
                        return (identifier.charAt(i) - 'a') * base;
                    }).sum();
        } else {
            // mixed
            return StructureHelper.toChainIdentifierIndex(identifier);
        }
    }
    
}
