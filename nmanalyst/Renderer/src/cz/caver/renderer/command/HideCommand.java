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
import java.util.Set;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class HideCommand extends AbstractCommand {

    public HideCommand() {
        command = "hide";
        description = "Disables the visualization style of the structure(s).";
        syntax.choose(false, RE.STRUCTURE_IDENTIFIER, RE.ALL).multiple(true, true, RE.NAME)
                    .build("name: " + ShowCommand.toRenderingNamesString(ShowCommand.KNOWN_STRUCTURE_TYPES.keySet()))
                .parameter(true, RE.SELECTION).parameter(false, RE.SELECTION_IDENTIFIER).multiple(true, true, RE.NAME)
                    .build("name: " + ShowCommand.toRenderingNamesString(ShowCommand.KNOWN_SELECTION_TYPES.keySet()))
                .parameter(true, RE.TUNNEL).parameter(true, RE.STRUCTURE_IDENTIFIER).parameter(false, RE.TUNNEL_SET_IDENTIFIER)
                    .parameter(false, RE.TUNNEL_IDENTIFIER).multiple(true, true, RE.NAME)
                    .build("name: " + ShowCommand.toRenderingNamesString(ShowCommand.KNOWN_TUNNEL_TYPES.keySet()));
        // examples
        addExample("hide 1cqw bsticks", "disables balls & sticks visualization for structure 1cqw");
        addExample("hide 1cqw sticks, cartoon", "disables sticks and cartoon visualizations for structure 1cqw");
        addExample("hide selection Selection1 vdw", "disables space-filling visualization for selection Selection1");
        addExample("hide tunnel 1cqw SET#1 tun_cl_001_1 spheres",
                "disables spheres visualization for tunnel tun_cl_001_1 in tunnel set SET#1 in structure 1cqw");
    }

    @Override
    public String getDescripiton() {
        return "disables the visualization style of the structure";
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
                            renderManager.deactivateSelectionRenderingType(selection, type);
                        }
                    }
                } else {
                    // selection given
                    String selectionName = params[1];
                    GlobalSelection selection = selectionController.getSelection(selectionName);

                    if (selection != null) {
                        for (SelectionRenderingType type : types) {
                            changeSth = true;
                            renderManager.deactivateSelectionRenderingType(selection, type);
                        }
                    }
                }
                if (!changeSth) {
                    error = CommandHelper.ERROR_NO_SELECTION;
                    return;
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
                    return;
                } else {
                    boolean changeSth = false;
                    if (params.length == 3) {
                        // no tunnel name given
                        for (TunnelResult result : tunnelController.getTunnelResults(structure)) {
                            // color the whole set
                            for (Tunnel tunnel : result.getTunnels()) {
                                for (TunnelRenderingType type : types) {
                                    changeSth = true;
                                    renderManager.deactivateTunnelRenderingType(tunnel, type);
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
                                        renderManager.deactivateTunnelRenderingType(tunnel, type);
                                    }
                                }
                            } else {
                                // color single tunnel
                                Tunnel tunnel = result.getTunnelByName(params[3]);
                                if (tunnel != null) {
                                    for (TunnelRenderingType type : types) {
                                        changeSth = true;
                                        renderManager.deactivateTunnelRenderingType(tunnel, type);
                                    }
                                }
                            }
                        }
                    }
                    if (!changeSth) {
                        error = CommandHelper.ERROR_NO_TUNNEL;
                        return;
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
                        renderManager.deactivateStructureRenderingType(structure, type);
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
                renderManager.deactivateStructureRenderingType(type, true);
            }
        }
    }
    
}
