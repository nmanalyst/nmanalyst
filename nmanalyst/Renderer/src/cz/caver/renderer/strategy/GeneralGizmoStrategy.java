package cz.caver.renderer.strategy;

import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.controller.gizmo.Gizmo;
import cz.caver.controller.gizmo.GizmoController;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.buffer.GizmoBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLUniformManager;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.caver.renderer.util.GLUtils;
import java.io.IOException;
import java.util.Set;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * TODO comment
 * TODO extract common code to AbstractGizmoStrategy
 */
public class GeneralGizmoStrategy extends StructureRenderingStrategy {

    private int arrowSegments;
    private GizmoController gizmoController;

    public GeneralGizmoStrategy(int arrowSegments) {
        this.arrowSegments = arrowSegments;
        gizmoController = Lookup.getDefault().lookup(GizmoController.class);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new GizmoBuffer(arrowSegments);
        geomBuffer.generateGLBuffers(gl);
    }
    
    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        return Effect.newEffectFromGLFX(gl, "/resources/effects/gizmo.glfx");
    }
    
    @Override
    public void render(GL2GL3 gl) {
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();
        
        prepareRendering(gl, "Solid");
        renderGizmo(gl);

        rs.getBlend().setEnabled(gl, true);

        prepareRendering(gl, "ZeroDepth");
        renderGizmo(gl);
        
        // TODO move to RenderStateManager
        gl.glLineWidth(1f);
    }

    private void renderGizmo(GL2GL3 gl) {
        Set<Gizmo> gizmos = gizmoController.getStructureGizmos(structure);
        if (gizmos == null) {
            return;
        }
        
        for (Gizmo gizmo : gizmos) {
            if (!gizmo.isVisible()) {
                continue;
            }

            Vector3f center = gizmo.getCenter();

            Matrix4f matrix = new Matrix4f(GLSLUniformManager.getInstance().getModelViewMatrix());
            Vector4f pos = new Vector4f(center.x, center.y, center.z, 1f);
            matrix.transform(pos);

            gl.glLineWidth(3f);
            float gScale = Gizmo.ACTIVE_SITE_GIZMO_SCALE;

            Camera camera = Lookup.getDefault().lookup(DisplayManager.class).getCamera(DisplayType.DEFAULT);
            Matrix4f view = new Matrix4f(camera.getMatrix());
            Matrix4f structure = new Matrix4f(renderableStructure.getTransformation());
            view.transpose();
            structure.transpose();
            float[] mvpData = new float[16];
            
            // get structure coordinates
            PMVMatrix mvp = new PMVMatrix();
            mvp.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
            mvp.glMultMatrixf(GLUtils.asArray(camera.getProjectionMatrix2()), 0);
            mvp.glMatrixMode(GLMatrixFunc.GL_MODELVIEW);
            mvp.glMultMatrixf(GLUtils.asArray(view), 0);
            mvp.glMultMatrixf(GLUtils.asArray(structure), 0);
            
            // axes
            gizmo.setScale(-pos.z);
            //gizmo.setScale(1);
            float s = gizmo.getScale() * Gizmo.SIZE * gScale;
            
            mvp.glPushMatrix();
            mvp.glTranslatef(center.x, center.y, center.z);
            mvp.glScalef(s, s, s);
            mvp.multPMvMatrixf(mvpData, 0);
            mvp.glPopMatrix();
            
            GLSLProgram program = GLSLUsableProgram.getCurrent();
            program.setUniformMatrix4("mvpMatrix", mvpData);
            
            // TODO move highlight to its own method
            if (gizmo.getState() == Gizmo.State.TRANSLATE_X) {
                gl.glDrawArrays(GL.GL_LINES, GizmoBuffer.AXES_OFFSET + 6, 2);
            } else {
                gl.glDrawArrays(GL.GL_LINES, GizmoBuffer.AXES_OFFSET, 2);
            }
            if (gizmo.getState() == Gizmo.State.TRANSLATE_Y) {
                gl.glDrawArrays(GL.GL_LINES, GizmoBuffer.AXES_OFFSET + 8, 2);
            } else {
                gl.glDrawArrays(GL.GL_LINES, GizmoBuffer.AXES_OFFSET + 2, 2);
            }
            if (gizmo.getState() == Gizmo.State.TRANSLATE_Z) {
                gl.glDrawArrays(GL.GL_LINES, GizmoBuffer.AXES_OFFSET + 10, 2);
            } else {
                gl.glDrawArrays(GL.GL_LINES, GizmoBuffer.AXES_OFFSET + 4, 2);
            }

            s = gizmo.getScale() * gScale;
            
            // arrow heads
            mvp.glPushMatrix();
            mvp.glTranslatef(center.x, center.y, center.z);
            mvp.glScalef(s, s, s);
            mvp.multPMvMatrixf(mvpData, 0);
            mvp.glPopMatrix();
            
            program.setUniformMatrix4("mvpMatrix", mvpData);
            
            int offset = GizmoBuffer.ARROWS_OFFSET;
            int count = arrowSegments + 2;
            for (int i = 0; i < 3; i++) {
                gl.glDrawArrays(GL.GL_TRIANGLE_FAN, offset + i * count, count);
            }

            // translating squares
            float sq = gizmo.getScale() * Gizmo.TRANSLATE_SQUARE_SIZE * gScale;

            mvp.glPushMatrix();
            mvp.glTranslatef(center.x, center.y, center.z);
            mvp.glScalef(sq, sq, sq);
            mvp.multPMvMatrixf(mvpData, 0);
            mvp.glPopMatrix();
            
            program.setUniformMatrix4("mvpMatrix", mvpData);
            
            if (gizmo.getState() != Gizmo.State.TRANSLATE_XY) {
                gl.glDrawArrays(GL.GL_LINE_LOOP, GizmoBuffer.TRANSLATE_OFFSET, 4);
            }
            if (gizmo.getState() != Gizmo.State.TRANSLATE_YZ) {
                gl.glDrawArrays(GL.GL_LINE_LOOP, GizmoBuffer.TRANSLATE_OFFSET + 4, 4);
            }
            if (gizmo.getState() != Gizmo.State.TRANSLATE_ZX) {
                gl.glDrawArrays(GL.GL_LINE_LOOP, GizmoBuffer.TRANSLATE_OFFSET + 8, 4);
            }

            if (gizmo.getState() == Gizmo.State.TRANSLATE_XY) {
                gl.glDrawArrays(GL.GL_TRIANGLE_FAN, GizmoBuffer.TRANSLATE_OFFSET + 12, 4);
            } else if (gizmo.getState() == Gizmo.State.TRANSLATE_YZ) {
                gl.glDrawArrays(GL.GL_TRIANGLE_FAN, GizmoBuffer.TRANSLATE_OFFSET + 16, 4);
            } else if (gizmo.getState() == Gizmo.State.TRANSLATE_ZX) {
                gl.glDrawArrays(GL.GL_TRIANGLE_FAN, GizmoBuffer.TRANSLATE_OFFSET + 20, 4);
            }

            // draw connection to the center of the molecule - dash line
            /* xbyska - we are not interested in rendering a connection to center (or the center) of molecule anymore */
            /*gl.glBegin(GL2.GL_LINES);
             gl.glLineWidth(2f);
             gl.glColor3f(X_COLOR.x, X_COLOR.y, X_COLOR.z);
             int frameId = (int) renderableStructure.getStructure().getCurrentFrame() % renderableStructure.getStructure().getSnapshotCount();
             Vector3f sc = renderableStructure.getStructure().getAtomPositions().getCenter(frameId);
             float length = (float) Math.sqrt((sc.x - center.x) * (sc.x - center.x) + (sc.y - center.y) * (sc.y - center.y) + (sc.z - center.z) * (sc.z - center.z));
             float linesCount = length - 1;
             float dx = (center.x - sc.x) / linesCount;
             float dy = (center.y - sc.y) / linesCount;
             float dz = (center.z - sc.z) / linesCount;

             for (int i = 0; i < linesCount - 1; i++) {
             if (i % 2 == 0) {
             gl.glVertex3f((i + 1) * dx + sc.x, (i + 1) * dy + sc.y, (i + 1) * dz + sc.z);
             gl.glVertex3f(i * dx + sc.x, i * dy + sc.y, i * dz + sc.z);
             }
             }

             // center of the molecule
             if (gizmoCounter == 0) {
             length = 1.0f;
             gl.glVertex3f(sc.x - length, sc.y, sc.z);
             gl.glVertex3f(sc.x + length, sc.y, sc.z);
             gl.glVertex3f(sc.x, sc.y - length, sc.z);
             gl.glVertex3f(sc.x, sc.y + length, sc.z);
             gl.glVertex3f(sc.x, sc.y, sc.z - length);
             gl.glVertex3f(sc.x, sc.y, sc.z + length);
             }*/
        }
    }

}
