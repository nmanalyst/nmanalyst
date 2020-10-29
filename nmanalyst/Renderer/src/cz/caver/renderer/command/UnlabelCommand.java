package cz.caver.renderer.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.AbstractStructureElement;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import cz.caver.controller.labeling.CustomLabelingController;
import cz.caver.renderer.RenderingRefresher;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class UnlabelCommand extends AbstractCommand {

    private CustomLabelingController labelingController = Lookup.getDefault().lookup(CustomLabelingController.class);

    public UnlabelCommand() {
        command = "unlabel";
        description = "Removes a label for specified atoms/residues.";
        syntax.parameter(true, RE.STRUCTURE_IDENTIFIER).choose(true, RE.ATOM, RE.RESIDUE).parameter(true, RE.IDENTIFIER).build();
        // examples
        addExample("unlabel 1cqw atom 100", "unlabels atom 100 in structure 1cqw");
        addExample("unlabel 2por residue A:10", "unlabels residue 10 in chain A in structure 2por");
    }

    @Override
    public String getDescripiton() {
        return "removes a label for specified atoms/residues";
    }
    
    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);

        // select all relevant structures
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        Structure structure = sc.getStructure(params[0]);

        if (structure == null) {
            setError(CommandHelper.ERROR_NO_STRUCTURE);
            return;
        }
        
        AbstractStructureElement element = null;
        switch (params[1]) {
            case "atom":
                element = structure.findAtom(params[2]);
                break;
            case "residue":
                element = structure.findResidue(params[2]);
                break;
        }

        if (element == null) {
            setError("Element not found");
            return;
        }

        // register new custom label
        labelingController.removeCustomLabel(element);

        // refresh current view            
        RenderingRefresher.requestRefresh();
    }
    
}
