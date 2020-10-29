package cz.caver.gui.selection.selector;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.math.geometry.Plane;
import com.caversoft.core.math.geometry.utilities.Ray;
import com.caversoft.core.math.geometry.utilities.VectorUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.gui.selection.SelectionTopComponent;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.pick.PickManager;
import cz.caver.renderer.pick.PickMode;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.selection.SelectionRay;
import cz.caver.renderer.selection.Space;
import java.awt.Point;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Selector {

    protected boolean inclusive = true;
    protected boolean additive = true;
    protected PickManager pickManager = Lookup.getDefault().lookup(PickManager.class);
    protected StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    protected SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    private static DisplayManager displayManager = Lookup.getDefault().lookup(DisplayManager.class);
    protected boolean select = true;
    protected static RenderManager renderer = Lookup.getDefault().lookup(RenderManager.class);
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);

    public void performAction(boolean select) {
        inclusive = (Boolean) configuration.getParameter(SelectionTopComponent.INCLUSIVE_MODE);
        additive = (Boolean) configuration.getParameter(SelectionTopComponent.ADDITIVE_MODE);
        this.select = select;
    }

    protected static List<SelectionRay> getRays(Structure structure, List<Point> screenPoints) {
        int width = displayManager.getGLPanel(DisplayType.DEFAULT).getWidth();
        int height = displayManager.getGLPanel(DisplayType.DEFAULT).getHeight();
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);

        Matrix4f transformation = (Matrix4f) renderer.getRenderableStructure(structure).getTransformation().clone();
        transformation.invert();
        transformation.transpose();

        List<SelectionRay> rays = new ArrayList<>();

        for (Point p : screenPoints) {
            Ray cameraRay = camera.computeRay(p.x, p.y, width, height);
            SelectionRay ray = new SelectionRay(cameraRay.getOrigin(), cameraRay.getDirection());
            ray.transform(transformation);
            rays.add(ray);
        }

        return rays;
    }
    
    protected static List<Vector3f> getMovedPoints(List<SelectionRay> rays) {
        List<Vector3f> movedPoints = new ArrayList<>();

        for (SelectionRay ray : rays) {
            Vector3f p = new Vector3f(ray.getOrigin());
            p.add(ray.getDirection());
            movedPoints.add(p);
        }

        return movedPoints;
    }

    protected static List<Plane> getPlanes(List<SelectionRay> rays) {
        if (rays == null || rays.isEmpty()) {
            return null;
        }

        // points slightly moved from the camera
        List<Vector3f> movedPoints = getMovedPoints(rays);
        movedPoints.add(movedPoints.get(0));

        List<SelectionRay> tmpRays = new ArrayList<>(rays);
        tmpRays.add(tmpRays.get(0));

        List<Plane> planes = new ArrayList<>();

        for (int i = 1; i < movedPoints.size(); i++) {
            Vector3f direction = VectorUtilities.getDirection(movedPoints.get(i - 1), movedPoints.get(i));
            Vector3f normal = VectorUtilities.computeNormal(tmpRays.get(i - 1).getOrigin(), tmpRays.get(i).getDirection(), direction);

            Plane plane = new Plane(tmpRays.get(i - 1).getOrigin(), normal);
            planes.add(plane);
        }

        return planes;
    }

    private String getSelectionName() {
        String selectionName = "Selection" + selectionController.getSelectionIdCounter();
//        String selectionName = selectionBaseName;
//
//        int counter = 2;
//        while (selectionController.getSelection(selectionName) != null) {
//            selectionName = String.format("%s%d", selectionBaseName, counter++);
//        }

        return selectionName;
    }

    protected void selectElements(Set<? extends StructureElement> elements) {
        Set<GlobalSelection> selections = new HashSet<>(selectionController.getActiveSelections());
        if (selections.isEmpty()) {
            String selectionName = getSelectionName();
            selectionController.addSelection(selectionName);
            GlobalSelection selection = selectionController.getSelection(selectionName);
            selections.add(selection);
        }

        if (this.select) {
            if (additive) {
                for (GlobalSelection selection : selections) {
                    selection.select(elements);
                }
            } else {
                for (GlobalSelection selection : selections) {
                    selection.deselect(elements);
                }
            }
        } else {
            for (GlobalSelection selection : selections) {
                selection.deselect(elements);
            }
        }

        for (GlobalSelection selection : selections) {
            selectionController.updateSelection(selection);
        }
    }

    protected Set<Atom> getAllAtomsInSpace(Structure structure, Space space) {
        Set<Atom> selectedAtoms = new HashSet<>();

        RenderableStructure rs = renderer.getRenderableStructure(structure);
        if (!rs.isVisible()) {
            return selectedAtoms;
        }

        for (Atom atom : structure.getAllAtoms()) {
            if (space.containsSphereInclusive(atom.getPosition(), Chemistry.getElementVDWRadius(atom))) {
                selectedAtoms.add(atom);
            }
        }

        return selectedAtoms;
    }

    protected void selectAllAtomsInSpace(Structure structure, Space space) {
        Set<Atom> selectedAtoms = getAllAtomsInSpace(structure, space);

        selectElements(selectedAtoms);

        RenderingRefresher.requestRefresh();
    }

    protected Set<Residue> getAllResiduesInSpace(Structure structure, Space space) {
         Set<Residue> selectedResidues = new HashSet<>();

        RenderableStructure rs = renderer.getRenderableStructure(structure);
        if (!rs.isVisible()) {
            return selectedResidues;
        }

        for (Residue residue : structure.getResidues()) {
            boolean containsAll = true;
            for (Atom atom : residue.getAllAtoms()) {
                if (!space.containsSphereInclusive(atom.getPosition(), Chemistry.getElementVDWRadius(atom))) {
                    containsAll = false;
                    break;
                }
            }

            if (containsAll) {
                selectedResidues.add(residue);
            }
        }
        
        return selectedResidues;
    }
    
    protected void selectAllResiduesInSpace(Structure structure, Space space) {
        Set<Residue> selectedResidues = getAllResiduesInSpace(structure, space);

        selectElements(selectedResidues);

        RenderingRefresher.requestRefresh();
    }

    protected Set<Chain> getAllChainsInSpace(Structure structure, Space space) {
        Set<Chain> selectedChains = new HashSet<>();

        RenderableStructure rs = renderer.getRenderableStructure(structure);
        if (!rs.isVisible()) {
            return selectedChains;
        }

        for (Chain chain : structure.getChains()) {

            boolean containsAll = true;

            for (Residue residue : chain.getResidues()) {
                for (Atom atom : residue.getAllAtoms()) {
                    if (!space.containsSphereInclusive(atom.getPosition(), Chemistry.getElementVDWRadius(atom))) {
                        containsAll = false;
                        break;
                    }
                }

                if (containsAll) {
                    break;
                }
            }

            if (containsAll) {
                selectedChains.add(chain);
            }
        }
        
        return selectedChains;
    }
    
    protected void selectAllChainsInSpace(Structure structure, Space space) {
        Set<Chain> selectedChains = getAllChainsInSpace(structure, space);

        selectElements(selectedChains);

        RenderingRefresher.requestRefresh();

    }
}
