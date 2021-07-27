package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.ColorSchemeManager;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.color.settings.ColorSettings;
import com.caversoft.color.settings.ColorsOptionsPanelController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.primary.Atom;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import one.util.streamex.EntryStream;
import org.openide.util.Lookup;

/**
 * Strategy for coloring atoms by their chemical elements. This class is used
 * to color structures as well as selections, but as two instances. Moreover,
 * the "structure" instance copies the common color schemes for itself.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class AtomElementColoringStrategy extends AbstractAtomColoringStrategy {

    private static final int CARBON_ELEMENT_ID = 6;
    private static final int COLORED_CARBON_ELEMENT_OFFSET = 1000;

    /**
     * Atom element coloring strategy name.
     */
    public static final String NAME = "Atom element";
    
    private static final String NAME_STRUCTURE = "Atom element (structure)";
    private static final String GRAY_COLOR_SCHEME_NAME = "Gray";
    
    private final ColorScheme GRAY_COLOR_SCHEME;
    private final boolean structure;
    
    private final Comparator<Integer> COLORED_CARBON_ELEMENT_COMPARATOR = (Integer o1, Integer o2) -> {
        if (o1 > COLORED_CARBON_ELEMENT_OFFSET) {
            o1 = CARBON_ELEMENT_ID;
        }
        if (o2 > COLORED_CARBON_ELEMENT_OFFSET) {
            o2 = CARBON_ELEMENT_ID;
        }
        return o1.compareTo(o2);
    };
    
    public AtomElementColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, getName(controller), isDefault);
        
        if (controller instanceof StructureColorController) {
            GRAY_COLOR_SCHEME = initStructureColorSchemes(type);
            structure = true;
        } else {
            GRAY_COLOR_SCHEME = null;
            structure = false;
        }
    }

    private static String getName(ColorController controller) {
        if (controller instanceof StructureColorController) {
            return NAME_STRUCTURE;
        }
        return NAME;
    }
    
    @Override
    public Color getColor(int index, ColorProfile colorProfile) {
        if (index > COLORED_CARBON_ELEMENT_OFFSET) {
            // colored carbon
            // FIXME getColor(int) causes StackOverflowException by calling us
            Color color = colorProfile.getColors(this).get(index);
            if (color == null) {
                int structureId = index - COLORED_CARBON_ELEMENT_OFFSET;
                // generate new distict carbon color
                float hue = 120f
                        + ((structureId - 1) / 6) * 30f
                        + ((structureId - 1) % 6) * 360f / 6f;
                color = Color.getHSLColor(hue, 100f, 50f);
                // add new color to the default color scheme
                ColorSchemeManager csm = Lookup.getDefault().lookup(ColorSchemeManager.class);
                ColorScheme cs = csm.getDefaultColorScheme(this);
                cs.setColor(index, color);
                // add new color to color profile
                colorProfile.setColor(index, color);
            }
            return color;
        } else {
            return super.getColor(index, colorProfile);
        }
    }
    
    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        if (structure && ColorsOptionsPanelController.getColorCarbons()
                && atom.isCarbon() && colorProfile.getActiveScheme().isDefault()) {
            int structureId = atom.getStructure().getId();
            return getColor(COLORED_CARBON_ELEMENT_OFFSET + structureId, colorProfile);
        }
        return super.getColor(atom, colorProfile);
    }
    
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable, ColorProfile profile) {
        Map<Integer, String> elements = super.getPresentElements(colorable, profile);
        
        if (structure
                && ColorsOptionsPanelController.getColorCarbons()
                && profile.getActiveScheme() != null
                && profile.getActiveScheme().isDefault()) {
            Structure s = (Structure) colorable;
            // replace 6 C with 1000 + structure ID
            elements = new HashMap<>(elements);
            String carbon = elements.remove(CARBON_ELEMENT_ID);
            elements.put(COLORED_CARBON_ELEMENT_OFFSET + s.getId(), carbon);
        }
        
        return elements;
    }
    
    @Override
    public String getElementName(int elementId) {
        if (elementId > COLORED_CARBON_ELEMENT_OFFSET) {
            elementId = CARBON_ELEMENT_ID;
        }
        return "(" + elementId + ", " + Chemistry.getAtomType((byte) elementId).getName() + ")";
    }

    @Override
    public Comparator<Integer> getElementComparator() {
        return COLORED_CARBON_ELEMENT_COMPARATOR;
    }

    @Override
    public Map<Integer, Color> exportColors(Colorable colorable, ColorProfile profile) {
        Map<Integer, Color> colors =  super.exportColors(colorable, profile);
        
        if (structure && ColorsOptionsPanelController.getColorCarbons()
                && profile.getActiveScheme().isDefault()) {
            Structure s = (Structure) colorable;
            Color carbon = getColor(COLORED_CARBON_ELEMENT_OFFSET + s.getId(), profile);
            // replace 6 C with 1000 + structure ID
            colors = EntryStream.of(colors)
                    .filterKeys(id -> id < COLORED_CARBON_ELEMENT_OFFSET)
                    .append(CARBON_ELEMENT_ID, carbon)
                    .toMap();
        }
        
        return colors;
    }
    
    private ColorScheme initStructureColorSchemes(ColoringType type) {
        ColorSchemeManager csm = Lookup.getDefault().lookup(ColorSchemeManager.class);
        ColorScheme defaultScheme = csm.getDefaultColorScheme(type.getName(), NAME);
        
        // copy common color schemes as structure color schemes
        for (ColorScheme cs : csm.getColorSchemes(type, NAME)) {
            ColorScheme scs = new ColorScheme.Builder(cs.getName())
                    .schemeType(ColorScheme.SchemeType.BUILTIN)
                    .ancestor(defaultScheme)
                    .coloringType(type.getName())
                    .coloringStrategy(NAME_STRUCTURE)
                    .colors(cs.getColorDifferences())
                    .build();
            
            csm.addColorScheme(scs);
        }
        
        // create Gray color scheme (structure only)
        ColorScheme gcs = new ColorScheme.Builder(GRAY_COLOR_SCHEME_NAME)
                .schemeType(ColorScheme.SchemeType.BUILTIN)
                .ancestor(defaultScheme)
                .coloringType(this.type.getName())
                .coloringStrategy(NAME_STRUCTURE)
                .build();

        // add Gray color scheme is carbon coloring enabled
        if (ColorsOptionsPanelController.getColorCarbons()) {
            csm.addColorScheme(gcs);
        }

        // add listener to color preferences
        ColorsOptionsPanelController.getPreferences().addPreferenceChangeListener(pce -> {
            // listen to color carbons setting
            if (ColorSettings.COLOR_CARBONS.name().equals(pce.getKey())) {
                if (ColorsOptionsPanelController.getColorCarbons()) {
                    // add Gray scheme since Default will contain colored carbons
                    addGrayColorScheme();
                } else {
                    // remove Gray scheme if present
                    removeGrayColorScheme();
                }
            }
        });
        
        return gcs;
    }
    
    private void addGrayColorScheme() {
        ColorSchemeManager csm = Lookup.getDefault().lookup(ColorSchemeManager.class);
        csm.addColorScheme(GRAY_COLOR_SCHEME);
    }
    
    private void removeGrayColorScheme() {
        ColorSchemeManager csm = Lookup.getDefault().lookup(ColorSchemeManager.class);
        ColorScheme cs = csm.getColorScheme(this, GRAY_COLOR_SCHEME_NAME);
        if (cs != null) {
            csm.removeColorScheme(cs);
        }
    }
    
}
