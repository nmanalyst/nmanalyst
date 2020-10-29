package cz.caver.gui.selection.selector;

import com.caversoft.core.math.geometry.Plane;
import com.caversoft.structure.Structure;
import cz.caver.renderer.selection.RenderableSelectionCircle;
import cz.caver.renderer.selection.SelectionRay;
import cz.caver.renderer.selection.Space;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CircleSelector extends Selector {

    private RenderableSelectionCircle renderableSelection = null;

    public CircleSelector(RenderableSelectionCircle selection) {    
        this.renderableSelection = selection;
    }

    @Override
    public void performAction(boolean select) {
        super.performAction(select);

        for (Structure structure : structureController.getStructures()) {
            Space space = createSpace(renderableSelection.getData(), structure);
            
            switch (pickManager.getPickMode()) {
                case ATOM:
                    selectAllAtomsInSpace(structure, space);
                    break;
                case RESIDUE:
                    selectAllResiduesInSpace(structure, space);
                    break;
                case CHAIN:
                    selectAllChainsInSpace(structure, space);
            }
        }
    }

    private Space createSpace(Rectangle rect, Structure structure) {
        Space space = new Space();

        List<Point> points = new ArrayList<>();
        for (double i = 0; i < 2 * Math.PI; i += Math.PI / 8) {
            Point p = new Point((int) ((Math.cos(i) * rect.width * 0.5f) + rect.x + rect.width * 0.5f), (int) ((Math.sin(i) * rect.height * 0.5f) + rect.y + rect.height * 0.5f));
            points.add(p);
        }

        // rays from screen to the scene
        List<SelectionRay> rays = getRays(structure, points);

        // construct planes that constrains the space
        List<Plane> planes = getPlanes(rays);
        space.addPlanes(planes);
        return space;
    }   
}
