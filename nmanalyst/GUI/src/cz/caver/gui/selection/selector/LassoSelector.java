package cz.caver.gui.selection.selector;

import com.caversoft.core.math.utilities.MathUtilities;
import com.caversoft.core.vecmath.Edge2D;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import static cz.caver.gui.selection.selector.Selector.renderer;
import static cz.caver.renderer.pick.PickMode.ATOM;
import static cz.caver.renderer.pick.PickMode.CHAIN;
import static cz.caver.renderer.pick.PickMode.RESIDUE;
import cz.caver.renderer.selection.RenderableSelectionLasso;
import cz.caver.renderer.selection.Space;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class LassoSelector extends Selector {

    private RenderableSelectionLasso renderableSelection = null;
    private List<Integer> values = new ArrayList<>();
    //private Map<String, Integer> values = new TreeMap<>();

    public LassoSelector(RenderableSelectionLasso selection) {
        this.renderableSelection = selection;
    }

    @Override
    public void performAction(boolean select) {
        super.performAction(select);

        fillPixelMatrix();

        for (Structure structure : structureController.getStructures()) {
            Rectangle boundingRect = MathUtilities.getBoundingRect(renderableSelection.getData());
            Space rectSpace = RectangleSelector.createRectangularSpace(boundingRect, structure);

            switch (pickManager.getPickMode()) {
                case ATOM:
                    Set<Atom> preSelectedAtoms = getAllAtomsInSpace(structure, rectSpace);

                    selectAllAtomsInLasso(boundingRect, preSelectedAtoms);
                    break;
                case RESIDUE:
                    Set<Residue> preSelectedResidues = getAllResiduesInSpace(structure, rectSpace);

                    selectAllResiduesInLasso(boundingRect, preSelectedResidues);
                    break;
                case CHAIN:
                    Set<Chain> preSelectedChains = getAllChainsInSpace(structure, rectSpace);

                    selectAllChainsInLasso(boundingRect, preSelectedChains);
                    break;
            }
        }
    }

    private void fillPixelMatrix() {
        values.clear();

        Rectangle boundingRect = MathUtilities.getBoundingRect(renderableSelection.getData());

        List<Edge2D> edges = getEdges(renderableSelection.getData());

        for (int r = 0; r <= boundingRect.height; r++) {
            int lineIntersection = 0;

            for (int c = 0; c <= boundingRect.width; c++) {

                Edge2D e = new Edge2D(new Point(boundingRect.x + c - 1, boundingRect.y + r), new Point(boundingRect.x + c, boundingRect.y + r));

                if (intersectAny(e, edges)) {
                    lineIntersection++;
                    values.add(lineIntersection);
                    c++;
                }

                values.add(lineIntersection);
            }
        }

        //testUpdateIntersectionTable(boundingRect.width);        
        //testFillEdgesToPixelMatrix(edges);
        //testPrintPixelMatrix(boundingRect.width);
    }

    private boolean intersectAny(Edge2D e, List<Edge2D> edges) {
        for (Edge2D edge : edges) {
            if (edge.intersect(e)) {
                return true;
            }
        }

        return false;
    }

    private List<Edge2D> getEdges(List<Point> points) {
        List<Edge2D> edges = new ArrayList<>();

        for (int i = 0; i <= points.size(); i++) {
            edges.add(new Edge2D(points.get(i % points.size()), points.get((i + 1) % points.size())));
        }

        return edges;
    }

    private int getIndex(Rectangle rect, Point p) {
        int locX = p.x - rect.x;
        int locY = p.y - rect.y;

        return Math.min(Math.max(0, locY * (rect.width + 1) + locX), values.size() - 1);
    }

    private void selectAllAtomsInLasso(Rectangle rect, Collection<Atom> preSelectedAtoms) {
        Set<Atom> selectedAtoms = new HashSet<>();

        for (Atom a : preSelectedAtoms) {
            Point coord2D = renderer.projectPointToScreen(a.getStructure(), a.getPosition());

            if (values.get(getIndex(rect, coord2D)) % 2 == 1) {
                selectedAtoms.add(a);
            }
        }

        selectElements(selectedAtoms);
    }

    private void selectAllResiduesInLasso(Rectangle rect, Collection<Residue> preSelectedResidue) {
        Set<Residue> selectedResidues = new HashSet<>();

        for (Residue r : preSelectedResidue) {
            boolean addResidue = true;
            for (Atom a : r.getAtoms()) {
                Point coord2D = renderer.projectPointToScreen(a.getStructure(), a.getPosition());

                if (values.get(getIndex(rect, coord2D)) % 2 != 1) {
                    addResidue = false;
                    break;
                }
            }

            if (addResidue) {
                selectedResidues.add(r);
            }
        }

        selectElements(selectedResidues);
    }

    private void selectAllChainsInLasso(Rectangle rect, Collection<Chain> preSelectedChains) {
        Set<Chain> selectedChains = new HashSet<>();

        for (Chain ch : preSelectedChains) {
            boolean addChain = true;
            for (Residue r : ch.getResidues()) {
                for (Atom a : r.getAtoms()) {
                    Point coord2D = renderer.projectPointToScreen(a.getStructure(), a.getPosition());

                    if (values.get(getIndex(rect, coord2D)) % 2 != 1) {
                        addChain = false;
                        break;
                    }
                }

                if (!addChain) {
                    break;
                }
            }

            if (addChain) {
                selectedChains.add(ch);
            }
        }

        selectElements(selectedChains);
    }

    private void testUpdateIntersectionTable(int width) {
        // a transition is valid if there are 2 following same values in a row
        width += 1;

//        int counter = 0;
//        int lastVal = -1;
//        int newVal = 0;
//        //int sameValCounter = 0;
//        for (String key : keys) {
//            Integer val = values.get(key);
//
//            if ((++counter % width) == 0) {
//                lastVal = -1;
//            }
//
//            if (lastVal == -1) {
//                lastVal = val;
//            }
//
//            if (lastVal == val) {
//                //sameValCounter++;
//            } else {
//                if (lastVal + 1 == val) {
//                    values.put(key, newVal);
//                    continue;
//                } else {
//                    newVal = newVal > 0 ? 0 : 1;
//                }
//
//                //sameValCounter=0;
//            }
//
//            lastVal = val;
//        }
    }

    private void testFillEdgesToPixelMatrix(Rectangle rect, List<Edge2D> edges) {
        for (Edge2D e : edges) {
            values.set(getIndex(rect, e.p1), 1);
            values.set(getIndex(rect, e.p2), 1);
        }
    }

    private void testPrintPixelMatrix(int width) {
        width += 1;
        int counter = 0;
        System.out.println("");
        System.out.println("=============================================================");
        for (int i = 0; i < values.size(); i++) {
            System.out.print(values.get(i));

            if ((++counter % width) == 0) {
                System.out.println("");
            }
        }
        System.out.println("\n=============================================================");
    }
}
