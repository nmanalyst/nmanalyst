package cz.caver.controller.selection.color;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import com.caversoft.color.StorableColorProfile;
import com.caversoft.structure.color.StructureColoringType;
import com.caversoft.structure.color.strategy.AtomColoringStrategy;
import com.caversoft.structure.color.strategy.AtomCustomColoringStrategy;
import com.caversoft.structure.color.strategy.AtomElementColoringStrategy;
import com.caversoft.structure.color.strategy.ChainColoringStrategy;
import com.caversoft.structure.color.strategy.ResidueChargeColoringStrategy;
import com.caversoft.structure.color.strategy.ResidueColoringStrategy;
import com.caversoft.structure.color.strategy.ResidueHydrophobicityColoringStrategy;
import com.caversoft.structure.color.strategy.SecondaryStructureColoringStrategy;
import com.caversoft.structure.color.strategy.StructureRainbowColoringStrategy;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StorableGlobalSelection;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.awt.EventQueue;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Manages coloring of selections.
 * 
 * @author <a href="author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = SelectionColorController.class)
@WorkspaceMember(uuid = "b9e26f3e-19c7-491d-aaca-dce7679034df",
        dependecies = { "com.caversoft.loader.LoaderController", "cz.caver.controller.selection.SelectionController" })
public class SelectionColorController extends ColorController implements SelectionListener, WorkspaceListener {
    
    public final ColoringType ATOM_COLORING_TYPE;
    public final ColoringType RESIDUE_COLORING_TYPE;
    public final ColoringType CHAIN_COLORING_TYPE;
    public final ColoringType SECONDARY_STRUCTURE_COLORING_TYPE;
    public final ColoringType PHYSICAL_COLORING_TYPE;
    public final ColoringType UNIFORM_COLORING_TYPE;
    public final ColoringType CUSTOM_COLORING_TYPE;

    public static SelectionColorController getDefault() {
        return Lookup.getDefault().lookup(SelectionColorController.class);
    }
    
    public SelectionColorController() {
        // coloring types are registered
        // TODO extract to some registration class
        ATOM_COLORING_TYPE = registerColoringType(2, StructureColoringType.ATOM.getName(), false);
        RESIDUE_COLORING_TYPE = registerColoringType(3, StructureColoringType.RESIDUE.getName(), false);
        CHAIN_COLORING_TYPE = registerColoringType(4, StructureColoringType.CHAIN.getName(), false);
        SECONDARY_STRUCTURE_COLORING_TYPE = registerColoringType(5, StructureColoringType.SECONDARY_STRUCTURE.getName(), false);
        PHYSICAL_COLORING_TYPE = registerColoringType(7, StructureColoringType.PHYSICAL.getName(), false);
        UNIFORM_COLORING_TYPE = registerColoringType(1, StructureColoringType.UNIFORM.getName(), false);
        CUSTOM_COLORING_TYPE = registerColoringType(6, StructureColoringType.CUSTOM.getName(), true);
        
        init();
    }

    private void init() {
        // set event type 
        coloringGlobalType = ColoringGlobalType.SELECTION;

        // listeners are registered
        SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
        selectionController.addSelectionListener(this);

        // coloring strategies are registered
        registerStructureColoringStrategy(new AtomElementColoringStrategy(this, ATOM_COLORING_TYPE, true));
        registerColoringStrategy(new SelectionPartialChargeColoringStrategy(this, ATOM_COLORING_TYPE, false));
        // xjurc: merged with B-factor strategy
//        registerStructureColoringStrategy(new TemperatureFactorColoringStrategy(this, atomColoringType, false));
        registerColoringStrategy(new SelectionBFactorColoringStrategy(this, ATOM_COLORING_TYPE, false));

        registerStructureColoringStrategy(new ResidueColoringStrategy(this, RESIDUE_COLORING_TYPE, true));
        registerStructureColoringStrategy(new ResidueHydrophobicityColoringStrategy(this, RESIDUE_COLORING_TYPE, false));
        registerStructureColoringStrategy(new ResidueChargeColoringStrategy(this, RESIDUE_COLORING_TYPE, false));

        registerStructureColoringStrategy(new ChainColoringStrategy(this, CHAIN_COLORING_TYPE, true));

        registerStructureColoringStrategy(new SecondaryStructureColoringStrategy(this, SECONDARY_STRUCTURE_COLORING_TYPE, true));

        registerColoringStrategy(new SelectionCoulombicColoringStrategy(this, PHYSICAL_COLORING_TYPE, true));
        
        registerColoringStrategy(new SelectionUniformColoringStrategy(this, UNIFORM_COLORING_TYPE, true));
        registerStructureColoringStrategy(new StructureRainbowColoringStrategy(this, UNIFORM_COLORING_TYPE, false));

        registerStructureColoringStrategy(new AtomCustomColoringStrategy(this, CUSTOM_COLORING_TYPE, true));

        // selection coloring panel is registered
        registerColoringPanel(SelectionColoringPanel::new);
    }

