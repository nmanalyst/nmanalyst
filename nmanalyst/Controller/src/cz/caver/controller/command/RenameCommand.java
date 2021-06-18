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
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RenameCommand extends AbstractCommand {
    
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    private SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    
    public RenameCommand() {
        command = "rename";
        description = "Renames specified object in the scene.";
        syntax.choose(true, RE.STRUCTURE, RE.SELECTION, RE.TUNNEL_SET)
                    .append(true, "old_name", "\\S+|\".+\"").append(true, "new_name", "\\S+|\".+\"").build()
                .parameter(true, RE.TUNNEL).parameter(false, RE.TUNNEL_SET_IDENTIFIER)
                    .append(true, "old_name", "\\S+|\".+\"").append(true, "new_name", "\\S+|\".+\"").build();
        // examples
        addExample("rename structure 1cqw mymol", "renames structure 1cqw to mymol");
        addExample("rename selection Selection1 Sel1", "renames selection Selection1 to Sel1");
        addExample("rename tunnel_set SET#1 mySET", "renames tunnel set SET#1 to mySET");
        addExample("rename tunnel SET#1 tun_cl_001_1 tun_1", "renames tunnel tun_cl_001_1 from tunnel set SET#1 to tun_1");
    }
    
    @Override
    public String getDescripiton() {
        return "renames specified object in the scene";
    }
    
    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);      

        if (params[0].equals(CommandHelper.STRUCTURE)) {
            if (!renameStructure(params[1], params[2])) {
                error = String.format("structure with name '%s' hasn't been found!", params[1]);
            } else {
                output = String.format("sttructure '%s' renamed to '%s'", params[1], params[2]);
            }
        } else if (params[0].equals(CommandHelper.SELECTION)) {
            if (!renameSelection(params[1], params[2])) {
                error = String.format("selection with name '%s' hasn't been found!", params[1]);
            } else {
                output = String.format("selection '%s' renamed to '%s'", params[1], params[2]);
            }
        } else if (params[0].equals(CommandHelper.TUNNEL_SET)) {
            if (!renameTunnelSet(params[1], params[2])) {
                error = String.format("tunnel set with name '%s' hasn't been found!", params[1]);
            } else {
                output = String.format("tunnel set '%s' renamed to '%s'", params[1], params[2]);
            }
        } else if (params[0].equals(CommandHelper.TUNNEL)) {
            String oldName, newName, tunnelSet;
            if (params.length == 4) {
                tunnelSet = params[1];
                oldName = params[2];
                newName = params[3];
            } else {
                tunnelSet = null;
                oldName = params[1];
                newName = params[2];
            }
            if (!renameTunnel(tunnelSet, oldName, newName)) {
                error = String.format("tunnel with name '%s' hasn't been found!", oldName);
            } else {
                output = String.format("tunnel '%s' renamed to '%s'", oldName, newName);
            }
        }
    }
    
    private boolean renameStructure(String oldName, String newName) {
        boolean renamed = false;
        for (Structure structure : structureController.getStructures()) {
            if (structure.getName().equals(oldName)) {
                structure.setName(newName);
                structureController.updateStructure(structure);
                renamed = true;
            }
        }
        return renamed;
    }
    
    private boolean renameSelection(String oldName, String newName) {
        boolean renamed = false;
        for (GlobalSelection selection : selectionController.getSelections()) {
            if (selection.getName().equals(oldName)) {
                selection.setName(newName);
                selectionController.updateSelectionProperties(selection);
                renamed = true;
            }
        }
        return renamed;
    }
    
    private boolean renameTunnelSet(String oldName, String newName) {
        boolean renamed = false;
        for (TunnelResult tr : tunnelController.getTunnelResults()) {
            if (tr.getName().equals(oldName)) {
                tr.setName(newName);
                tunnelController.fireActiveTunnelsChangedEvent(tr, null);
                renamed = true;
            }
        }
        return renamed;
    }
    
    private boolean renameTunnel(String tunnelSet, String oldName, String newName) {
        boolean renamed = false;
        for (TunnelResult tr : tunnelController.getTunnelResults()) {
            if (tunnelSet == null || tr.getName().equals(tunnelSet)) {
                for (Tunnel tunnel : tr.getTunnels()) {
                    if (tunnel.getName().equals(oldName)) {
                        tunnel.setName(newName);
                        tunnelController.fireActiveTunnelsChangedEvent(tr, tunnel);
                        renamed = true;
                    }
                }
            }
        }
        return renamed;
    }

}
