package com.caversoft.tunnel.color;

import com.caversoft.color.ColoringGroup;
import com.caversoft.color.StorableColorProfile;
import com.caversoft.structure.color.StorableStructureColorProfiles;
import com.caversoft.tunnel.model.StorableTunnel;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Storable representation of {@link TunnelColorController}'s data.
 * <p>
 * Versions:
 * <ul>
 *   <li>29.11.17 21:55 - coloring group representation changed from
 *     {@link String} to {@link ColoringGroup}. This change affected the type of
 *     the field {@code activeRenderingStrategyGroups} of this class and also
 *     the type of the field {@code renderingStrategyGroup} from
 *     {@link StorableColorProfile}. Moreover, the names of both fields were
 *     changed in order to more closely match their content, i.e., coloring
 *     group.
 *     <br/><br/>
 *     Pseudo-code of changes:
 *     <pre>{@code
 *  Map<StorableStructure, Set<String>> activeRenderingStrategyGroups -> Map<StorableStructure, Set<ColoringGroup>> activeColoringGroups
 *  String StorableColorProfile.renderingStrategyGroup -> ColoringGroup StorableColorProfile.coloringGroup
 *     }</pre>
 *     Additionaly, type of field {@code StorableTunnel activeColorable}
 *     changed to {@code Optional<StorableTunnel> activeColorable}.
 *   </li>
 *   <li>26.01.18 12:30 - removed fields {@code activeStrategyColoringType} and
 *     {@code activeStrategyName}.
 *   </li>
 *   </li>
 * </ul>
 * TODO think about extracting fields to common superclass to Color module
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = StorableTunnelColorProfiles.UUID,
        fieldOrder = { "colorProfiles", "activeColorProfiles", "activeStrategyColoringGroups", "activeColorable" })
public class StorableTunnelColorProfiles {

    public static final String UUID = "161c53a6-1ed4-11e4-828b-b2227cce2b54";
    
    @XStreamAlias("colorProfiles")
    public Map<StorableTunnel, Set<StorableColorProfile>> colorProfiles;
    
    @XStreamAlias("activeColorProfiles")
    public Set<StorableColorProfile> activeColorProfiles;
    
    @XStreamAlias("activeStrategyColoringGroups")
    public Map<StorableTunnel, Set<ColoringGroup>> activeStrategyColoringGroups;
    
    @XStreamAlias("activeColorable")
    public Optional<StorableTunnel> activeColorable;
    
    /*
     * Migrations.
     */
    
    @WorkspaceMigration(timestamp = "29.11.2017 21:55", typeUUID = StorableTunnelColorProfiles.UUID,
            schemaMigrations = {
                @WorkspaceMigration.SchemaMigration(typeUUID = TunnelColoringGroup.UUID, kind = WorkspaceMigration.SchemaMigrationKind.TYPE_ADDED,
                    alias = "com.caversoft.tunnel.color.TunnelColoringGroup", type = "com.caversoft.tunnel.color.TunnelColoringGroup"),
            },
            typeMigrations = {
                @WorkspaceMigration.TypeMigration(typeUUID = StorableTunnelColorProfiles.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_ADDED,
                    fieldAlias = "activeStrategyColoringGroups", fieldType = "java.util.Map"),
                @WorkspaceMigration.TypeMigration(typeUUID = StorableTunnelColorProfiles.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_TYPE_CHANGED,
                    fieldAlias = "activeColorable", fieldType = "java.util.Optional")
    })
    static void toActiveStrategyColoringGroups(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        final String TUNNEL_COLORING_GROUP_CLASS = "com.caversoft.tunnel.color.TunnelColoringGroup";
        final String STORABLE_TUNNEL_CLASS = "com.caversoft.tunnel.model.StorableTunnel";
        
        StorableStructureColorProfiles.toActiveStrategyColoringGroups(source, destination, mc,
                TUNNEL_COLORING_GROUP_CLASS,
                TunnelColoringGroup.UUID,
                StorableTunnelColorProfiles::coloringGroupMapper,
                STORABLE_TUNNEL_CLASS);
    }
    
    private static String coloringGroupMapper(String value) {
        // fail-safe mapping
        return "SPHERES_AND_CENTERLINE";
    }
    
    @WorkspaceMigration(timestamp = "26.01.2018 12:30", typeUUID = StorableTunnelColorProfiles.UUID)
    static void removeActiveStrategyFields(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        StorableStructureColorProfiles.removeActiveStrategyNodes(source, destination, mc);
    }
    
}
