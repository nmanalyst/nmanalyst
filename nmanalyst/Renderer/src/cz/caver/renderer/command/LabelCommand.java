package cz.caver.renderer.command;

import com.caversoft.color.Color;
import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.AbstractStructureElement;
import com.caversoft.structure.Structure;
import cz.caver.controller.labeling.CustomLabel;
import cz.caver.controller.labeling.CustomLabelingController;
import cz.caver.controller.labeling.CustomPointLabel;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import java.util.Set;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class LabelCommand extends AbstractCommand {

    private static final String SIZE = "-size";
    private static final String COLOR = "-color";
    
    /**
     * Registered types for console.
     */
    private RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    private CustomLabelingController customLabelingController = Lookup.getDefault().lookup(CustomLabelingController.class);

    public LabelCommand() {
        command = "label";
        description = "Creates a label for specified atoms/residues.";
        syntax.option("size", RE.INTEGER, "font size")
                .option("color", RE.COLOR, "font color")
                .parameter(true, RE.STRUCTURE_IDENTIFIER)
                .choose(true, RE.ATOM, RE.RESIDUE)
                .parameter(true, RE.IDENTIFIER)
                .parameter(true, RE.STRING).build();
        // examples
        addExample("label 1cqw atom 100 \"100\"", "labels atom 100 in 1cqw with text \"100\"");
        addExample("label 2por residue A:10 \"A:10\"", "labels residue 10 in chain A in structure 2por with text \"A:10\"");
        addExample("label -size 20 1cqw atom 100 \"100\"", "labels atom 100 in 1cqw with text \"100\" using 20pt font");
        addExample("label -color [0, 255, 0] 1cqw atom 100 \"100\"", "labels atom 100 in 1cqw with text \"100\" using green color");
    }

    @Override
    public String getDescripiton() {
        return "creates a label for specified atoms/residues";
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);
        
        // parse font parameters
        int opt = params.length - 4;
        int fontSize = 15;
        Color color = Color.RED; // Color.randomBright()
        if (params.length == 8) {
            fontSize = Integer.parseInt(params[1]);
            color = new Color(params[3]);
        }
        if (params.length == 6) {
            switch (params[0]) {
                case SIZE:
                    fontSize = Integer.parseInt(params[1]);
                    break;
                case COLOR:
                    color = new Color(params[1]);
                    break;
            }
        }
        
        // select all relevant structures
        Set<Structure> structures = SelectionHelper.selectStructures(params[opt + 0]);
        Vector3f customPoint = null;
        
        // some structure was selected
        AbstractStructureElement element = null;
        if (!structures.isEmpty()) {
            for (Structure structure : structures) {
                switch (params[opt + 1].toLowerCase()) {
                    case "atom":
                        element = structure.findAtom(params[opt + 2]);
                        break;
                    case "residue":
                        element = structure.findResidue(params[opt + 2]);
                        break;
                }
                break;
            }
        } else { // lets try parsing a custom point
            customPoint = CommandHelper.parsePoint(params[opt + 0]);
        }

        // register new custom label
        String text = params[opt + 3];
        if (element != null) {
            customLabelingController.addCustomLabel(new CustomLabel(element, text, fontSize, color));
        } else if (customPoint != null) {
            customLabelingController.addCustomLabel(new CustomPointLabel(customPoint, text, fontSize, color));
        } else {
            setError("Error adding label, element not found");
        }

        RenderingRefresher.requestRefresh();
    }
    
}
