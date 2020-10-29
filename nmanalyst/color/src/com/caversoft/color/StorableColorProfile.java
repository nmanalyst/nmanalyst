package com.caversoft.color;

import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.color.strategy.StorableColoringStrategy;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import one.util.streamex.StreamEx;

/**
 * Storable counterpart of a color profile. The storable color profile stores
 * only colors of present elements w.r.t. the colorable it is assigned to.
 * <p>
 * Versions:
 * <ul>
 *   <li>29.11.17 21:55 - type and name of {@code String renderingStrategyGroup}
 *     changed to {@code ColoringGroup coloringGroup}. The migration for this
 *     change is implemented by the classes that contain this class, e.g.,
 *     {@code StorableStructureColorProfiles}.
 *   </li>
 *   <li>29.11.17 21:56 - new field {@code Optional<String> activeScheme} added.
 *   </li>
 * </ul>
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = StorableColorProfile.UUID,
        fieldOrder = { "strategies", "currentStrategies", "activeStrategy", "coloringGroup", "activeScheme" })
public class StorableColorProfile {
    
    public static final String UUID = "8713ca72-470c-403f-9e82-0870ac13372b";
    
    @XStreamAlias("strategies")
    public Set<StorableColoringStrategy> strategies;
    
    @XStreamAlias("currentStrategies")
    public Set<StorableColoringStrategy> currentStrategies;
    
    @XStreamAlias("activeStrategy")
    public StorableColoringStrategy activeStrategy;
    
    @XStreamAlias("coloringGroup")
    public ColoringGroup coloringGroup;
    
    @XStreamAlias("activeScheme")
    public Optional<String> activeScheme;
    
    public StorableColorProfile() {
        // for deserialization
    }
    
    public static StorableColorProfile newStorableColorProfile(Colorable colorable, ColorProfile profile) {        
        // store all strategies
        // AJ: probably identity hash map is not necessary, but it is ok
        Map<ColoringStrategy, StorableColoringStrategy> storableStrategies
                = StreamEx.ofValues(profile.getColoringStrategies())
                    .flatMap(cs -> cs.keySet().stream()) // get stream of coloring strategies without colors
                    .mapToEntry(cs -> cs) // duplicate strategies as (strategy, strategy) pairs
                    .mapValues(cs -> newStorableColoringStrategy(cs, colorable, profile))
                    .toCustomMap(IdentityHashMap::new);
        
        StorableColorProfile scp = new StorableColorProfile();
        scp.strategies = new HashSet<>(storableStrategies.values());
        
        // store current strategies
        scp.currentStrategies = new HashSet<>();
        for (ColoringStrategy strategy : profile.getCurrentColoringStrategies()) {
            StorableColoringStrategy storable = storableStrategies.get(strategy);
            scp.currentStrategies.add(storable);
        }
        
        ColorScheme scheme = profile.getActiveScheme();
        
        // store active strategy
        scp.activeStrategy = storableStrategies.get(profile.getColoringStrategy());
        scp.coloringGroup = profile.getColoringGroup();
        scp.activeScheme = scheme != null ? Optional.of(scheme.getName()) : Optional.empty();
        
        return scp;
    }
    
    /**
     * Factory method for creating storable counterparts of coloring strategies
     * that store only colors of present elements of only active strategies.
     */
    private static StorableColoringStrategy newStorableColoringStrategy(
            ColoringStrategy strategy, Colorable colorable, ColorProfile profile) {
        
        if (Objects.equals(strategy, profile.getColoringStrategy())) {
            // store colors of ONLY present elements of ONLY active strategies
            Map<Integer, Color> colors = StreamEx.of(strategy.getPresentElements(colorable, profile))
                    .filter(pe -> pe != null) // some strategies might not be initialized
                    .flatMap(pe -> pe.keySet().stream())
                    .mapToEntry(eId -> strategy.getColor(eId, profile))
                    .toMap();
            
            return new StorableColoringStrategy(strategy, colors);
        } else {
            return new StorableColoringStrategy(strategy);
        }
    }
    
    /*
     * Migrations.
     */
    
    @WorkspaceMigration(timestamp = "29.11.2017 21:56", typeUUID = StorableColorProfile.UUID, typeMigrations = {
        @WorkspaceMigration.TypeMigration(typeUUID = StorableColorProfile.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_ADDED,
                fieldAlias = "coloringGroup", fieldType = "com.caversoft.color.ColoringGroup"),
        @WorkspaceMigration.TypeMigration(typeUUID = StorableColorProfile.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_ADDED,
                fieldAlias = "activeScheme", fieldType = "java.util.Optional")
    })
    static void addActiveScheme(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        // start a new node with same name and copy id
        destination.startNode(source.getNodeName());
        mc.copyAttributes(source, destination);
        
        // copy strategies, currentStrategies and activeStrategy
        mc.copyChild(source, destination);
        mc.copyChild(source, destination);
        mc.copyChild(source, destination);
        
        // copy only coloringGroup since the migration from
        // renderingStrategyGroup is performed by classes that contain us
        mc.copyChild(source, destination);
        
        // add activeScheme, default is none -> Optional.value == null -> empty node
        destination.startNode("activeScheme");
        destination.endNode();
        
        // end the migrated node
        destination.endNode();
    }
    
}
