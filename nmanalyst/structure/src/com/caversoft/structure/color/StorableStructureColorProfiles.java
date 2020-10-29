package com.caversoft.structure.color;

import com.caversoft.color.ColoringGroup;
import com.caversoft.color.StorableColorProfile;
import com.caversoft.structure.controller.StorableStructure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.Migrations;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.MigrationConstants;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Storable representation of {@link StructureColorController}'s data.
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
 *     Additionaly, type of field {@code StorableStructure activeColorable}
 *     changed to {@code Optional<StorableStructure> activeColorable}.
 *   </li>
 *   <li>26.01.18 12:30 - removed fields {@code activeStrategyColoringType} and
 *     {@code activeStrategyName}.
 *   </li>
 * </ul>
 * TODO think about extracting fields to common superclass to Color module
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = StorableStructureColorProfiles.UUID,
        fieldOrder = { "colorProfiles", "activeColorProfiles", "activeStrategyColoringGroups", "activeColorable" })
public class StorableStructureColorProfiles {

    public static final String UUID = "0fc7b3f6-4193-4bd7-9f55-8b0ed7283b29";
    
    @XStreamAlias("colorProfiles")
    public Map<StorableStructure, Set<StorableColorProfile>> colorProfiles;
    
    @XStreamAlias("activeColorProfiles")
    public Set<StorableColorProfile> activeColorProfiles;
    
    @XStreamAlias("activeStrategyColoringGroups")
    public Map<StorableStructure, Set<ColoringGroup>> activeStrategyColoringGroups;
    
    @XStreamAlias("activeColorable")
    public Optional<StorableStructure> activeColorable;
    
    /*
     * Migrations.
     */
    
    @WorkspaceMigration(timestamp = "29.11.2017 21:55", typeUUID = StorableStructureColorProfiles.UUID,
            schemaMigrations = {
                @WorkspaceMigration.SchemaMigration(typeUUID = StructureColoringGroup.UUID, kind = WorkspaceMigration.SchemaMigrationKind.TYPE_ADDED,
                    alias = "com.caversoft.structure.color.StructureColoringGroup", type = "com.caversoft.structure.color.StructureColoringGroup"),
            },
            typeMigrations = {
                @WorkspaceMigration.TypeMigration(typeUUID = StorableStructureColorProfiles.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_ADDED,
                    fieldAlias = "activeStrategyColoringGroups", fieldType = "java.util.Map"),
                @WorkspaceMigration.TypeMigration(typeUUID = StorableStructureColorProfiles.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_TYPE_CHANGED,
                    fieldAlias = "activeColorable", fieldType = "java.util.Optional")
    })
    static void toActiveStrategyColoringGroups(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        final String STRUCTURE_COLORING_GROUP_CLASS = "com.caversoft.structure.color.StructureColoringGroup";
        final String STORABLE_STRUCTURE_CLASS = "com.caversoft.structure.controller.StorableStructure";
        
        toActiveStrategyColoringGroups(source, destination, mc,
                STRUCTURE_COLORING_GROUP_CLASS,
                StructureColoringGroup.UUID,
                StorableStructureColorProfiles::coloringGroupMapper,
                STORABLE_STRUCTURE_CLASS);
    }
    
