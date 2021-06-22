package cz.caver.renderer.util;

import com.caversoft.core.vecmath.Box3f;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.renderable.RenderableStructure;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class CenteringUtils {

    private static DisplayManager displayManager = Lookup.getDefault().lookup(DisplayManager.class);
    private static RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    private static StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private static SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);

    /**
     * Centers the scene to the specified selection. Structures in the scene are
     * moved such that the axis-aligned bounding box containing the selection is
     * fully visible.
     * 
     * @param selection 
     */
    public static void center(GlobalSelection selection) {
        centerSelections(Arrays.asList(selection));
    }

    /**
     * Centers the scene to the specified selections. Structures in the scene are
     * moved such that the axis-aligned bounding box containing the selection is
     * fully visible.
     * 
     * @param selections
     */
    public static void centerSelections(Collection<GlobalSelection> selections) {
        List<Atom> atoms = new ArrayList<>();
        for (GlobalSelection gs : selections) {
            for (StructureSelection ss : gs.getStructureSelections().values()) {
                atoms.addAll(ss.getAtoms());
            }
        }
        
        Box3f bb = viewBoundingBox(atoms);
        CenteringUtils.center(bb);
    }

    /**
     * Centers the scene to the specified structure elements. Structures in the
     * scene are moved such that the axis-aligned bounding box containing the
     * selection is fully visible.
     * 
     * @param elements
     */
    public static void centerStructureElements(Collection<StructureElement> elements) {
        if (elements.isEmpty()) {
            return;
        }

        // determine atoms
        List<Atom> atoms = new ArrayList<>();
        for (StructureElement element : elements) {
            if (element instanceof Chain) {
                atoms.addAll(((Chain) element).getAtoms());
            } else if (element instanceof Residue) {
                atoms.addAll(((Residue) element).getAtoms());
            } else if (element instanceof Atom) {
                atoms.add((Atom) element);
            }
        }

        // compute center
        Box3f bb = viewBoundingBox(atoms);
        CenteringUtils.center(bb);
    }
    
    /**
     * Centers the scene to the specified atom. Structures in the scene are moved
     * such that the axis-aligned bounding box containing the selection is fully
     * visible.
     *
     * @param atom
     */
    public static void center(Atom atom) {
        Box3f bb = viewBoundingBox(Collections.singletonList(atom));
        CenteringUtils.center(bb);
    }
    
    /**
     * Centers the scene to the specified structure. Structures in the scene are
     * moved such that the axis-aligned bounding box containing the selection is
     * fully visible.
     *
     * @param structure
     */
    public static void center(Structure structure) {
        Box3f bb = viewBoundingBox(structure.getAtoms());
        CenteringUtils.center(bb);
    }

    /**
     * Centers the scene to the specified structures. Structures in the scene are
     * moved such that the axis-aligned bounding box containing the selection is
     * fully visible.
     *
     * @param structures
     */
    public static void centerStructures(Collection<Structure> structures) {
        List<Atom> atoms = new ArrayList<>();
        for (Structure s : structures) {
            atoms.addAll(s.getAtoms());
        }
        
        Box3f bb = viewBoundingBox(atoms);
        CenteringUtils.center(bb);
    }
    
    /**
     * Centers the whole scene to the specified position. All structures in
     * the scene are translated.
     *
     * @param position
     * @param cameraDistance
     */
    public static void center(Point3f position, float cameraDistance) {
        // translate all structures in the scene as camera only zooms
        Vector3f center = new Vector3f(position);
        for (Structure structure : structureController.getStructures()) {
            RenderableStructure rs = renderManager.getRenderableStructure(structure);
            if (rs != null) {
                rs.setSceneCenter(center);
            }
        }

        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);

        camera.setCenterDistance(cameraDistance);
        camera.computeFromRotationMatrix();

        RenderingRefresher.requestRefresh();
    }
    
    private static void center(Box3f aabb) {
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        
        // scene center
        Point3f center = aabb.getCenter();
        camera.getRotationMatrix().transform(center);
        
        // camera distance
        Vector3f size = aabb.getSize();
        float xDist = (0.6f * size.x) / (float) Math.tan(0.5f * camera.getFovxRadians());
        float yDist = (0.6f * size.y) / (float) Math.tan(0.5f * camera.getFovyRadians());
        float dist = Math.max(xDist, yDist) + 0.5f * size.z; // take into account box z-size
        
        CenteringUtils.center(center, dist);
    }
    
    private static Box3f viewBoundingBox(List<Atom> atoms) {
        Box3f bb = new Box3f();
        
        Point3f pos = new Point3f();
        Map<Structure, Matrix4f> structureMatrices = new HashMap<>();
        
        // init using first atom
        Atom atom = atoms.get(0);
        
        pos.set(atom.getPosition());
        Matrix4f matrix = getStructureViewMatrix(structureMatrices, atom.getStructure());
        matrix.transform(pos);
        
        float r = Chemistry.getElementVDWRadius(atom);
        bb.min.set(pos.x - r, pos.y - r, pos.z - r);
        bb.max.set(pos.x + r, pos.y + r, pos.z + r);
        
        for (int i = 1; i < atoms.size(); i++) {
            atom = atoms.get(i);
            pos.set(atom.getPosition());
            
            matrix = getStructureViewMatrix(structureMatrices, atom.getStructure());
            matrix.transform(pos);
            
            r = Chemistry.getElementVDWRadius(atom);
            if (pos.x - r < bb.min.x) {
                bb.min.x = pos.x - r;
            }
            if (pos.y - r < bb.min.y) {
                bb.min.y = pos.y - r;
            }
            if (pos.z - r < bb.min.z) {
                bb.min.z = pos.z - r;
            }
            if (pos.x + r > bb.max.x) {
                bb.max.x = pos.x + r;
            }
            if (pos.y + r > bb.max.y) {
                bb.max.y = pos.y + r;
            }
            if (pos.z + r > bb.max.z) {
                bb.max.z = pos.z + r;
            }
        }
        
        return bb;
    }
    
    private static Matrix4f getStructureViewMatrix(Map<Structure, Matrix4f> matrices, Structure structure) {
        Matrix4f structureView = matrices.get(structure);
        if (structureView != null) {
            return structureView;
        }

        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);        
        RenderableStructure rs = renderManager.getRenderableStructure(structure);
        
        structureView = new Matrix4f();
        structureView.setIdentity();

        Matrix4f translation = new Matrix4f();
        translation.setIdentity();
        translation.setTranslation(rs.getTranslation());

        Matrix4f centeringTranslation = new Matrix4f();
        centeringTranslation.setIdentity();
        centeringTranslation.setTranslation(rs.getCenteringTranslation());

        Matrix4f rotation = new Matrix4f(rs.getRotation());
        // FIXME rotation matrix is stored transposed in Transformable
        rotation.transpose();

        // compute transformation regardless of scene center translation
        structureView.mul(camera.getRotationMatrix());
        structureView.transpose();
        structureView.mul(translation);
        structureView.mul(rotation);
        structureView.mul(centeringTranslation);
        
        matrices.put(structure, structureView);
        
        return structureView;
    }

}
