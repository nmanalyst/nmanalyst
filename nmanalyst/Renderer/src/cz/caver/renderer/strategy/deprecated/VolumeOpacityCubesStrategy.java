package cz.caver.renderer.strategy.deprecated;

import com.caversoft.structure.controller.StructureController;
import cz.caver.controller.algorithm.volume.VolumeCell;
import cz.caver.controller.algorithm.volume.VolumeCellFace;
import cz.caver.controller.algorithm.volume.VolumeGrid;
import cz.caver.renderer.glsl.GLSLEmptyProgram;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class VolumeOpacityCubesStrategy extends StructureRenderingStrategy {

    StructureController structureController = Lookup.getDefault().lookup(StructureController.class);

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        VolumeGrid grid = new VolumeGrid(2, 2, 2);
//        Vector3f center = structureController.getFirstActiveStructure().getAtomPositions().getCenter(0);
//        grid.addCell(new VolumeCell(center, new Vector3f(2, 2, 2), 0.3f));
//        grid.addCell(new VolumeCell(new Vector3f(center.x + 2, center.y, center.z), new Vector3f(2, 2, 2), 0.6f));
//        grid.addCell(new VolumeCell(new Vector3f(center.x, center.y + 2, center.z), new Vector3f(2, 2, 2), 0.9f));
//
//        GLSLEmptyProgram.getInstance(gl).use();
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//
//        gl.glDisable(GL2.GL_LIGHTING);
//        gl.glDisable(GL2.GL_CLIP_PLANE0);
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnable(GL2.GL_BLEND);
//        gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE_MINUS_SRC_ALPHA);
//
//        // sort by the distance to camera
//        //Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
//        //squaresManager.sort(renderableStructure, camera);
//
////        float[] modelviewArray = new float[16];
////        gl.glGetFloatv(GL2.GL_MODELVIEW_MATRIX, modelviewArray, 0);
////        Matrix4f viewMatrix = MatrixConverter.fromFloatArray(modelviewArray);
////        viewMatrix.transpose();
////        Matrix4f invViewMatrix = new Matrix4f(viewMatrix);
////        invViewMatrix.invert();
////        
////        Vector3f invXAxis = new Vector3f(1f, 0f, 0f);
////        Vector3f invYAxis = new Vector3f(0f, 1f, 0f);
////        invViewMatrix.transform(invXAxis);
////        invViewMatrix.transform(invYAxis);
//
//        gl.glBegin(GL2.GL_QUADS);
//        for (VolumeCell cell : grid.getCells()) {
//            for (VolumeCellFace face : cell.getFaces()) {
//
//                gl.glColor4f(0.6f, 0.6f, 0.6f, cell.getOpacity());
//                for (int i = 0; i < 4; i++) {
//                    gl.glVertex3f(face.getPoint(i).x, face.getPoint(i).y, face.getPoint(i).z);
//                }
//            }
//        }
//        gl.glEnd();
//
//        gl.glEnable(GL2.GL_LIGHTING);
//        gl.glDisable(GL2.GL_BLEND);
    }
    
}