    /**
     * Converts coloring group values from {@link String}-s to
     * {@link ColoringGroup}-s. The conversion is performed also for
     * {@link StorableColorProfile}-s contained in {@link #colorProfiles}.
     * <p>
     * The reasoning behind why {@link StorableColorProfile#coloringGroup} is
     * converted here is that in {@link StorableColorProfile} the specific
     * subclass of {@link ColoringGroup} is unknown.
     * 
     * @param source original data
     * @param destination migrated data
     * @param mc migration context
     * @param coloringGroupClass specific coloring group class
     * @param coloringGroupUUID UUID of specific coloring group class
     * @param coloringGroupMapper coloring group mapper, e.g., "Atoms & Bonds"
     *   -> "ATOMS_AND_BONDS"
     * @param activeColorableClass specific active colorable class, e.g.,
     *   {@link StorableStructure}
     * 
     * @throws MigrationException if migration fails
     */
    public static void toActiveStrategyColoringGroups(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc,
            String coloringGroupClass,
            String coloringGroupUUID,
            Function<String, String> coloringGroupMapper,
            String activeColorableClass) throws MigrationException {
        
        destination.startNode(source.getNodeName());
        mc.copyAttributes(source, destination);
        
        // migrate coloring groups in colorProfile-s
        Migrations.migrateMapValues(source, destination, mc, (src, dst, vmc) -> {
            toColoringGroupInColorProfiles(src, dst, vmc, coloringGroupClass, coloringGroupUUID, coloringGroupMapper);
        });
        
        // copy activeColorProfiles
        mc.copyChild(source, destination);
        
        // migrate to activeStrategyColoringGroups
        Migrations.migrateMapValues(source, destination, mc, "activeStrategyColoringGroups",
                (src, dst, vmc) -> {
            
            // copy <set> node
            dst.startNode(src.getNodeName());
            vmc.copyAttributes(src, dst);
            
            // migrate coloring groups, String-s to ColoringGroup-s
            while (src.hasMoreChildren()) {
                // fieldName == null since set elements are not class fields
                stringToColoringGroup(src, dst,
                        null, coloringGroupClass, coloringGroupUUID, coloringGroupMapper);
            }
            
            dst.endNode();
        });
        
        // copy activeColorable, might be null if there was no selection stored
        source.moveDown();
        boolean hasActiveColorable = source.getNodeName().equals("activeColorable");
        
        destination.startNode("activeColorable");
        if (hasActiveColorable) {
            // migrate activeColorable since present
            destination.startNode("value");
            destination.addAttribute("class", activeColorableClass);
            mc.copyAttributes(source, destination);
            mc.copyValue(source, destination);
            destination.endNode();
        }
        destination.endNode();
        
        if (!hasActiveColorable) {
            // add empty Optional as activeColorable
            destination.startNode("activeColorable");
            destination.endNode();
            // copy activeStrategyColoringType since we descended into it
            destination.startNode(source.getNodeName());
            mc.copyValue(source, destination);
            destination.endNode();
        }
        
        // ascend from activeColorable or activeStrategyColoringType
        source.moveUp();
        
        // copy (activeStrategyColoringType), activeStrategyName
        mc.copyChildren(source, destination);
        
        // end the migrated node
        destination.endNode();
    }
    
    private static void toColoringGroupInColorProfiles(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc,
            String coloringGroupClass,
            String coloringGroupUUID,
            Function<String, String> coloringGroupMapper) throws MigrationException {
        
        // copy <set> node
        destination.startNode(source.getNodeName());
        mc.copyAttributes(source, destination);

        while (source.hasMoreChildren()) {
            source.moveDown();
            
            // copy <StorableColorProfile> node
            destination.startNode(source.getNodeName());
            mc.copyAttributes(source, destination);
            
            // copy strategies, currentStrategies and activeStrategy
            mc.copyChild(source, destination);
            mc.copyChild(source, destination);
            mc.copyChild(source, destination);

            // migrate coloring groups, String to ColoringGroup
            stringToColoringGroup(source, destination,
                    "coloringGroup", coloringGroupClass, coloringGroupUUID, coloringGroupMapper);
        
            // end <StorableColorProfile> node
            destination.endNode();
            
            source.moveUp();
        }
        
        // end <set> node
        destination.endNode();
    }
    
    private static void stringToColoringGroup(HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            String fieldName,
            String coloringGroupClass,
            String coloringGroupUUID,
            Function<String, String> coloringGroupMapper) throws MigrationException {
        
        source.moveDown();
        if (fieldName != null) {
            destination.startNode(fieldName);
        } else {
            destination.startNode(coloringGroupClass);
        }

        if (fieldName != null) {
            destination.addAttribute("class", coloringGroupClass);
        }
        destination.addAttribute(MigrationConstants.UUID_ATTRIBUTE, coloringGroupUUID);
        
        // map and set value
        String value = coloringGroupMapper.apply(source.getValue());
        destination.setValue(value);
        
        destination.endNode();
        source.moveUp();
    }
    
    private static String coloringGroupMapper(String value) {
        switch (value) {
            case "Cartoon":
                return "CARTOON";
            case "Surface":
                return "SURFACE";
            default /* "Atoms & Bonds" */:
                // fail-safe mapping
                return "ATOMS_AND_BONDS";
        }
    }
    
    @WorkspaceMigration(timestamp = "26.01.2018 12:30", typeUUID = StorableStructureColorProfiles.UUID)
    static void removeActiveStrategyFields(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        removeActiveStrategyNodes(source, destination, mc);
    }
    
    public static void removeActiveStrategyNodes(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        destination.startNode(source.getNodeName());
        mc.copyAttributes(source, destination);
        
        // copy colorProfiles
        mc.copyChild(source, destination);
        // copy activeColorProfiles
        mc.copyChild(source, destination);
        // copy activeStrategyColoringGroups
        mc.copyChild(source, destination);
        // copy activeColorable
        mc.copyChild(source, destination);
        
        // skip activeStrategyColoringType if present
        if (source.hasMoreChildren()) {
            source.moveDown();
            source.moveUp();
        }
        // skip activeStrategyName if present
        if (source.hasMoreChildren()) {
            source.moveDown();
            source.moveUp();
        }
        
        // end the migrated node
        destination.endNode();
    }
    
}
