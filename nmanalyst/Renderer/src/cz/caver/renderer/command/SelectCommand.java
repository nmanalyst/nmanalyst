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
import cz.caver.renderer.RenderingRefresher;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.openide.util.Lookup;

/**
 * Creates or modifies a selection.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SelectCommand extends AbstractCommand {

    /**
     * Registered types for console.
     */
    private static SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);

    public SelectCommand() {
        command = "select";
        description = "Creates or modifies a selection.";
        syntax.parameter(true, RE.SELECTION_IDENTIFIER).choose(true, RE.ADD, RE.REMOVE).parameter(true, RE.STRUCTURE_IDENTIFIER)
                    .choose(true, RE.ATOM, RE.RESIDUE, RE.CHAIN).multiple(true, true, RE.IDENTIFIER_OR_INTERVAL_OR_ALL).build()
                .parameter(true, RE.SELECTION_IDENTIFIER).choose(true, RE.ACTIVATE, RE.CLEAR).build()
                .parameter(true, RE.SELECTION_IDENTIFIER).choose(true, RE.ADD, RE.REMOVE).parameter(true, RE.SELECTION_IDENTIFIER).build();
        // examples
        addExample("select Selection1 add 1cqw atom 20-30", "adds atoms 20-30 in structure 1cqw to selection Selection1");
        addExample("select Selection1 add 2por chain A, B", "chains A, B in structure 2por to selection Selection1");
        addExample("select Selection1 clear", "removes all elements from selection Selection1");
        addExample("select Selection1 add Selection2", "adds all elements from selection Selection2 to selection Selection1");
    }

    @Override
    public String getDescripiton() {
        return "creates or modifies a selection";
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);
        String selectionName = params[0];

        // according to the action
        GlobalSelection selection = null;
        switch (params[1]) {
            case CommandHelper.ADD:
            case CommandHelper.REMOVE:
                if (params.length == 5) {
                    // check intervals in identifier list
                    List<String> matches = Arrays.asList(CommandHelper.splitList(params[4]));
                    StringBuilder err = new StringBuilder();
                    if (!CommandHelper.checkIntervals(matches, err)) {
                        setError(err.toString());
                        return;
                    }
                    // adding or removing structure element
                    // select all relevant structures
                    Structure structure = SelectionHelper.selectStructure(params[2]);
                    Set<? extends StructureElement> elements;
                    switch (params[3]) {
                        case CommandHelper.ATOM:
                            // find atoms
                            elements = StructureHelper.findAtoms(structure, matches);
                            break;
                        case CommandHelper.RESIDUE:
                            // find residues
                            elements = StructureHelper.findResidues(structure, matches);
                            break;
                        default:
                            // find chains
                            elements = StructureHelper.findChains(structure, matches);
                            break;
                    }
                    if (elements.isEmpty()) {
                        setError("Element(s) not found");
                        return;
                    }
                    // select or deselect elements
                    if (params[1].equals(CommandHelper.ADD)) {
                        selection = selectionController.getSelection(selectionName);
                        if (selection == null) {
                            selection = selectionController.addSelection(selectionName);
                        }
                        selection.select(elements);
                    } else {
                        selection = selectionController.getSelection(selectionName);
                        if (selection == null) {
                            setError(CommandHelper.ERROR_NO_SELECTION);
                            return;
                        }
                        selection.deselect(elements);
                    }
                } else {
                    // adding a selection
                    selection = selectionController.getSelection(selectionName);
                    if (selection == null) {
                        selection = selectionController.addSelection(selectionName);
                    }
                    // find other selection
                    GlobalSelection other = selectionController.getSelection(params[2]);
                    if (other == null) {
                        setError("Selection " + params[2] + " not found");
                        return;
                    }
                    if (CommandHelper.ADD.equals(params[1])) {
                        selection.select(other.getSelectedElements());
                    } else { /* CommandHelper.REMOVE */
                        selection.deselect(other.getSelectedElements());
                    }
                }
                break;
            case CommandHelper.CLEAR:
                selection = selectionController.getSelection(selectionName);
                if (selection != null) {
                    selection.clear();
                } else {
                    setError(CommandHelper.ERROR_NO_SELECTION);
                    return;
                }
                break;
            case CommandHelper.ACTIVATE:
                selection = selectionController.getSelection(selectionName);
                if (selection != null) {
                    selectionController.activateSelection(selection);
                } else {
                    setError(CommandHelper.ERROR_NO_SELECTION);
                    return;
                }
                break;
        }

        if (selection != null) {
            selectionController.updateSelection(selection);
        }
        
        RenderingRefresher.requestRefresh();
    }

}
