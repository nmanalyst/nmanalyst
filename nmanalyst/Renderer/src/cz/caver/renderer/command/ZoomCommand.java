package cz.caver.renderer.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.renderer.util.CenteringUtils;
import cz.caver.renderer.RenderingRefresher;
import java.util.Arrays;
import java.util.HashSet;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ZoomCommand extends AbstractCommand {

    public ZoomCommand() {
        command = "zoom";
        description = "Zooms the camera to the selected element of the structure.";
        syntax.parameter(true, RE.STRUCTURE_IDENTIFIER).choose(true, RE.ATOM, RE.RESIDUE, RE.CHAIN).parameter(true, RE.IDENTIFIER).build();
        // examples
        addExample("zoom 1cqw atom 10", "zooms to atom 10 in structure 1cqw");
        addExample("zoom 1cqw residue 20", "zooms to residue 20 in structure 1cqw");
        addExample("zoom 2por chain B", "zooms to chain B in structure 2por");
    }

    @Override
    public String getDescripiton() {
        return "zooms the camera to selected element of the structure";
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);

        // select all relevant structures
        String structIdef = params[0];
        String elementType = params[1];
        String identifier = params[2];

        Structure structure = SelectionHelper.selectStructure(structIdef);

        // determine the type of selected element
        switch (elementType) {
            case CommandHelper.ATOM:
                Atom atom = structure.findAtom(identifier);
                if (atom != null) {
                    CenteringUtils.centerStructureElements(new HashSet<StructureElement>(Arrays.asList(atom)));
                } else {
                    setError("Atom " + identifier + " not found");
                }
                break;
            case CommandHelper.RESIDUE:
                Residue residue = structure.findResidue(identifier);
                if (residue != null) {
                    CenteringUtils.centerStructureElements(new HashSet<StructureElement>(Arrays.asList(residue)));
                } else {
                    setError("Residue " + identifier + " not found");
                }
                break;
            case CommandHelper.CHAIN:
                Chain chain = structure.getChain(identifier);
                if (chain != null) {
                    CenteringUtils.centerStructureElements(new HashSet<StructureElement>(Arrays.asList(chain)));
                } else {
                    setError("Chain " + identifier + " not found");
                }
                break;
        }

        RenderingRefresher.requestRefresh();
    }

}
