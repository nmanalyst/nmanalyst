package cz.caver.workspace.impl;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class WorkspaceConstants {
    
    public static final int WORKSPACE_VERSION = 0;
    
    public static final String MAP_NODE = "map";
    
    public static final String WORKSPACE_NODE = "workspace";
    public static final String WORKSPACE_VERSION_FIELD = "version";
    
    public static final String TYPES_NODE = "types";
    public static final String OBJECTS_NODE = "objects";
    
    public static final String TYPE_NODE = "type";
    public static final String TYPE_NAME_FIELD = "name";
    public static final String TYPE_TYPE_FIELD = "type";
    public static final String TYPE_KIND_FIELD = "kind";
    public static final String TYPE_SUPERCLASS_FIELD = "superclass";
    public static final String TYPE_INTERFACES_NODE = "interfaces";
    public static final String TYPE_FIELDS_NODE = "fields";
    public static final String TYPE_UUID_FIELD = "uuid";
    public static final String TYPE_VERSION_FIELD = "version";
    
    public static final String FIELD_NODE = "field";
    public static final String FIELD_NAME_FIELD = "name";
    public static final String FIELD_TYPE_FIELD = "type";
    
    public static final String[] WORKSPACE_FIELD_ORDER = { TYPES_NODE, OBJECTS_NODE };
    
    public static final String[] TYPE_FIELD_ORDER = { TYPE_NAME_FIELD, TYPE_TYPE_FIELD, TYPE_KIND_FIELD,
        TYPE_SUPERCLASS_FIELD, TYPE_INTERFACES_NODE, TYPE_FIELDS_NODE, TYPE_UUID_FIELD, TYPE_VERSION_FIELD };
    
    public static final String[] FIELD_FIELD_ORDER = { FIELD_NAME_FIELD, FIELD_TYPE_FIELD };
    
//    public static final TypeRegistration[] REGISTRATIONS_VERSION_0 = {
//        // Controller.SettingsController - 50
///* R */ new TypeRegistration("cz.caver.controller.settings.StoreableSettings",                 "3d8271a0-bd55-4c13-bee6-dee6c17e355a", 0),
//        
//        // Structure.SiteController - 100
//        new TypeRegistration("com.caversoft.structure.Remark",                                 "3a236dfa-6709-4f68-a2f4-73a95e3436ff", 0),
//        new TypeRegistration("com.caversoft.structure.Structure",                              "353cac37-6f6a-46b9-b8d7-f2d7e02b5637", 0),
//        new TypeRegistration("com.caversoft.structure.color.ColorProfile",                     "d732f555-28ea-46d9-8e30-f990c6002d7b", 0),
//        new TypeRegistration("com.caversoft.structure.color.ColorScheme",                      "55e20761-880c-464d-8bbb-14d8a91bbbcf", 0),
//        new TypeRegistration("com.caversoft.structure.color.Material",                         "804950cc-4206-47fa-93ba-e79d2ddd3a27", 0),
//        new TypeRegistration("com.caversoft.structure.primary.Atom",                           "de2b1cd1-e5f0-4f64-9762-cecd64eb5c0e", 0),
//        new TypeRegistration("com.caversoft.structure.primary.Bond",                           "8829b899-d832-4cfb-95b9-cb76ac93169a", 0),
//        new TypeRegistration("com.caversoft.structure.primary.Chain",                          "6701ff27-aae1-41d8-8bd2-c578a61026f5", 0),
//        new TypeRegistration("com.caversoft.structure.primary.Residue",                        "30499bbe-c367-418e-9d76-066f6b783375", 0),
//        new TypeRegistration("com.caversoft.structure.secondary.SecondaryStructure",           "234815ff-8bac-4713-9898-fd6ed8d063f4", 0),
//        new TypeRegistration("com.caversoft.structure.secondary.SecondaryStructureElement",    "69b7dbf6-bc34-4706-b928-38ed7f81b5ed", 0),
//        new TypeRegistration("com.caversoft.structure.site.Site",                              "e2f40997-df6a-4fe7-96af-4f4d3bc3bd47", 0),
///* R */ new TypeRegistration("com.caversoft.structure.site.StorableSiteController",            "9e5e3c77-7cef-4960-9aef-bc6b74380bb7", 0),
//        new TypeRegistration("com.caversoft.structure.tertiary.BufferedAtomPositions",         "2aebc826-1f74-4a59-978c-8f6f5fcfa7de", 0), // BufferedAtomPositionThread???
//        new TypeRegistration("com.caversoft.structure.tertiary.FastAtomPositions",             "3a079282-8d3f-48b8-8715-8932270fd0df", 0),
//        
//        // Loader.LoaderController - 100
//        // Dependencies - com.caversoft.structure.color.ColorProfile, com.caversoft.structure.color.ColorScheme,
//        //         com.caversoft.structure.color.Material
///* R */ new TypeRegistration("com.caversoft.structure.controller.StorableStructure",           "c320df62-cc23-41a6-af38-a2fbe3d1d5d5", 0),
//        
//        // Controller.TunnelController - 150
//        // Dependencies - com.caversoft.structure.Remark, com.caversoft.structure.Structure,
//        //         com.caversoft.structure.color.ColorProfile, com.caversoft.structure.color.ColorScheme,
//        //         com.caversoft.structure.color.Material, com.caversoft.structure.primary.Atom,
//        //         com.caversoft.structure.primary.Bond, com.caversoft.structure.primary.Chain,
//        //         com.caversoft.structure.primary.Residue, com.caversoft.structure.secondary.SecondaryStructure,
//        //         com.caversoft.structure.secondary.SecondaryStructureElement, com.caversoft.structure.site.Site,
//        //         com.caversoft.structure.tertiary.AtomPositions
//        new TypeRegistration("com.caversoft.tunnel.Gate",                                      "55765d7e-7580-452a-beeb-d7c74841ed6e", 0),
//        new TypeRegistration("com.caversoft.tunnel.Tunnel",                                    "5aaf3153-8862-4878-a505-90488307fd0c", 0),
//        new TypeRegistration("com.caversoft.tunnel.TunnelResult",                              "87f0e3ec-3535-4ebb-a9b5-5fc0953bbe9c", 0),
//        new TypeRegistration("com.caversoft.tunnel.TunnelSnapshot",                            "6b5dee39-7d19-479c-980c-d4f34ac2e5d5", 0),
///* R */ new TypeRegistration("com.caversoft.tunnel.controller.StorableTunnels",                "5716ff10-da26-49e6-96cd-b20e88636613", 0),
//        
//        // Controller.SelectionController - 300
//        // Dependencies - com.caversoft.structure.Remark, com.caversoft.structure.Structure,
//        //         com.caversoft.structure.color.ColorProfile, com.caversoft.structure.color.ColorScheme,
//        //         com.caversoft.structure.color.Material, com.caversoft.structure.primary.Atom,
//        //         com.caversoft.structure.primary.Bond, com.caversoft.structure.primary.Chain,
//        //         com.caversoft.structure.primary.Residue, com.caversoft.structure.secondary.SecondaryStructure,
//        //         com.caversoft.structure.secondary.SecondaryStructureElement, com.caversoft.structure.site.Site,
//        //         com.caversoft.structure.tertiary.AtomPositions
//        new TypeRegistration("cz.caver.controller.selection.GlobalSelection",                  "3930763d-9c5c-4838-ba51-04d565b4b33f", 0),
///* R */ new TypeRegistration("cz.caver.controller.selection.StorableSelection",                "77456ebe-3c7a-437a-a6f6-5d4448729108", 0),
//        new TypeRegistration("cz.caver.controller.selection.StructureSelection",               "ab49a00a-a5fa-4d85-b72e-468a6884cbf9", 0),
//        
//        // Renderer.RenderManager - 400
///* R */ new TypeRegistration("cz.caver.renderer.StoreableRendering",                           "034c462d-6905-40d8-a58d-569411ba373e", 0),
//        new TypeRegistration("cz.caver.renderer.StoreableTransformation",                      "91c56969-f37d-4404-86c4-a1979d01d98f", 0),
//        new TypeRegistration("cz.caver.renderer.StoreableTunnels",                             "3ac13b1c-09cb-4aab-9d8f-c81da4197fa2", 0),
//        
//        // GUI.ClipPlaneOldTopComponent - 600
//        // GUI.ClipPlaneTopComponent - 600
///* R */ new TypeRegistration("cz.caver.controller.clipplane.ClipPlane",                        "933fc5f2-efc7-4ee4-9c0d-abd21499e70c", 0),
//        
//        // Renderer.DisplayManager - 700
///* R */ new TypeRegistration("cz.caver.renderer.display.Camera",                               "c6543d78-8191-434e-92f5-27e6c25ad660", 0),
//        
//        // GUI.StatisticsTopComponent - 800
//        // Dependencies - com.caversoft.structure.Remark, com.caversoft.structure.Structure,
//        //         com.caversoft.structure.color.ColorProfile, com.caversoft.structure.color.ColorScheme,
//        //         com.caversoft.structure.color.Material, com.caversoft.structure.primary.Atom,
//        //         com.caversoft.structure.primary.Bond, com.caversoft.structure.primary.Chain,
//        //         com.caversoft.structure.primary.Residue, com.caversoft.structure.secondary.SecondaryStructure,
//        //         com.caversoft.structure.secondary.SecondaryStructureElement, com.caversoft.structure.site.Site,
//        //         com.caversoft.structure.tertiary.AtomPositions, com.caversoft.tunnel.Gate,
//        //         com.caversoft.tunnel.Tunnel, com.caversoft.tunnel.TunnelResult, com.caversoft.tunnel.TunnelSnapshot
///* R */ new TypeRegistration("cz.caver.gui.statistics.StoreablePanel",                         "5c18c2a9-9a27-4659-82a3-b9f428045141", 0),
//        
//    };
    
}
