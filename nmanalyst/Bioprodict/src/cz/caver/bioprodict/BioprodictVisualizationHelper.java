package cz.caver.bioprodict;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.bioprodict.utilities.ColorUtils;
import com.caversoft.structure.color.CustomAtomColorController;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.StructureRenderingType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class BioprodictVisualizationHelper {

    private static StructureController structureController;
    private static SelectionController selectionController = null;
    private static CustomAtomColorController customAtomColorController = null;
    private static RenderManager rm;
    private static GlobalSelection selection = null;

    static {
        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        customAtomColorController = Lookup.getDefault().lookup(CustomAtomColorController.class);
        rm = Lookup.getDefault().lookup(RenderManager.class);
    }

    /**
     *
     * @param structure
     * @param positions
     */
    public static List<Residue> colorResidues(Structure structure, List<Position3dm> positions) {
        if (structure == null || positions == null) {
            return null;
        }

        // get min a max values for mapping
        Position3dm minPos = BioprodictHelper.getMinPosition(positions);
        Position3dm maxPos = BioprodictHelper.getMaxPosition(positions);

        // gets the color for each residue
        Map<Atom, Color> atomsColors = new HashMap<>();
        List<Residue> residues = new ArrayList<>();
        for (Position3dm p : positions) {
            float value;

            java.awt.Color iC;

            if (p.getValue() < 0) {
                value = p.getValue() / minPos.getValue();
                iC = ColorUtils.interpolateColor(Color.white, Color.red, value);
            } else {
                value = (p.getValue() - Math.max(minPos.getValue(), 0)) / (maxPos.getValue() - minPos.getValue());
                iC = ColorUtils.interpolateColor(Color.white, Color.green, value);
            }

            Color clr = new Color(iC);

            Residue residue = structure.getResidueBySequenceIdef(Integer.toString(p.getAligmentPosition()));
            residues.add(residue);

            if (residue != null) {
                for (Atom atom : residue.getAtoms()) {
                    atomsColors.put(atom, clr);
                }
            }
        }

        // highlight in visualization window
        BioprodictVisualizationHelper.colorAtoms(structure, atomsColors);

        return residues;
    }

    public static Color getColor(Position3dm p, List<Position3dm> positions) {
        // get min a max values for mapping
        Position3dm minPos = BioprodictHelper.getMinPosition(positions);
        Position3dm maxPos = BioprodictHelper.getMaxPosition(positions);

        float value; // = (p.getValue() - minPos.getValue()) / (maxPos.getValue() - minPos.getValue());

        java.awt.Color iC;

        if (p.getValue() < 0) {
            value = p.getValue() / minPos.getValue();
            iC = ColorUtils.interpolateColor(Color.white, Color.red, value);
        } else {
            value = (p.getValue() - Math.max(minPos.getValue(), 0)) / (maxPos.getValue() - minPos.getValue());
            iC = ColorUtils.interpolateColor(Color.white, Color.green, value);
        }

        Color clr = new Color(iC);

        return clr;
    }

    /**
     *
     * @param structure
     * @param atomsColorsMap
     */
    private static void colorAtoms(Structure structure, Map<Atom, Color> atomsColorsMap) {
        structure.setAtomsColors(atomsColorsMap);
        rm.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_ATOM_COLOR);
    }

    /**
     *
     */
    public static void clearScene() {
        for (Structure structure : structureController.getStructures()) {
            // color the structure
            structure.setAtomsColors(null);

            rm.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_ATOM_COLOR);
        }
    }

    /**
     *
     * @param residues
     */
    public static void selectResidues(List<Residue> residues) {
        if (selection != null) {
            selectionController.removeSelection(selection);
        }

        int selectionId = selectionController.getSelections().size();
        String selectionName = "Bioprodict 3DM";
        selection = new GlobalSelection(selectionId, selectionName);

        for (Residue r : residues) {
            selection.select(r);
        }

        selectionController.addSelection(selectionName, selection);

    }
}
