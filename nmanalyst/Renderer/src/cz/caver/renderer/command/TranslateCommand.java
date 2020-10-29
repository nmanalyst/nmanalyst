package cz.caver.renderer.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.structure.Structure;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.renderable.RenderableStructure;
import java.util.Set;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * TODO syntax, help, etc.
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class TranslateCommand extends AbstractCommand {

    /**
     * Command name.
     */
    private final String CMD = "translate";
    /**
     * Error returned when no PDB file was specified
     */
    private final String ERR_NO_PARAM = "No translation vector specified";
    /**
     * Registered types for console.
     */
    private RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);

    public TranslateCommand() {
        super.setCommandName(CMD);
    }

    @Override
    public boolean isValid() {
        if (parameters.trim().isEmpty()) {
            setError(ERR_NO_PARAM);
            return false;
        }
        setError("");
        return true;
    }

    @Override
    public String getDescripiton() {
        return "translates structure(s) to selected point in the scene";
    }

    @Override
    public String getHelp() {
        return " Translate structure (set of structures) to selected point in the scene.\n"
                + " Usage: " + getCommandName() + " [<empty>|<structure_name>,...,<structure_name>|all] x=..,y=..,z=..\n"
                + " Example: \n"
                + " \t" + getCommandName() + "\n"
                + " \t" + getCommandName() + " 1cqw 1cqz";
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);

        // select all relevant structures
        String structIdef = CommandHelper.ALL;

        if (params.length > 1) {
            structIdef = params[0];
        }

        Set<Structure> structures = SelectionHelper.selectStructures(structIdef);

        // obtains the centerpoint
        Vector3f translation = CommandHelper.parsePoint(params[params.length - 1]);

        if (translation == null) {
            output = "Cannot parse the translation point!";
        }

        for (Structure struct : structures) {
            RenderableStructure rs = renderManager.getRenderableStructure(struct);

            //Vector3f translation = new Vector3f();
//                
//                translation.x = center.x - rs.getTranslation().x;
//                translation.y = center.y - rs.getTranslation().y;
//                translation.z = center.z - rs.getTranslation().z;

//                translation.x = rs.getTranslation().x - center.x;
//                translation.y = rs.getTranslation().y - center.y;
//                translation.z = rs.getTranslation().z - center.z;

            renderManager.setRenderableStructureTransformation(struct, rs.getRotation(), translation);
        }

        // set the camera and refresh current view            
        RenderingRefresher.requestRefresh();
    }

    /**
     * Computes 3D center point for given structures.
     *
     * @param structures
     * @return
     */
    private Vector3f getCenterForStructures(Set<Structure> structures) {
        Vector3f center = new Vector3f();

        if (structures.isEmpty()) {
            return center;
        }

        for (Structure structure : structures) {
            //Vector3f sc = structure.getAtomPositions().getCenter(0); // TODO: extend to dynamics!

            RenderableStructure rs = renderManager.getRenderableStructure(structure);

            if (rs != null) {
                center.add(rs.getTranslation());
            }

            //center.add(sc);            
        }

        center.x /= structures.size();
        center.y /= structures.size();
        center.z /= structures.size();

        return center;
    }

}
