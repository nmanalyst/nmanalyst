package com.caversoft.structure.gui;

import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.strategy.PartialChargeColoringStrategy;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureModificationListener;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.OnShowing;

/**
 * Displays warnings about partial charge coloring of atoms when hydrogens are
 * not present in the colored structure.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = PartialChargeColoringWarningManager.class)
public class PartialChargeColoringWarningManager implements ColorListener, StructureModificationListener {

    /**
     * Warning message.
     */
    private static final String WARNING = "There are missing hydrogens in structure(s): %s. "
            + "Side-chain colors (e.g., ARG, LYS) might appear invalid.";
    /**
     * Color controller.
     */
    private StructureColorController colorController = Lookup.getDefault().lookup(StructureColorController.class);
    /**
     * Structures for which a warning was already displayed.
     */
    private Set<Structure> warned = new HashSet<>();

    public PartialChargeColoringWarningManager() {
        colorController.addColorListener(this);
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureModificationListener(this);
    }
    
    public void warnIfHydrogensMissing(Structure structure) {
        warnIfHydrogensMissing(Collections.singleton(structure));
    }
    
    public void warnIfHydrogensMissing(Collection<Structure> structures) {
        String names = structures.stream()
                .filter(s -> !s.isHydrogenPresent())
                .filter(s -> warned.add(s)) // warn only once
                .map(s -> s.getName())
                .collect(Collectors.joining(", "));
        
        if (!names.isEmpty()) {
            // warn
            Dialogs.showWarningDialog(
                    String.format(WARNING, names), "Partial Charge Coloring");
        }
    }
    
    @Override
    public void colorableAdded(Colorable colorable) {
        // nothing
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        if (colorable instanceof Structure) {
            warned.remove((Structure) colorable);
        }
    }

    @Override
    public void activeColorableChanged(Colorable colorable) {
        // nothing
    }

    @Override
    public void coloringChanged(ColoringGlobalType type) {
        if (type == ColoringGlobalType.STRUCTURE) {
            Structure s = (Structure) colorController.getActiveColorable();
            if (coloredByPartialCharge(s)) {
                warnIfHydrogensMissing(s);
            }
        }
    }

    @Override
    public void coloringGroupRegistered() {
        // nothing
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> elements) {
        // nothing
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> elements) {
        if (coloredByPartialCharge(structure)) {
            warnIfHydrogensMissing(structure);
        }
    }
    
    private boolean coloredByPartialCharge(Structure structure) {
        return colorController.getColorProfiles(structure).stream()
                .filter(cp -> cp.getColoringStrategy() instanceof PartialChargeColoringStrategy)
                .count() > 0;
    }
    
    /**
     * Registration.
     */
    @OnShowing
    public static class Registration implements Runnable {

        @Override
        public void run() {
            Lookup.getDefault().lookup(PartialChargeColoringWarningManager.class);
        }
        
    }
    
}
