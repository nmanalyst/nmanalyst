package cz.caver.controller.selection.color;

import com.caversoft.color.ColoringGroup;
import com.caversoft.color.StorableColorProfile;
import com.caversoft.structure.color.StorableStructureColorProfiles;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.controller.selection.StorableGlobalSelection;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Storable representation of {@link SelectionColorController}'s data.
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
 *     Additionaly, type of field {@code StorableGlobalSelection activeColorable}
 *     changed to {@code Optional<StorableGlobalSelection> activeColorable}.
 *   </li>
 *   <li>26.01.18 12:30 - removed fields {@code activeStrategyColoringType} and
 *     {@code activeStrategyName}.
 *   </li>
 * </ul>
 * TODO think about extracting fields to common superclass to Color module
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = StorableSelectionColorProfiles.UUID,
        fieldOrder = { "colorProfiles", "activeColorProfiles", "activeStrategyColoringGroups", "activeColorable" })
public class StorableSelectionColorProfiles {

    public static final String UUID = "8b2147f1-e91c-4f92-bf67-6cfa4d3b7b40";
    
    @XStreamAlias("colorProfiles")
    public Map<StorableGlobalSelection, Set<StorableColorProfile>> colorProfiles;
    
    @XStreamAlias("activeColorProfiles")
    public Set<StorableColorProfile> activeColorProfiles;
    
    @XStreamAlias("activeStrategyColoringGroups")
    public Map<StorableGlobalSelection, Set<ColoringGroup>> activeStrategyColoringGroups;
    
    @XStreamAlias("activeColorable")
    public Optional<StorableGlobalSelection> activeColorable;
    
    @WorkspaceMigration(timestamp = "29.11.2017 21:55", typeUUID = StorableSelectionColorProfiles.UUID,
            schemaMigrations = {
                @WorkspaceMigration.SchemaMigration(typeUUID = SelectionColoringGroup.UUID, kind = WorkspaceMigration.SchemaMigrationKind.TYPE_ADDED,
                    alias = "cz.caver.controller.selection.color.SelectionColoringGroup", type = "cz.caver.controller.selection.color.SelectionColoringGroup"),
            },
            typeMigrations = {
        @WorkspaceMigration.TypeMigration(typeUUID = StorableSelectionColorProfiles.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_ADDED,
                    fieldAlias = "activeStrategyColoringGroups", fieldType = "java.util.Map"),
                @WorkspaceMigration.TypeMigration(typeUUID = StorableSelectionColorProfiles.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_TYPE_CHANGED,
                    fieldAlias = "activeColorable", fieldType = "java.util.Optional")
    })
    static void toActiveStrategyColoringGroups(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        final String SELECTION_COLORING_GROUP_CLASS = "cz.caver.controller.selection.color.SelectionColoringGroup";
        final String STORABLE_GLOBAL_SELECTION_CLASS = "cz.caver.controller.selection.StorableGlobalSelection";
        
        StorableStructureColorProfiles.toActiveStrategyColoringGroups(source, destination, mc,
                SELECTION_COLORING_GROUP_CLASS,
                SelectionColoringGroup.UUID,
                StorableSelectionColorProfiles::coloringGroupMapper,
                STORABLE_GLOBAL_SELECTION_CLASS);
        }
        
    private static String coloringGroupMapper(String value) {
        // fail-safe mapping
        return "ATOMS_AND_BONDS";
    }
    
    @WorkspaceMigration(timestamp = "26.01.2018 12:30", typeUUID = StorableSelectionColorProfiles.UUID)
    static void removeActiveStrategyFields(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        StorableStructureColorProfiles.removeActiveStrategyNodes(source, destination, mc);
    }
        
}