    private void registerStructureColoringStrategy(AtomColoringStrategy strategy) {
        // adapt structure coloring strategy
        registerColoringStrategy(new SelectionAtomColoringAdapter(strategy));
    }
    
    @Override
    public void selectionAdded(GlobalSelection selection) {
        addColorable(selection, SelectionColorProfile::new, UNIFORM_COLORING_TYPE);
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        removeColorable(selection);
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        // no reaction
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        StorableSelectionColorProfiles storable = new StorableSelectionColorProfiles();
        
        // save all color profiles
        Map<ColorProfile, StorableColorProfile> storableProfiles = new IdentityHashMap<>();
        storable.colorProfiles = new HashMap<>();
        colorProfiles.forEach((colorable, profiles) -> {
            StorableGlobalSelection selection = context.getStorable(colorable, StorableGlobalSelection.class);
            storable.colorProfiles.put(selection, new HashSet<>());
            profiles.forEach(profile -> {
                StorableColorProfile sp = StorableColorProfile.newStorableColorProfile(colorable, profile);
                storable.colorProfiles.get(selection).add(sp);
                storableProfiles.put(profile, sp);
            });
        });
        
        // save active color profiles
        storable.activeColorProfiles = new HashSet<>();
        for (ColorProfile profile : activeColorProfiles) {
            storable.activeColorProfiles.add(storableProfiles.get(profile));
        }

        // save active rendering strategies
        storable.activeStrategyColoringGroups = new HashMap<>();
        activeColoringGroups.forEach((sel, groups) -> {
            StorableGlobalSelection selection = context.getStorable(sel, StorableGlobalSelection.class);
            storable.activeStrategyColoringGroups.put(selection, groups);
        });
        
        // save active coloring strategy
        storable.activeColorable = Optional.ofNullable(
                context.getStorable(activeColorable, StorableGlobalSelection.class));
        
        return storable;
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableSelectionColorProfiles storable = (StorableSelectionColorProfiles) data;
        
        Map<GlobalSelection, Set<ColorProfile>> profiles = new HashMap<>();
        Set<ColorProfile> activeProfiles = new HashSet<>();
        Map<GlobalSelection, Set<ColoringGroup>> activeGroups = new HashMap<>();
        
        // load all color profiles
        Map<StorableColorProfile, ColorProfile> loaded = new IdentityHashMap<>();
        storable.colorProfiles.forEach((sgs, storableProfiles) -> {
            GlobalSelection selection = context.getObject(sgs, GlobalSelection.class);
            profiles.put(selection, new HashSet<>());
            for (StorableColorProfile sp : storableProfiles) {
                ColorProfile profile = loadColorProfile(sp, SelectionColorProfile::new);
                profiles.get(selection).add(profile);
                loaded.put(sp, profile);
            }
        });
        
        // load active color profiles
        for (StorableColorProfile storableProfile : storable.activeColorProfiles) {
            activeProfiles.add(loaded.get(storableProfile));
        }
        
        // load active rendering strategies
        storable.activeStrategyColoringGroups.forEach((sel, groups) -> {
            GlobalSelection gs = context.getObject(sel, GlobalSelection.class);
            activeGroups.put(gs, groups);
        });
        
        // load active coloring strategy
        Colorable active;
        if (storable.activeColorable.isPresent()) {
            active = context.getObject(storable.activeColorable.get(), GlobalSelection.class);
        } else {
            active = null;
        }
        
        // update data structures on EDT, i.e., when accessed from EDT they will
        // be consistent
        EventQueue.invokeAndWait(() -> {
            // set color profiles
            colorProfiles.clear();
            colorProfiles.putAll(profiles);
            // set active color profiles
            activeColorProfiles.clear();
            activeColorProfiles.addAll(activeProfiles);
            // set active coloring groups
            activeColoringGroups.clear();
            activeColoringGroups.putAll(activeGroups);
            // set active colorable
            activeColorable = active;
        });
    }
    
}
