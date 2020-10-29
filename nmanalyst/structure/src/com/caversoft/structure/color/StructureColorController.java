package com.caversoft.structure.color;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import com.caversoft.color.StorableColorProfile;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.strategy.AtomCustomColoringStrategy;
import com.caversoft.structure.color.strategy.AtomElementColoringStrategy;
import com.caversoft.structure.color.strategy.BFactorColoringStrategy;
import com.caversoft.structure.color.strategy.ChainColoringStrategy;
import com.caversoft.structure.color.strategy.CoulombicColoringStrategy;
import com.caversoft.structure.color.strategy.DonorsAcceptorsColoringStrategy;
import com.caversoft.structure.color.strategy.PartialChargeColoringStrategy;
import com.caversoft.structure.color.strategy.ResidueChargeColoringStrategy;
import com.caversoft.structure.color.strategy.ResidueColoringStrategy;
import com.caversoft.structure.color.strategy.ResidueHydrophobicityColoringStrategy;
import com.caversoft.structure.color.strategy.SecondaryStructureColoringStrategy;
import com.caversoft.structure.color.strategy.StructureRainbowColoringStrategy;
import com.caversoft.structure.color.strategy.StructureUniformColoringStrategy;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.gui.StructureColoringPanel;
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
 * Manages coloring of structures
 * 
 * @author <a href="author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = StructureColorController.class)
@WorkspaceMember(uuid = "b625b393-b34d-4a00-a0b7-cf72b934ecc9", dependecies = {"com.caversoft.loader.LoaderController"})
public final class StructureColorController extends ColorController implements StructureListener, WorkspaceListener {

    private final Log log = new Log(StructureColorController.class);

    private static final String COLOR_SCHEMES = "/com/caversoft/structure/resources/color/colorSchemes.xml";
    
    public final ColoringType ATOM_COLORING_TYPE;
    public final ColoringType RESIDUE_COLORING_TYPE;
    public final ColoringType CHAIN_COLORING_TYPE;
    public final ColoringType SECONDARY_STRUCTURE_COLORING_TYPE;
    public final ColoringType PHYSICAL_COLORING_TYPE;
    public final ColoringType UNIFORM_COLORING_TYPE;
    public final ColoringType CUSTOM_COLORING_TYPE;

    public static StructureColorController getDefault() {
        return Lookup.getDefault().lookup(StructureColorController.class);
    }
    
    public StructureColorController() {
        // coloring types are registered
        // TODO should be done externally in order to enable extensibility
        ATOM_COLORING_TYPE = registerColoringType(1, StructureColoringType.ATOM.getName(), false);
        RESIDUE_COLORING_TYPE = registerColoringType(3, StructureColoringType.RESIDUE.getName(), false);
        CHAIN_COLORING_TYPE = registerColoringType(4, StructureColoringType.CHAIN.getName(), false);
        SECONDARY_STRUCTURE_COLORING_TYPE = registerColoringType(5, StructureColoringType.SECONDARY_STRUCTURE.getName(), false);
        PHYSICAL_COLORING_TYPE = registerColoringType(6, StructureColoringType.PHYSICAL.getName(), false);
        UNIFORM_COLORING_TYPE = registerColoringType(7, StructureColoringType.UNIFORM.getName(), false);
        CUSTOM_COLORING_TYPE = registerColoringType(8, StructureColoringType.CUSTOM.getName(), true);
        
        init();
    }

    private void init() {
        // set event type 
        coloringGlobalType = ColoringGlobalType.STRUCTURE;

        // listeners are registered
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);

        // add color schemes
        addColorSchemes(COLOR_SCHEMES);
        
        // coloring strategies are registered
        registerColoringStrategy(new AtomElementColoringStrategy(this, ATOM_COLORING_TYPE, true));
        registerColoringStrategy(new PartialChargeColoringStrategy(this, ATOM_COLORING_TYPE, false));
        // xjurc: merged with B-factor strategy
//        registerColoringStrategy(new TemperatureFactorColoringStrategy(this, atomColoringType, false));
        registerColoringStrategy(new BFactorColoringStrategy(this, ATOM_COLORING_TYPE, false));
        registerColoringStrategy(new DonorsAcceptorsColoringStrategy(this, ATOM_COLORING_TYPE, false));
        
