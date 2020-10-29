package com.caversoft.tunnel.color;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import com.caversoft.color.StorableColorProfile;
import com.caversoft.log.Log;
import com.caversoft.tunnel.color.strategy.TunnelBottleneckColoringStrategy;
import com.caversoft.tunnel.color.strategy.TunnelClusterColoringStrategy;
import com.caversoft.tunnel.color.strategy.TunnelHydrophobicityColoringStrategy;
import com.caversoft.tunnel.color.strategy.TunnelCoulombicColoringStrategy;
import com.caversoft.tunnel.color.strategy.TunnelRankColoringStrategy;
import com.caversoft.tunnel.color.strategy.TunnelSimpleUniformColoringStrategy;
import com.caversoft.tunnel.color.strategy.TunnelStructureColoringStrategy;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.gui.TunnelColoringPanel;
import com.caversoft.tunnel.model.StorableTunnel;
import com.caversoft.tunnel.model.Tunnel;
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
 * Manages coloring of tunnels.
 * 
 * @author <a href="author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = TunnelColorController.class)
@WorkspaceMember(uuid = "0ea27862-1ed4-11e4-828b-b2227cce2b54",
        dependecies = {"com.caversoft.loader.LoaderController", "com.caversoft.tunnel.controller.TunnelController"})
public final class TunnelColorController extends ColorController implements TunnelListener, WorkspaceListener {

    private final Log log = new Log(TunnelColorController.class);

    private static final String COLOR_SCHEMES = "/com/caversoft/tunnel/resources/color/colorSchemes.xml";

    public final ColoringType UNIFORM_COLORING_TYPE;
    public final ColoringType GEOMETRIC_COLORING_TYPE;
    public final ColoringType PHYSICAL_COLORING_TYPE;

    public static TunnelColorController getDefault() {
        return Lookup.getDefault().lookup(TunnelColorController.class);
    }

    public TunnelColorController() {
        // coloring types are registered
        UNIFORM_COLORING_TYPE = registerColoringType(1, TunnelColoringType.UNIFORM.getName(), false);
        PHYSICAL_COLORING_TYPE = registerColoringType(2, TunnelColoringType.PHYSICAL.getName(), false);
        GEOMETRIC_COLORING_TYPE = registerColoringType(3, TunnelColoringType.GEOMETRIC.getName(), false);

        init();
    }

    private void init() {
        // set event type 
        coloringGlobalType = ColoringGlobalType.TUNNEL;

        // listeners are registered
        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelController.addTunnelEventListener(this);

        // add color schemes
        addColorSchemes(COLOR_SCHEMES);

        // coloring strategies are registered
        registerColoringStrategy(new TunnelClusterColoringStrategy(this, UNIFORM_COLORING_TYPE, true));
        registerColoringStrategy(new TunnelRankColoringStrategy(this, UNIFORM_COLORING_TYPE, false));
        registerColoringStrategy(new TunnelSimpleUniformColoringStrategy(this, UNIFORM_COLORING_TYPE, false));

        registerColoringStrategy(new TunnelHydrophobicityColoringStrategy(this, PHYSICAL_COLORING_TYPE, true));
        registerColoringStrategy(new TunnelCoulombicColoringStrategy(this, PHYSICAL_COLORING_TYPE, false));

        registerColoringStrategy(new TunnelBottleneckColoringStrategy(this, GEOMETRIC_COLORING_TYPE, true));
        registerColoringStrategy(new TunnelStructureColoringStrategy(this, GEOMETRIC_COLORING_TYPE, false));

        // tunnel coloring panel is registered
        registerColoringPanel(TunnelColoringPanel::new);
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        for (Tunnel t : e.getTunnelResult().getTunnels()) {
            addTunnelColorProfiles(t);
        }
    }

    private void addTunnelColorProfiles(Tunnel tunnel) {
        addColorable(tunnel, TunnelColorProfile::new, UNIFORM_COLORING_TYPE);
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        // TODO
//        e.getTunnelResult().getTunnels().forEach(this::removeColorable);
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        removeColorable(e.getTunnel());
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        // nothing
    }

    @Override
    public void activeTunnelSetsChanged() {
        // nothing
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // TODO maybe this is not used
        if (!colorProfiles.containsKey(e.getTunnel())) {
            addTunnelColorProfiles(e.getTunnel());
        }
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        StorableTunnelColorProfiles storable = new StorableTunnelColorProfiles();

        // save all color profiles
        Map<ColorProfile, StorableColorProfile> storableProfiles = new IdentityHashMap<>();
        storable.colorProfiles = new HashMap<>();
        colorProfiles.forEach((colorable, profiles) -> {
            if (colorable != null) {
                StorableTunnel tunnel = context.getStorable(colorable, StorableTunnel.class);
                storable.colorProfiles.put(tunnel, new HashSet<>());
                profiles.forEach((profile) -> {
                    StorableColorProfile sp = StorableColorProfile.newStorableColorProfile(colorable, profile);
                    storable.colorProfiles.get(tunnel).add(sp);
                    storableProfiles.put(profile, sp);
                });
            } else {
                int a = 0;
            }
        });

        // save active color profiles
        storable.activeColorProfiles = new HashSet<>();
        for (ColorProfile profile : activeColorProfiles) {
            storable.activeColorProfiles.add(storableProfiles.get(profile));
        }

        // save active rendering strategies
        storable.activeStrategyColoringGroups = new HashMap<>();
        activeColoringGroups.forEach((t, groups) -> {
            StorableTunnel tunnel = context.getStorable(t, StorableTunnel.class);
            storable.activeStrategyColoringGroups.put(tunnel, groups);
        });

        // save active coloring strategy
        storable.activeColorable = Optional.ofNullable(
                context.getStorable(activeColorable, StorableTunnel.class));

        return storable;
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableTunnelColorProfiles storable = (StorableTunnelColorProfiles) data;

        Map<Tunnel, Set<ColorProfile>> profiles = new HashMap<>();
        Set<ColorProfile> activeProfiles = new HashSet<>();
        Map<Tunnel, Set<ColoringGroup>> activeGroups = new HashMap<>();
        
        // load all color profiles
        Map<StorableColorProfile, ColorProfile> loaded = new IdentityHashMap<>();
        storable.colorProfiles.forEach((st, storableProfiles) -> {
            Tunnel tunnel = context.getObject(st, Tunnel.class);
            profiles.put(tunnel, new HashSet<>());
            for (StorableColorProfile sp : storableProfiles) {
                ColorProfile profile = loadColorProfile(sp, TunnelColorProfile::new);
                profiles.get(tunnel).add(profile);
                loaded.put(sp, profile);
            }
        });

        // load active color profiles
        for (StorableColorProfile storableProfile : storable.activeColorProfiles) {
            activeProfiles.add(loaded.get(storableProfile));
        }

        // load active rendering strategies
        storable.activeStrategyColoringGroups.forEach((st, groups) -> {
            Tunnel tunnel = context.getObject(st, Tunnel.class);
            activeGroups.put(tunnel, groups);
        });

        // load active coloring strategy
        Colorable active;
        if (storable.activeColorable.isPresent()) {
            active = context.getObject(storable.activeColorable, Tunnel.class);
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
