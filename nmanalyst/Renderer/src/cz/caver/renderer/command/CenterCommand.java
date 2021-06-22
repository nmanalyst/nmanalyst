package cz.caver.renderer.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.StructureHelper;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.renderer.util.CenteringUtils;
import cz.caver.renderer.RenderingRefresher;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CenterCommand extends AbstractCommand {

    public CenterCommand() {
        command = "center";
        description = "Shifts the structure(s) to the origin (center of the scene).";
        syntax.build()
                .parameter(true, RE.STRUCTURE_IDENTIFIER).build()
                .parameter(true, RE.STRUCTURE_IDENTIFIER).parameter(true, RE.ATOM).multiple(true, true, RE.IDENTIFIER_OR_INTERVAL).build()
                .parameter(true, RE.STRUCTURE_IDENTIFIER).parameter(true, RE.RESIDUE).multiple(true, true, RE.IDENTIFIER_OR_INTERVAL).build()
                .parameter(true, RE.SELECTION).parameter(true, RE.SELECTION_IDENTIFIER).build();
        // examples
        addExample("center 1cqw", "centers to structure 1cqw");
        addExample("center 1cqw atom 100-200", "centers to atoms 100-200 in structure 1cqw");
        addExample("center 2por residue A:10-20", "centers to residues 10-20 in chain A in structure 2por");
        addExample("center selection Selection1", "centers to selection Selection1");
    }

    @Override
    public String getDescripiton() {
        return "centers the camera to selected structure (set of structures)";
    }

    @Override
    public void execute() {
        // no params mean center to the whole scene
        if (parameters.isEmpty()) {
            parameters = CommandHelper.ALL;
        }
        
        String[] params = CommandHelper.splitInputLine(parameters);

        if (params[0].equals(CommandHelper.SELECTION)) {
            SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
            GlobalSelection selection = selectionController.getSelection(params[1]);

            if (selection != null) {
                if (!selection.isEmpty()) {
                    CenteringUtils.center(selection);
                } else {
                    setError("Selection is empty");
                    return;
                }
            } else {
                setError(CommandHelper.ERROR_NO_SELECTION);
                return;
            }
        } else {
            // select all relevant structures
            String structureName = params[0];
            Set<Structure> structures = SelectionHelper.selectStructures(structureName);
            if (!structures.isEmpty()) {
                if (params.length == 3) {
                    List<String> matches = Arrays.asList(CommandHelper.splitList(params[2]));
                    StringBuilder err = new StringBuilder();
                    if (!CommandHelper.checkIntervals(matches, err)) {
                        setError(err.toString());
                        return;
                    }
                    // select elements
                    Structure structure = structures.iterator().next();
                    Set<StructureElement> elements = null;
                    switch (params[1]) {
                        case CommandHelper.ATOM:
                            elements = new HashSet<StructureElement>(StructureHelper.findAtoms(structure, matches));
                            break;
                        case CommandHelper.RESIDUE:
                            elements = new HashSet<StructureElement>(StructureHelper.findResidues(structure, matches));
                            break;
                    }
                    if (elements != null && !elements.isEmpty()) {
                        CenteringUtils.centerStructureElements(elements);
                    } else {
                        setError("Element(s) not found");
                        return;
                    }
                } else { // only structure identifier
                    CenteringUtils.centerStructures(structures);
                }
            } else {
                // no structure was specified
                setError(CommandHelper.ERROR_NO_STRUCTURE);
                return;
            }
        }
        
        RenderingRefresher.requestRefresh();
    }
    
}
