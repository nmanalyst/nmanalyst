package cz.caver.gui.selection.selector;

import com.caversoft.core.math.geometry.Plane;
import com.caversoft.structure.Structure;
import cz.caver.renderer.selection.RenderableSelectionRect;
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
public class RectangleSelector extends Selector {

    private RenderableSelectionRect renderableSelection = null;

    public RectangleSelector(RenderableSelectionRect selection) {
        this.renderableSelection = selection;
    }

    @Override
    public void performAction(boolean select) {
        super.performAction(select);

        for (Structure structure : structureController.getStructures()) {
            Space space = createRectangularSpace(renderableSelection.getData(), structure);
            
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

    public static Space createRectangularSpace(Rectangle area, Structure structure) {
        Space space = new Space();

        int x1 = area.x;
        int y1 = area.y;
        int x2 = area.x + area.width;
        int y2 = area.y + area.height;


        List<Point> points = new ArrayList<>();
        points.add(new Point(x1, y1));
        points.add(new Point(x2, y1));
        points.add(new Point(x2, y2));
        points.add(new Point(x1, y2));

        // rays from screen to the scene
        // structure is here because if transformation
        List<SelectionRay> rays = getRays(structure, points);

        // construct planes that constrains the space
        List<Plane> planes = getPlanes(rays);
        space.addPlanes(planes);

        return space;
    }
}
