package cz.caver.gui.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.controller.StructureController;
import cz.caver.controller.selection.SelectionHelper;
import java.util.Set;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class RenumberCommand extends AbstractCommand {

    private static final String FROM = "-from";
    private static final String STEP = "-step";

    /**
     * Registered types for console.
     */
    public RenumberCommand() {
        command = "renumber";
        description = "Renumbers the element identifiers inside the structure(s)";
        syntax.option("from", RE.INTEGER, "starting index (default 1)")
                .option("step", RE.INTEGER, "step size (default 1)")
                .choose(true, RE.STRUCTURE_IDENTIFIER, RE.ALL)
                .choose(true, RE.ATOMS, RE.RESIDUES).build();
        // examples
        addExample("renumber 1cqw atoms", "renumbers atoms in structure 1cqw to sequence 1, 2, 3, ..., N where N is number of atoms");
        addExample("renumber -from 10 2por residues", "renumbers residues in structure 2por to sequence 1, 2, 3, ..., N where N is number of atoms");
        addExample("renumber -from 2 -step 2 1cqw atoms", "renumbers atoms in structure 1cqw to sequence 2, 4, 6, ..., 2N where N is number of atoms");
    }

    @Override
    public String getDescripiton() {
        return "renumbers identifiers inside the structure(s)";
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);

        // parse indexes for renumbering
        int from = 1;
        int step = 1;
        int opt = params.length - 2;
        if (params.length == 6) {
            from = Integer.parseInt(params[1]);
            step = Integer.parseInt(params[3]);
        } else if (params.length == 4) {
            switch (params[0]) {
                case FROM:
                    from = Integer.parseInt(params[1]);
                    break;
                case STEP:
                    step = Integer.parseInt(params[1]);
                    break;
            }
        }
        
        // select all relevant structures
        Set<Structure> structures = SelectionHelper.selectStructures(params[opt + 0]);

        // apply the changes
        for (Structure structure : structures) {
            switch (params[opt + 1]) {
                case CommandHelper.ATOMS:
                    StructureHelper.renumberAtoms(structure, from, step);
                    break;
                case CommandHelper.RESIDUES:
                    StructureHelper.renumberResidues(structure, from, step);
                    break;
            }
            StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
            structureController.updateStructure(structure);
        }
    }

}
