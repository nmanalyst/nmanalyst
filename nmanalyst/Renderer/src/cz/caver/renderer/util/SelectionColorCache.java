package cz.caver.renderer.util;

import com.caversoft.color.Color;
import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.ColoringGroup;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColorProfile;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = SelectionColorCache.class)
public class SelectionColorCache implements SelectionListener, SelectionChangeListener, ColorListener {
    
    private SelectionColorController colorController
            = Lookup.getDefault().lookup(SelectionColorController.class);
    
    private Map<StructureSelection, Map<ColoringGroup, Map<Atom, Color>>> atomColors = new HashMap<>();

    public SelectionColorCache() {
        SelectionController sc = Lookup.getDefault().lookup(SelectionController.class);
        sc.addSelectionListener(this);
        sc.addSelectionChangeListener(this);
        
        colorController.addColorListener(this);
    }
    
    public Color getColor(ColoringGroup group, StructureSelection selection, Atom atom) {
        Map<ColoringGroup, Map<Atom, Color>> colorsByGroups = atomColors.get(selection);
        if (colorsByGroups == null) {
            colorsByGroups = new HashMap<>();
            atomColors.put(selection, colorsByGroups);
        }
        
        Map<Atom, Color> colors = colorsByGroups.get(group);
        if (colors == null) {
            colors = initColors(colorsByGroups, selection, group);
        }
        
        return colors.get(atom);
    }
    
    private Map<Atom, Color> initColors(Map<ColoringGroup, Map<Atom, Color>> colorsByGroups, StructureSelection selection, ColoringGroup group) {
        GlobalSelection gs = selection.getGlobalSelection();
        
        SelectionColorProfile scp =
                (SelectionColorProfile) colorController.getColorProfile(group, gs);
        
        Map<Atom, Color> colors = selection.getAtoms().stream()
                .collect(Collectors.toMap(Function.identity(), a -> scp.getColor(gs, a)));
        
        colorsByGroups.put(group, colors);
        
        return colors;
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        // nothing
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        selection.getStructureSelections().values().forEach(atomColors::remove);
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        // nothing
    }

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        // nothing
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        // nothing
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        selection.getStructureSelections().values().forEach(atomColors::remove);
    }
    
     @Override
    public void selectionNameChanged(GlobalSelection selection) {
        // nothing
    }
    
    @Override
    public void colorableAdded(Colorable colorable) {
        // nothing
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        // nothing
    }
    
    @Override
    public void activeColorableChanged(Colorable colorable) {
        // nothing
    }
    
    @Override
    public void coloringChanged(ColoringGlobalType type) {
        if (type == ColoringGlobalType.SELECTION) {
            atomColors.clear();
        }
    }

    @Override
    public void coloringGroupRegistered() {
        // nothing
    }
    
}
