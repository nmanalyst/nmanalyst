package cz.caver.gui.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.gui.search.RemoveHelper;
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
public class RemoveCommand extends AbstractCommand {

    public RemoveCommand() {
        command = "remove";
        description = "Removes specified atoms or residues from a structure.";
        syntax.choose(true, RE.STRUCTURE_IDENTIFIER, RE.ALL).choose(true, RE.ATOM, RE.RESIDUE)
                    .multiple(true, true, RE.IDENTIFIER_OR_INTERVAL_OR_ALL).build()
                .choose(true, RE.STRUCTURE_IDENTIFIER, RE.ALL).parameter(true, RE.SELECTION)
                    .parameter(true, RE.SELECTION_IDENTIFIER).build();
        // examples
        addExample("remove 1cqw atom 20-30", "removes atoms 20-30 from structure 1cqw");
        addExample("remove 2por residue A:20-30", "removes residues A:20-30 from structure 2por");
        addExample("remove 1cqw selection Selection1", "removes elements in selection Selection1 from structure 1cqw");
    }

    @Override
    public String getDescripiton() {
        return "removes specified atoms from model";
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);

        String structIdef = params[0];

        // select all relevant structures
        Set<Structure> structures = SelectionHelper.selectStructures(structIdef);

        if (structures.isEmpty()) {
            output = "no structure found or wrong identifier!";
        }
        
        Set<StructureElement> elements = new HashSet<>();
        Set<GlobalSelection> selections = null;
        switch (params[1]) {
            case CommandHelper.ATOM:
                List<String> matches = Arrays.asList(CommandHelper.splitList(params[2]));
                for (Structure structure : structures) {
                    elements.addAll(StructureHelper.findAtoms(structure, matches));
                }
                break;
            case CommandHelper.RESIDUE:
                for (Structure structure : structures) {
                    matches = Arrays.asList(CommandHelper.splitList(params[2]));
                    Set<? extends StructureElement> residues = StructureHelper.findResidues(structure, matches);

                    elements.addAll(residues);

                    for (StructureElement residue : residues) {
                        elements.addAll(((Residue) residue).getAllAtoms());
                    }
                }
                break;
            case CommandHelper.SELECTION:
                String[] selectionsNames = CommandHelper.splitList(params[2]);
                selections = SelectionHelper.selectSelectionsByName(selectionsNames);

                for (GlobalSelection sel : selections) {
                    for (Residue residue : sel.getResidues()) {
                        elements.add(residue);
                    }

                    for (Atom atom : sel.getAtoms()) {
                        if (!elements.contains(atom.getResidue())) {
                            elements.add(atom);
                        }
                    }

                }
                break;
        }

        for (Structure structure : structures) {
            RemoveHelper.remove(structure, elements);
        }

        if (selections != null) {
            SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
            for (GlobalSelection sel : selections) {
                // remove selection from the storage
                selectionController.removeSelection(sel);
            }
        }
    }
    
}
