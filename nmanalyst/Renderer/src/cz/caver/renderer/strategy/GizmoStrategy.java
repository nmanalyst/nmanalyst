package cz.caver.renderer.strategy;

import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.controller.gizmo.Gizmo;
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
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Gizmo strategy for rendering active site gizmos.
 * TODO remove the for cycle in render method.
 */
public class GizmoStrategy extends StructureRenderingStrategy {
    
    private final int circleSegments;
    private final int arrowSegments;
    
    public GizmoStrategy(int circleSegments, int arrowSegments) {
        // fields
        this.circleSegments = circleSegments;
        this.arrowSegments = arrowSegments;
        this.transparent = true;
    }
    
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new GizmoBuffer(circleSegments, arrowSegments);
        geomBuffer.generateGLBuffers(gl);
    }
    
    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        return Effect.newEffectFromGLFX(gl, "/resources/effects/gizmo.glfx");
    }

    @Override
    public void render(GL2GL3 gl) {
        if (!renderableStructure.isActiveSiteGizmoActive() && !renderableStructure.isGizmoActive()) {
            return;
        }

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
        // structure gizmo + binding site gizmo
        for (int gi = 0; gi < 2; gi++) {
            boolean activeSiteGizmoPass = gi == 1;
            if (!activeSiteGizmoPass && !renderableStructure.isGizmoActive()) {
                continue;
            }

            Gizmo gizmo = activeSiteGizmoPass ? renderableStructure.getActiveSiteGizmo() : renderableStructure.getGizmo();
            Vector3f center = gizmo.getCenter();

            if (activeSiteGizmoPass) {
                SiteController siteController = Lookup.getDefault().lookup(SiteController.class);
                Site bs = siteController.getCurrentSite();
                if (!siteController.isCurrentSiteVisible() || !bs.getStructure().getName().equals(structure.getName())) {
                    break;
                }
                Vector3f asPosition = bs.getPosition();
                center = asPosition;
                //TODO: should be somewhere else... in renderable structure?
                //gizmo.setCenter(center);
            }
            
            Matrix4f matrix = new Matrix4f(GLSLUniformManager.getInstance().getModelViewMatrix());
            Vector4f pos = new Vector4f(center.x, center.y, center.z, 1f);
            matrix.transform(pos);

            gl.glLineWidth(3f);
            float gScale = activeSiteGizmoPass ? Gizmo.ACTIVE_SITE_GIZMO_SCALE : 1f;

            Camera camera = Lookup.getDefault().lookup(DisplayManager.class).getCamera(DisplayType.DEFAULT);
            Matrix4f view = new Matrix4f(camera.getMatrix());
            Matrix4f structure = new Matrix4f(renderableStructure.getTransformation());
            view.transpose();
            structure.transpose();
            float[] mvpData = new float[16];
            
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

            // axes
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
            
            // arcs
            if (!activeSiteGizmoPass) {
                float r = gizmo.getScale();
                
                mvp.glPushMatrix();
                mvp.glTranslatef(center.x, center.y, center.z);
                mvp.glScalef(r, r, r);
                mvp.multPMvMatrixf(mvpData, 0);
                mvp.glPopMatrix();
                
                program.setUniformMatrix4("mvpMatrix", mvpData);
                
                offset = getBuffer().ARCS_OFFSET;
                count = circleSegments;
                if (gizmo.getState() == Gizmo.State.ROTATE_X) {
                    gl.glDrawArrays(GL.GL_LINE_LOOP, offset + 3 * count, count);
                } else {
                    gl.glDrawArrays(GL.GL_LINE_LOOP, offset, count);
                }
                if (gizmo.getState() == Gizmo.State.ROTATE_Y) {
                    gl.glDrawArrays(GL.GL_LINE_LOOP, offset + 4 * count, count);
                } else {
                    gl.glDrawArrays(GL.GL_LINE_LOOP, offset + count, count);
                }
                if (gizmo.getState() == Gizmo.State.ROTATE_Z) {
                    gl.glDrawArrays(GL.GL_LINE_LOOP, offset + 5 * count, count);
                } else {
                    gl.glDrawArrays(GL.GL_LINE_LOOP, offset + 2 * count, count);
                }
            }
            /* xjurc - we are not interested into rendering a connection to center of molecule
            else if (renderableStructure.getShowASGizmoToStructureCentreConnection()) {
                // draw connection to the center of the molecule - dash line
                gl.glLineWidth(2f);
                gl.glBegin(GL2.GL_LINES);
                gl.glColor3f(X_COLOR.x, X_COLOR.y, X_COLOR.z);
                int frameId = (int) renderableStructure.getStructure().getCurrentFrame() % renderableStructure.getStructure().getSnapshotCount();
                Vector3f sc = renderableStructure.getStructure().getAtomPositions().getCenter(frameId);
                
                float length = VectorUtilities.distance(center, sc);                
                List<Vector3f> lines = LinesHelper.getDashLine(center, sc, (int)length - 1);
                
                for(Vector3f v : lines) {
                    gl.glVertex3f(v.x, v.y, v.z);
                }

                // center of the molecule
                length = 1.0f;
                gl.glVertex3f(sc.x - length, sc.y, sc.z);
                gl.glVertex3f(sc.x + length, sc.y, sc.z);
                gl.glVertex3f(sc.x, sc.y - length, sc.z);
                gl.glVertex3f(sc.x, sc.y + length, sc.z);
                gl.glVertex3f(sc.x, sc.y, sc.z - length);
                gl.glVertex3f(sc.x, sc.y, sc.z + length);
                gl.glEnd();
            }
            */
            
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
            
            geomBuffer.unbind();
        }
    }
    
    private GizmoBuffer getBuffer() {
        return (GizmoBuffer) geomBuffer;
    }
    
}
