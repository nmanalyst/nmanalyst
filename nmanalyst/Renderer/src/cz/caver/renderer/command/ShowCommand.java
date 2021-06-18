package cz.caver.renderer.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.SelectionRenderingType;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.TunnelRenderingType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ShowCommand extends AbstractCommand {

    /**
     * Registered types for console.
     */
    public static final Map<String, StructureRenderingType> KNOWN_STRUCTURE_TYPES = new HashMap<>();
    public static final Map<String, SelectionRenderingType> KNOWN_SELECTION_TYPES = new HashMap<>();
    public static final Map<String, TunnelRenderingType> KNOWN_TUNNEL_TYPES = new HashMap<>();
    public static final String ERROR_NO_TYPE = "Incorect vizualisation type.";

    // TODO decouple from command, move to actions or strategies
    static {
        if (KNOWN_STRUCTURE_TYPES.isEmpty()) {
            KNOWN_STRUCTURE_TYPES.put("vdw", StructureRenderingType.STRUCTURE_VDW_AO);
            KNOWN_STRUCTURE_TYPES.put("sticks", StructureRenderingType.STRUCTURE_STICKS_AO);
            KNOWN_STRUCTURE_TYPES.put("bsticks", StructureRenderingType.STRUCTURE_BSTICKS_AO);
            KNOWN_STRUCTURE_TYPES.put("surface", StructureRenderingType.STRUCTURE_SURFACE);
            KNOWN_STRUCTURE_TYPES.put("lines", StructureRenderingType.STRUCTURE_LINES);
            KNOWN_STRUCTURE_TYPES.put("points", StructureRenderingType.STRUCTURE_POINTS);
            KNOWN_STRUCTURE_TYPES.put("nobonds", StructureRenderingType.STRUCTURE_POINTS_NOBONDS);
            KNOWN_STRUCTURE_TYPES.put("dots", StructureRenderingType.STRUCTURE_DOTS);
            KNOWN_STRUCTURE_TYPES.put("atrace", StructureRenderingType.STRUCTURE_ATRACE);
            KNOWN_STRUCTURE_TYPES.put("ribbon", StructureRenderingType.STRUCTURE_ATRACE);
            KNOWN_STRUCTURE_TYPES.put("labels", StructureRenderingType.STRUCTURE_LABELS);
            KNOWN_STRUCTURE_TYPES.put("cartoon", StructureRenderingType.STRUCTURE_CARTOON);
        }

        if (KNOWN_SELECTION_TYPES.isEmpty()) {
            KNOWN_SELECTION_TYPES.put("bsticks", SelectionRenderingType.SELECTION_BSTICKS);
            KNOWN_SELECTION_TYPES.put("dots", SelectionRenderingType.SELECTION_DOTS);
            KNOWN_SELECTION_TYPES.put("labels", SelectionRenderingType.SELECTION_RESIDUE_LABELS);
            KNOWN_SELECTION_TYPES.put("sticks", SelectionRenderingType.SELECTION_STICKS);
            KNOWN_SELECTION_TYPES.put("surface", SelectionRenderingType.SELECTION_SURFACE);
            KNOWN_SELECTION_TYPES.put("vdw", SelectionRenderingType.SELECTION_VDW);
        }

        if (KNOWN_TUNNEL_TYPES.isEmpty()) {
            KNOWN_TUNNEL_TYPES.put("dots", TunnelRenderingType.TUNNEL_DOTS);
            KNOWN_TUNNEL_TYPES.put("centerline", TunnelRenderingType.TUNNEL_CENTERLINE);
            //KNOWN_TUNNEL_TYPES.put("points", TunnelRenderingType.TUNNEL_POINTS);
            KNOWN_TUNNEL_TYPES.put("spheres", TunnelRenderingType.TUNNEL_SPHERES);
            //KNOWN_TUNNEL_TYPES.put("tube", TunnelRenderingType.TUNNEL_SURFACE);
            KNOWN_TUNNEL_TYPES.put("surface", TunnelRenderingType.TUNNEL_DETAILED_SURFACE);
        }
    }
    
    public static String toRenderingNamesString(Set<String> names) {
        List<String> sorted = new ArrayList<>(names);
        Collections.sort(sorted);
        
        StringBuilder sb = new StringBuilder();
        for (String name : sorted) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(name);
        }
        
        return sb.toString();
    }
    
    public ShowCommand() {
        command = "show";
        description = "Enables the visualization style of the structure(s).";
        syntax.choose(false, RE.STRUCTURE_IDENTIFIER, RE.ALL).multiple(true, true, RE.NAME)
                    .build("name: " + toRenderingNamesString(KNOWN_STRUCTURE_TYPES.keySet()))
                .parameter(true, RE.SELECTION).parameter(false, RE.SELECTION_IDENTIFIER).multiple(true, true, RE.NAME)
                    .build("name: " + toRenderingNamesString(KNOWN_SELECTION_TYPES.keySet()))
                .parameter(true, RE.TUNNEL).parameter(true, RE.STRUCTURE_IDENTIFIER).parameter(false, RE.TUNNEL_SET_IDENTIFIER)
                    .parameter(false, RE.TUNNEL_IDENTIFIER).multiple(true, true, RE.NAME)
                    .build("name: " + toRenderingNamesString(KNOWN_TUNNEL_TYPES.keySet()));
        // examples
        addExample("show 1cqw bsticks", "enables balls & sticks visualization for structure 1cqw");
        addExample("show 1cqw sticks, cartoon", "enables sticks and cartoon visualizations for structure 1cqw");
        addExample("show selection Selection1 vdw", "enables space-filling visualization for selection Selection1");
        addExample("show tunnel 1cqw SET#1 tun_cl_001_1 centerline",
                "enables spheres visualization for tunnel tun_cl_001_1 in tunnel set SET#1 in structure 1cqw");
    }

    @Override
    public String getDescripiton() {
        return "enables the visualization style of the structure";
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);
        
        RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
        SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);

        if (params.length > 1) {
            if (params[0].equals(CommandHelper.SELECTION)) {
                // CHANGING THE VISUAL STYLE OF SELECTIONS
                String[] renderingStrategies = params[params.length - 1].split(",");
                Set<SelectionRenderingType> types = ShowCommand.getSelectionRenderingTypes(renderingStrategies);
                if (types.isEmpty()) {
                    error = ShowCommand.ERROR_NO_TYPE;
                    return;
                }

                boolean changeSth = false;
                if (params.length == 2) {
                    // no selection name given
                    for (GlobalSelection selection : selectionController.getSelections()) {
                        for (SelectionRenderingType type : types) {
                            changeSth = true;
                            renderManager.activateSelectionRenderingType(selection, type);
                        }
                    }

                } else {
                    // selection given
                    String selectionName = params[1];
                    GlobalSelection selection = selectionController.getSelection(selectionName);

                    if (selection != null) {
                        for (SelectionRenderingType type : types) {
                            changeSth = true;
                            renderManager.activateSelectionRenderingType(selection, type);
                        }
                    }
                }
                if (!changeSth) {
                    error = CommandHelper.ERROR_NO_SELECTION;
                }
            } else if (params[0].equals(CommandHelper.TUNNEL)) {
                // CHANGING THE VISUAL STYLE OF TUNNEL
                String[] renderingStrategies = params[params.length - 1].split(",");
                Set<TunnelRenderingType> types = ShowCommand.getTunnelRenderingTypes(renderingStrategies);
                if (types.isEmpty()) {
                    error = ShowCommand.ERROR_NO_TYPE;
                    return;
                }

                Structure structure = structureController.getStructure(params[1]);
                if (structure == null) {
                    error = CommandHelper.ERROR_NO_STRUCTURE;
                } else {
                    boolean changeSth = false;
                    if (params.length == 3) {
                        // no tunnel name given
                        for (TunnelResult result : tunnelController.getTunnelResults(structure)) {
                            // color the whole set
                            for (Tunnel tunnel : result.getTunnels()) {
                                for (TunnelRenderingType type : types) {
                                    changeSth = true;
                                    renderManager.activateTunnelRenderingType(tunnel, type);
                                }
                            }
                        }
                    } else {
                        // at least a tunnel set specified
                        for (TunnelResult result : tunnelController.getTunnelResultsByName(structure, params[2])) {
                            if (params.length < 5) {
                                // color the whole set
                                for (Tunnel tunnel : result.getTunnels()) {
                                    for (TunnelRenderingType type : types) {
                                        changeSth = true;
                                        renderManager.activateTunnelRenderingType(tunnel, type);
                                    }
                                }
                            } else {
                                // color single tunnel
                                Tunnel tunnel = result.getTunnelByName(params[3]);
                                if (tunnel != null) {
                                    for (TunnelRenderingType type : types) {
                                        changeSth = true;
                                        renderManager.activateTunnelRenderingType(tunnel, type);
                                    }
                                }
                            }
                        }
                    }
                    if (!changeSth) {
                        error = CommandHelper.ERROR_NO_TUNNEL;
                    }
                }
            } else {
                // CHANGING THE VISUAL STYLE OF STRUCTURES
                Set<Structure> structures = SelectionHelper.selectStructures(params[0]);
                // determine selected strategies
                String[] renderingStrategies = params[1].split(",");
                Set<StructureRenderingType> types = ShowCommand.getRenderingTypes(renderingStrategies);
                if (types.isEmpty()) {
                    error = ShowCommand.ERROR_NO_TYPE;
                    return;
                }
                // apply the changes
                for (Structure structure : structures) {
                    for (StructureRenderingType type : types) {
                        renderManager.activateStructureRenderingType(structure, type);
                    }
                }
            }
        } else {
            // determine relevant strategies
            String[] renderingStrategies = params[0].split(",");
            Set<StructureRenderingType> types = ShowCommand.getRenderingTypes(renderingStrategies);
            if (types.isEmpty()) {
                error = ShowCommand.ERROR_NO_TYPE;
                return;
            }
            for (StructureRenderingType type : types) {
                renderManager.activateStructureRenderingType(type,true);
            }
        }
    }

    /**
     * Parse rendering types.
     *
     * @param idefs
     * @return
     */
    public static Set<StructureRenderingType> getRenderingTypes(String[] idefs) {
        Set<StructureRenderingType> types = new HashSet<>();

        for (String idef : idefs) {
            if (idef.equals(CommandHelper.ALL)) {
                for (StructureRenderingType type : ShowCommand.KNOWN_STRUCTURE_TYPES.values()) {
                    types.add(type);
                }
            } else if (ShowCommand.KNOWN_STRUCTURE_TYPES.containsKey(idef)) {
                types.add(ShowCommand.KNOWN_STRUCTURE_TYPES.get(idef));
            }
        }

        return types;
    }

    /**
     * Parse selection rendering types.
     *
     * @param idefs
     * @return
     */
    public static Set<SelectionRenderingType> getSelectionRenderingTypes(String[] idefs) {
        Set<SelectionRenderingType> types = new HashSet<>();

        for (String idef : idefs) {
            if (idef.equals(CommandHelper.ALL)) {
                for (SelectionRenderingType type : ShowCommand.KNOWN_SELECTION_TYPES.values()) {
                    types.add(type);
                }
            } else if (ShowCommand.KNOWN_SELECTION_TYPES.containsKey(idef)) {
                types.add(ShowCommand.KNOWN_SELECTION_TYPES.get(idef));
            }
        }

        return types;
    }

    /**
     * Parse selection rendering types.
     *
     * @param idefs
     * @return
     */
    public static Set<TunnelRenderingType> getTunnelRenderingTypes(String[] idefs) {
        Set<TunnelRenderingType> types = new HashSet<>();

        for (String idef : idefs) {
            if (idef.equals(CommandHelper.ALL)) {
                for (TunnelRenderingType type : ShowCommand.KNOWN_TUNNEL_TYPES.values()) {
                    types.add(type);
                }
            } else if (ShowCommand.KNOWN_TUNNEL_TYPES.containsKey(idef)) {
                types.add(ShowCommand.KNOWN_TUNNEL_TYPES.get(idef));
            }
        }
        return types;
    }
    
}
