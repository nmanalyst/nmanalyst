package cz.caver.renderer.renderable;

import com.caversoft.color.Color;
import com.caversoft.core.math.utilities.MatrixConverter;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.awt.GLJPanel;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.PMVMatrix;
import com.jogamp.opengl.util.awt.gl2es2.TextRenderer;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.buffer.ColoredGeomBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.util.GLUtils;
import java.awt.Font;
import java.util.HashMap;
import java.util.Map;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Support class for rendering of axes. The class is used mainly by
 * {@link cz.caver.renderer.RenderManager}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class AxesRenderer {
    
    private DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
    
    private GLSLProgram zeroDepthProgram;
    private ColoredGeomBuffer axesBuffer;
    
    private Font axisLabelFont = new Font(Font.DIALOG, Font.PLAIN, 12);
    private TextRenderer axisLabelRenderer;
    
    private GLSLProgram generateShaders(GL2GL3 gl) {
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/zeroDepth.vert",
                "/resources/shaders/zeroDepth.frag");
        pg.addParameter("CUSTOM_MVP", "");
        
        return pg.getProgram(gl);
    }
    
    public void render(GL2GL3 gl, boolean centerVisible) {
        // create resources
        if (zeroDepthProgram == null) {
            zeroDepthProgram = generateShaders(gl);
        }
        if (axesBuffer == null) {
            axesBuffer = new ColoredGeomBuffer(6, false);
            axesBuffer.generateGLBuffers(gl);
            // x
            axesBuffer.addColoredVertex(0f, 0f, 0f, 0.976f, 0.498f, 0f);
            axesBuffer.addColoredVertex(1f, 0f, 0f, 0.976f, 0.498f, 0f);
            // y
            axesBuffer.addColoredVertex(0f, 0f, 0f, 0.403f, 0.731f, 0.710f);
            axesBuffer.addColoredVertex(0f, 1f, 0f, 0.403f, 0.731f, 0.710f);
            // z
            axesBuffer.addColoredVertex(0f, 0f, 0f, 0.133f, 0.325f, 0.470f);
            axesBuffer.addColoredVertex(0f, 0f, 1f, 0.133f, 0.325f, 0.470f);
        }
        if (axisLabelRenderer == null) {
            axisLabelRenderer = new TextRenderer(axisLabelFont, 0.25f);
        }

        //temporary - show axes
        //gl.glDisable(GL2.GL_DEPTH_TEST);
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        GLJPanel panel = dm.getGLPanel(DisplayType.DEFAULT);

        float segmentSize = 25f;
        float shift = 32f;
        // TODO remove MatrixConverter later
        Matrix4f camRot = camera.getRotationMatrix();
        float[] camRotValues = MatrixConverter.toFloatArray(camRot);
        
        PMVMatrix mvpMatrix = new PMVMatrix();
        mvpMatrix.glMatrixMode(GLMatrixFunc.GL_MODELVIEW);
        mvpMatrix.glLoadIdentity();
        mvpMatrix.glTranslatef(shift, shift, -2 * shift);
        mvpMatrix.glMultMatrixf(camRotValues, 0);
        mvpMatrix.glScalef(segmentSize, segmentSize, segmentSize);
        mvpMatrix.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
        mvpMatrix.glLoadIdentity();
        mvpMatrix.glOrthof(0, panel.getWidth(), 0, panel.getHeight(),
                camera.getNearPlane(), camera.getFarPlane());
        
        float[] mvpValues = new float[16];
        mvpMatrix.multPMvMatrixf(mvpValues, 0);
        
        zeroDepthProgram.use();
        zeroDepthProgram.setUniformMatrix4("mvpMatrix", mvpValues);
        gl.glLineWidth(2f);
        
        // TODO remove
        Map<String, Integer> attributes = new HashMap<>();
        attributes.put(ColoredGeomBuffer.ATTRIBUTE_POSITION,
                zeroDepthProgram.getAttributeLocation(GeomBuffer.Attribute.POSITION.getGLSLName()));
        attributes.put(ColoredGeomBuffer.ATTRIBUTE_COLOR,
                zeroDepthProgram.getAttributeLocation(GeomBuffer.Attribute.COLOR.getGLSLName()));
        
        axesBuffer.bind(attributes);
        gl.glDrawArrays(GL.GL_LINES, 0, 6);
        axesBuffer.unbind();

        // draw the labels
        int letterShift = 3;
        Matrix4f minv = camera.getInvertedRotationMatrix();
        
        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setDepthTestEnabled(gl, false);
        
        Vector3f[] letterPos = new Vector3f[3];
        letterPos[0] = new Vector3f(segmentSize, .0f, .0f);
        minv.transform(letterPos[0]);
        letterPos[1] = new Vector3f(.0f, segmentSize, .0f);
        minv.transform(letterPos[1]);
        letterPos[2] = new Vector3f(.0f, .0f, segmentSize);
        minv.transform(letterPos[2]);
        int[] px = new int[3];
        int[] py = new int[3];
        px[0] = (int) (shift + letterPos[0].x) + letterShift;
        py[0] = (int) (shift + letterPos[0].y) + letterShift;
        px[1] = (int) (shift + letterPos[1].x) + letterShift;
        py[1] = (int) (shift + letterPos[1].y) + letterShift;
        px[2] = (int) (shift + letterPos[2].x) + letterShift;
        py[2] = (int) (shift + letterPos[2].y) + letterShift;
        String[] letters = new String[] { "x", "y", "z" };
        Color[] colors = new Color[]{
            new Color(0.976f, 0.498f, 0f),
            new Color(0.403f, 0.731f, 0.710f),
            new Color(0.133f, 0.325f, 0.470f)
        };

        // sort by depth
        int maxIndex = 0, minIndex = 0;
        for (int i = 0; i < 3; ++i) {
            Vector3f v = letterPos[i];
            if (v.z < letterPos[minIndex].z) {
                minIndex = i;
            }
            if (v.z > letterPos[maxIndex].z) {
                maxIndex = i;
            }
        }
        int midIndex = Math.min(2, 3 - minIndex - maxIndex);

        axisLabelRenderer.beginRendering(panel.getWidth(), panel.getHeight());
        axisLabelRenderer.setColor(colors[minIndex].toColor());
        axisLabelRenderer.draw(letters[minIndex], px[minIndex], py[minIndex]);
        axisLabelRenderer.setColor(colors[midIndex].toColor());
        axisLabelRenderer.draw(letters[midIndex], px[midIndex], py[midIndex]);
        axisLabelRenderer.setColor(colors[maxIndex].toColor());
        axisLabelRenderer.draw(letters[maxIndex], px[maxIndex], py[maxIndex]);
        axisLabelRenderer.endRendering();
        
        rs.setDepthTestEnabled(gl, true);
        
        if (centerVisible) {
            segmentSize = 7f;
            mvpMatrix.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
            mvpMatrix.glLoadMatrixf(GLUtils.asArray(camera.getProjectionMatrix2()), 0);
            mvpMatrix.glMatrixMode(GLMatrixFunc.GL_MODELVIEW);
            mvpMatrix.glLoadMatrixf(MatrixConverter.toFloatArray(camera.getMatrix()), 0);
            mvpMatrix.glScalef(segmentSize, segmentSize, segmentSize);
            mvpMatrix.multPMvMatrixf(mvpValues, 0);
            
            zeroDepthProgram.use();
            zeroDepthProgram.setUniformMatrix4("mvpMatrix", mvpValues);
            
            axesBuffer.bind(attributes);
            gl.glDrawArrays(GL.GL_LINES, 0, 6);
            axesBuffer.unbind();
        }

        gl.glLineWidth(1f);
    }
    
    public void invalidate() {
        if (axesBuffer != null) {
            axesBuffer.invalidateGLBuffers();
            axesBuffer = null;
        }
        if (zeroDepthProgram != null) {
            zeroDepthProgram.invalidate();
            zeroDepthProgram = null;
        }
        axisLabelRenderer = null;
    }
    
}
