package cz.caver.controller.command;

import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.controller.selection.SelectionHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DeleteCommand extends AbstractCommand {

    private SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    
    public DeleteCommand() {
        command = "delete";
        description = "Deletes the specified object.";
        syntax.choose(true, RE.STRUCTURE_IDENTIFIER, RE.ALL).build()
                .parameter(true, RE.TUNNEL).parameter(true, RE.STRUCTURE_IDENTIFIER).choose(true, RE.TUNNEL_SET_IDENTIFIER, RE.ALL)
                    .parameter(false, RE.TUNNEL_IDENTIFIER).build()
                .parameter(true, RE.SELECTION).parameter(true, RE.SELECTION_IDENTIFIER).build();
        // examples
        addExample("delete 1cqw", "deletes structure 1cqw");
        addExample("delete tunnel 1cqw SET#1", "deletes all tunnels in tunnel set SET#1 in structure 1cqw");
        addExample("delete tunnel 1cqw SET#1 tun_cl_001_1", "deletes tunnel tun_cl_001_1 in tunnel set SET#1 in structure 1cqw");
        addExample("delete selection Selection1", "deletes selection Selection1");
    }

    @Override
    public String getDescripiton() {
        return "deletes specified object";
    }

    @Override
    protected boolean hasValidParameters() {
        String[] params = CommandHelper.splitInputLine(parameters);
        
        if (params[0].equals(CommandHelper.SELECTION)) {
            // validate selection name
            GlobalSelection selection = selectionController.getSelection(params[1]);
            if (selection == null) {
                setError(CommandHelper.ERROR_NO_SELECTION);
                return false;
            }
        } else if (params[0].equals(CommandHelper.TUNNEL)) {
            // validate structure name
            Structure structure = structureController.getStructure(params[1]);
            if (structure == null) {
                setError(CommandHelper.ERROR_NO_STRUCTURE);
                return false;
            }
            // validate tunnel set
            if (!params[2].equals(CommandHelper.ALL)) {
                List<TunnelResult> tunnelResults = tunnelController.getTunnelResultsByName(structure, params[2]);
                if (tunnelResults == null) {
                    setError(CommandHelper.ERROR_NO_TUNNEL_SET);
                    return false;
                }
                // validate tunnel
                if (params.length == 4) {
                    for (TunnelResult tr : tunnelResults) {
                        if (tr.getTunnelByName(params[3]) != null) {
                            return true;
                        }
                    }
                    setError(CommandHelper.ERROR_NO_TUNNEL);
                    return false;
                }
            }
        } else { /* first == structure name or all */
            // validate structure name
            if (!params[0].equals(CommandHelper.ALL)) {
                if (structureController.getStructure(params[0]) == null) {
                    setError(CommandHelper.ERROR_NO_STRUCTURE);
                    return false;
                }
            }
        }
        
        return true;
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);
        
        if (params[0].equals(CommandHelper.SELECTION)) {
            GlobalSelection selection = selectionController.getSelection(params[1]);
            if (selection != null) {
                selectionController.removeSelection(selection);
            }
        } else if (params[0].equals(CommandHelper.TUNNEL)) {
            Structure structure = structureController.getStructure(params[1]);
            // removing tunnels
            List<TunnelResult> results;
            if (!params[2].equals(CommandHelper.ALL)) {
                results = tunnelController.getTunnelResultsByName(structure, params[2]);
            } else {
                results = tunnelController.getTunnelResults(structure);
            }
            if (params.length == 4) {
                // remove from all tunnel results
                for (TunnelResult result : results) {
                    Tunnel tunnel = result.getTunnelByName(params[3]);
                    tunnelController.removeTunnel(tunnel);
                }
            } else {
                // remove specified tunnel results
                List<TunnelResult> removed = new ArrayList<>(results); // results is changed by removeTunnelResult
                for (TunnelResult result : removed) {
                    tunnelController.removeTunnelResult(structure, result);
                }
            }
        } else {
            // select all relevant structures - including "all"
            Set<Structure> structures = SelectionHelper.selectStructures(params[0]);
            if (params.length <= 1) {
                // removing structures
                for (Structure structure : structures) {
                    structureController.removeStructure(structure);
                }
            }
        }
    }
    
}