        registerColoringStrategy(new ResidueColoringStrategy(this, RESIDUE_COLORING_TYPE, true));
        registerColoringStrategy(new ResidueHydrophobicityColoringStrategy(this, RESIDUE_COLORING_TYPE, false));
        registerColoringStrategy(new ResidueChargeColoringStrategy(this, RESIDUE_COLORING_TYPE, false));

        registerColoringStrategy(new ChainColoringStrategy(this, CHAIN_COLORING_TYPE, true));

        registerColoringStrategy(new SecondaryStructureColoringStrategy(this, SECONDARY_STRUCTURE_COLORING_TYPE, true));

        registerColoringStrategy(new CoulombicColoringStrategy(this, PHYSICAL_COLORING_TYPE, true));
        
        registerColoringStrategy(new StructureUniformColoringStrategy(this, UNIFORM_COLORING_TYPE, true));
        registerColoringStrategy(new StructureRainbowColoringStrategy(this, UNIFORM_COLORING_TYPE, false));

        registerColoringStrategy(new AtomCustomColoringStrategy(this, CUSTOM_COLORING_TYPE, true));
        
        // structure coloring panel is registered
        registerColoringPanel(StructureColoringPanel::new);
    }

    @Override
    public void structureAdded(StructureEvent e) {
        addColorable(e.getStructure(), StructureColorProfile::new, ATOM_COLORING_TYPE);
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        removeColorable(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // no reaction
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        StorableStructureColorProfiles storable = new StorableStructureColorProfiles();
        
        // save all color profiles
        Map<ColorProfile, StorableColorProfile> storableProfiles = new IdentityHashMap<>();
        storable.colorProfiles = new HashMap<>();
        colorProfiles.forEach((colorable, profiles) -> {
            StorableStructure structure = context.getStorable(colorable, StorableStructure.class);
            storable.colorProfiles.put(structure, new HashSet<>());
            profiles.forEach(profile -> {
                StorableColorProfile sp = StorableColorProfile.newStorableColorProfile(colorable, profile);
                storable.colorProfiles.get(structure).add(sp);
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
        activeColoringGroups.forEach((s, groups) -> {
            StorableStructure structure = context.getStorable(s, StorableStructure.class);
            storable.activeStrategyColoringGroups.put(structure, groups);
        });
        
        // save active coloring strategy
        storable.activeColorable = Optional.ofNullable(
                context.getStorable(activeColorable, StorableStructure.class));
        
        return storable;
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableStructureColorProfiles storable = (StorableStructureColorProfiles) data;
        
        // load to thread local collections
        Map<Colorable, Set<ColorProfile>> profiles = new HashMap<>();
        Set<ColorProfile> activeProfiles = new HashSet<>();
        Map<Colorable, Set<ColoringGroup>> activeGroups = new HashMap<>();
        
        // load all color profiles
        Map<StorableColorProfile, ColorProfile> loaded = new IdentityHashMap<>();
        storable.colorProfiles.forEach((ss, storableProfiles) -> {
            Structure structure = context.getObject(ss, Structure.class);
            if (structure != null) {
                profiles.put(structure, new HashSet<>());
                for (StorableColorProfile sp : storableProfiles) {
                    ColorProfile profile = loadColorProfile(sp, StructureColorProfile::new);
                    profiles.get(structure).add(profile);
                    loaded.put(sp, profile);
                }
            } else {
                // structure may not have been loaded, missing sources or error
                log.info("Color profile not loaded. Missing structure " + ss.name);
            }
        });
        
        // load active color profiles
        for (StorableColorProfile storableProfile : storable.activeColorProfiles) {
            ColorProfile profile = loaded.get(storableProfile);
            if (profile != null) {
                // profile may not have been loaded due to missing structure
                activeProfiles.add(profile);
            }
        }

        // load active rendering strategies
        storable.activeStrategyColoringGroups.forEach((storedStructure, groups) -> {
            // structure may not have been loaded, missing sources or error
            Structure structure = context.getObject(storedStructure, Structure.class);
            if (structure != null) {
                activeGroups.put(structure, groups);
            }
        });
        
        // load active coloring strategy
        Colorable active;
        if (storable.activeColorable.isPresent()) {
            active = context.getObject(storable.activeColorable.get(), Structure.class);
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
