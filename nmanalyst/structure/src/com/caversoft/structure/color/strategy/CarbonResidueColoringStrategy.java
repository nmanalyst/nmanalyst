package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.ColorSchemeManager;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.primary.Atom;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.openide.util.Lookup;

/**
 * Strategy for coloring carbons according to amino acids.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class CarbonResidueColoringStrategy extends AbstractAtomColoringStrategy {

    protected static final int CARBON_ELEMENT_ID = 6;
    protected static final int RESIDUE_ELEMENT_OFFSET = 1000;
    
    private final Comparator<Integer> CARBON_ELEMENT_COMPARATOR = (Integer o1, Integer o2) -> {
        if (o1 > RESIDUE_ELEMENT_OFFSET && o2 > RESIDUE_ELEMENT_OFFSET) {
            return o1.compareTo(o2);
        }
        if (o1 > RESIDUE_ELEMENT_OFFSET) {
            o1 = CARBON_ELEMENT_ID;
        }
        if (o2 > RESIDUE_ELEMENT_OFFSET) {
            o2 = CARBON_ELEMENT_ID;
        }
        return o1.compareTo(o2);
    };
    
    public CarbonResidueColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        this(controller, type, ResidueColoringStrategy.NAME, isDefault);
    }
    
    protected CarbonResidueColoringStrategy(ColorController controller, ColoringType type,
            String residueStrategy, boolean isDefault) {
        super(controller, type, residueStrategy, isDefault);
        initStructureColorSchemes(type, residueStrategy);
    }

    @Override
    public Color getColor(int index, ColorProfile colorProfile) {
        Color color = super.getColor(index, colorProfile);
        if (color == null) {
            color = Color.DEFAULT_COLOR;
            setColor(index, color, colorProfile);
        }
        return color;
    }
    
    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        if (atom.isCarbon()) {
            // color carbon according to residues
            int residueTypeId = atom.getResidue().getTypeId();
            return getColor(RESIDUE_ELEMENT_OFFSET + residueTypeId, colorProfile);
        }
        return super.getColor(atom, colorProfile);
    }
    
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        Map<Integer, String> elements = new HashMap<>();
        
        Map<Integer, String> atoms = colorable.getPresentElements(StructureColorController.getDefault().ATOM_COLORING_TYPE)
                .entrySet().stream()
                .filter(e -> e.getKey() != CARBON_ELEMENT_ID)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        
        elements.putAll(atoms);
        elements.putAll(getResidueElements(colorable));
        
        return elements;
    }

    protected Map<Integer, String> getResidueElements(Colorable colorable) {
        // FIXME move isAminoAcid impl to ResidueType
        int hohId = Chemistry.getResidueType("HOH").getId();
        int watId = Chemistry.getResidueType("WAT").getId();
        
        return colorable.getPresentElements(StructureColorController.getDefault().RESIDUE_COLORING_TYPE)
                .entrySet().stream()
                .filter(e -> e.getKey() != hohId && e.getKey() != watId)
                .collect(Collectors.toMap(e -> RESIDUE_ELEMENT_OFFSET + e.getKey(), Map.Entry::getValue));
    }
    
    @Override
    public String getElementName(int elementId) {
        if (elementId > RESIDUE_ELEMENT_OFFSET) {
            ResidueType rt = Chemistry.getResidueType(elementId - RESIDUE_ELEMENT_OFFSET);
            if (rt != null) {
                return "(6, C - " + rt.getName() + ")";
            } else {
                return "(Unknown)";
            }
        } else {
            return "(" + elementId + ", " + Chemistry.getAtomType(elementId).getName() + ")";
        }
    }
    
    @Override
    public Comparator<Integer> getElementComparator() {
        return CARBON_ELEMENT_COMPARATOR;
    }
    
    private void initStructureColorSchemes(ColoringType type, String residueStrategy) {
        ColoringType residueColoring = StructureColorController.getDefault().RESIDUE_COLORING_TYPE;
        
        ColorSchemeManager csm = Lookup.getDefault().lookup(ColorSchemeManager.class);
        
        ColorScheme residueScheme = csm.getDefaultColorScheme(residueColoring.getName(), residueStrategy);
        ColorScheme atomScheme = csm.getDefaultColorScheme(
                StructureColorController.getDefault().ATOM_COLORING_TYPE.getName(), AtomElementColoringStrategy.NAME);
        
        // make residue colors start from offset = 1000
        Map<Integer, Color> residueColors = residueScheme.getColors().entrySet().stream()
                .collect(Collectors.toMap(e -> RESIDUE_ELEMENT_OFFSET + e.getKey(), e -> e.getValue()));
        
        // create default color scheme
        ColorScheme defaultScheme = new ColorScheme.Builder(ColorScheme.DEFAULT_NAME)
                .schemeType(ColorScheme.SchemeType.BUILTIN)
                .coloringType(type.getName())
                .coloringStrategy(name)
                .colors(atomScheme.getColors())
                .colors(residueColors)
                .build();
        
        csm.addColorScheme(defaultScheme);
        
        // copy common color schemes as structure color schemes
        for (ColorScheme cs : csm.getColorSchemes(residueColoring, residueStrategy)) {
            if (cs.isDefault()) {
                continue;
            }
            
            // make residue colors start from offset = 1000
            Map<Integer, Color> diffColors = cs.getColors().entrySet().stream()
                .collect(Collectors.toMap(e -> RESIDUE_ELEMENT_OFFSET + e.getKey(), e -> e.getValue()));
            
            ColorScheme scs = new ColorScheme.Builder(cs.getName())
                    .schemeType(ColorScheme.SchemeType.BUILTIN)
                    .ancestor(defaultScheme)
                    .coloringType(type.getName())
                    .coloringStrategy(name)
                    .colors(diffColors)
                    .build();
            
            csm.addColorScheme(scs);
        }
    }
    
}
