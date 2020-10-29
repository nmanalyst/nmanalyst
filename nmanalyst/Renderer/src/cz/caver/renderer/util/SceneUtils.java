package cz.caver.renderer.util;

import com.caversoft.core.vecmath.Box3f;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.renderable.RenderableStructure;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Utility methods for computing atom positions and related objects in scene
 * space. In scene space structures are rotated and translated but scene
 * centering (part of view transformation) is not applied yet.
 * 
 * @author <a href="author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SceneUtils {
    
    private static RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    
    /**
     * Computes positions of atoms in scene space. Current snapshot(s) is/are
     * used in case of MD(s).
     * 
     * @param atoms atoms
     * @return atom positions in scene space
     */
    public static List<Point3f> scenePositions(List<Atom> atoms) {
        return scenePositions(atoms, null);
    }
    
    /**
     * Computes positions of atoms in scene space. Specified snapshot is used in
     * case of MD(s).
     * 
     * @param atoms atoms
     * @param snapshot snapshot
     * @return atom positions in scene space
     */
    public static List<Point3f> scenePositions(List<Atom> atoms, int snapshot) {
        return scenePositions(atoms, (Integer) snapshot);
    }
    
    private static List<Point3f> scenePositions(List<Atom> atoms, Integer snapshot) {
        Map<Structure, Matrix4f> structureMatrices = new HashMap<>();
        
        // init using first atom
        Atom atom = atoms.get(0);
        Point3f pos = new Point3f(
                (snapshot != null) ? atom.getPosition(snapshot) : atom.getPosition());
        
        Matrix4f matrix = getStructureSceneMatrix(structureMatrices, atom.getStructure());
        matrix.transform(pos);
        
        List<Point3f> positions = new ArrayList<>(atoms.size());
        positions.add(pos);
        
        for (int i = 1; i < atoms.size(); i++) {
            atom = atoms.get(i);
            pos = new Point3f(
                    (snapshot != null) ? atom.getPosition(snapshot) : atom.getPosition());
            
            matrix = getStructureSceneMatrix(structureMatrices, atom.getStructure());
            matrix.transform(pos);
            
            positions.add(pos);
        }
        
        return positions;
    }
    
    private static Matrix4f getStructureSceneMatrix(Map<Structure, Matrix4f> matrices, Structure structure) {
        Matrix4f matrix = matrices.get(structure);
        if (matrix != null) {
            return matrix;
        }
        
        RenderableStructure rs = renderManager.getRenderableStructure(structure);
        
        Matrix4f translation = new Matrix4f();
        translation.setIdentity();
        translation.setTranslation(rs.getTranslation());

        Matrix4f centeringTranslation = new Matrix4f();
        centeringTranslation.setIdentity();
        centeringTranslation.setTranslation(rs.getCenteringTranslation());

        Matrix4f rotation = new Matrix4f(rs.getRotation());
        // FIXME rotation matrix is stored transposed in renderable structure
        rotation.transpose();
        
        // ignore scene center, see Transformable#updateTransformation()
        matrix = new Matrix4f(translation);
        matrix.mul(rotation);
        matrix.mul(centeringTranslation);
        
        matrices.put(structure, matrix);
        
        return matrix;
    }
    
    /**
     * Computes axis-aligned bounding box of atoms at specified positions.
     * 
     * @param atoms atoms
     * @param positions atom positions
     * @return axis-aligned bounding box
     */
    public static Box3f sceneBoundingBox(List<Atom> atoms, List<? extends Tuple3f> positions) {
        Box3f bb = new Box3f();
        
        // init using first atom
        Atom atom = atoms.get(0);
        Tuple3f pos = positions.get(0);
        
        float r = Chemistry.getElementVDWRadius(atom);
        bb.min.set(pos.x - r, pos.y - r, pos.z - r);
        bb.max.set(pos.x + r, pos.y + r, pos.z + r);
        
        for (int i = 1; i < atoms.size(); i++) {
            atom = atoms.get(i);
            pos = positions.get(i);
            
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
    
    /**
     * Applies the translation to renderable structures according to the options
     * specified.
     *
     * @param translation representation of the translation
     * @param visible if {@code true} consider visible structures only
     * @param active if {@code true} consider active structures only
     * @param unlocked if {@code true} consider unlocked structures only
     */
    public static void translateStructures(Vector3f translation, boolean visible, boolean active, boolean unlocked) {
        renderManager.getRenderableStructures().stream()
                .filter(rs -> !visible || rs.isVisible())
                .filter(rs -> !active || rs.isActive())
                .filter(rs -> !unlocked || !rs.isLocked())
                .forEach(rs -> {
                    if (active) {
                        // apply translation to structure directly
                        Vector3f t = rs.getTranslation();
                        t.add(translation);
                        rs.setTranslation(t);
                    } else {
                        // FIXME implement in release3 as Camera movement
                        Vector3f sc = rs.getSceneCenter();
                        sc.sub(translation);
                        rs.setSceneCenter(sc);
                    }
                });
    }
    
}
