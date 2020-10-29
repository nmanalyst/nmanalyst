package cz.caver.renderer.strategy;

import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.math.geometry.utilities.VectorUtilities;
import com.caversoft.core.math.utilities.MatrixConverter;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.util.awt.gl2es2.TextRenderer;
import cz.caver.controller.algorithm.measurement.MeasurementComputations;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.Label;
import cz.caver.renderer.util.LinesHelper;
import java.awt.Font;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.measurement.Measurement;
import cz.caver.measurement.MeasurementManager;
import cz.caver.measurement.MeasurementType;
import cz.caver.renderer.buffer.ColoredGeomBuffer;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.util.GLUtils;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering measurements.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class MeasurementsStrategy extends AbstractRenderingStrategy {

    private static final int DEFAULT_BUFFER_CAPACITY = 32;
    
    private DisplayManager displayManager;
    private MeasurementManager measurementManager;
    
    /**
     * Last font size. Custom font size for zooming.
     */
    private int lastFontSize;
    /**
     * Vector of line direction. Used for frustum culling.
     */
    //private Vector3f direction = new Vector3f();
    
    private TextRenderer textRenderer;
    private final Configuration configuration;
    private final RenderManager renderManager;
    private Font font;
    //private final Color linesColor = new Color(Color.CAVER_ORANGE);
    private final Color textColor = new Color(Color.BLACK);
    // Gometry buffer
    private ColoredGeomBuffer buffer;

    /**
     * Strategy for rendering lines.
     *
     * @param font
     * @param renderManager
     */
    public MeasurementsStrategy(Font font, RenderManager renderManager) {
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        measurementManager = Lookup.getDefault().lookup(MeasurementManager.class);
        this.configuration = Lookup.getDefault().lookup(Configuration.class);
        this.renderManager = renderManager;
        this.font = font;
        this.lastFontSize = font.getSize();
    }
    
    private ColoredGeomBuffer getBuffer(GL2GL3 gl, int capacity) {
        if (buffer == null) {
            buffer = new ColoredGeomBuffer(DEFAULT_BUFFER_CAPACITY, false);
            buffer.generateGLBuffers(gl);
        }
        // resize geometry buffer if needed
        if (buffer.getVertexCapacity() < capacity) {
            buffer.resize(gl, capacity + DEFAULT_BUFFER_CAPACITY);
        }
        return buffer;
    }
    
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/zeroDepth.vert",
                "/resources/shaders/zeroDepth.frag");
        pg.addParameter("CUSTOM_MVP", "");
        
        return pg.getProgram(gl);
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        List<Measurement> measurements = measurementManager.getMeasurements();
        for (Measurement measurement : measurements) {
            if (!measurement.isValid() || !measurement.isVisible()) {
                // skip invalid and invisible measurements
                continue;
            }
            
            MeasurementType type = measurement.getType();
            if (type == MeasurementType.DISTANCE) {
                renderDistance(gl, measurement);
            } else if (type == MeasurementType.ANGLE) {
                renderAngle(gl, measurement);
            } else if (type == MeasurementType.DIHEDRAL_ANGLE) {
                renderDihedral(gl, measurement);
            }
        }
    }
    
    private void renderAngle(GL2GL3 gl, Measurement measurement) {
        Atom a0 = measurement.getAtom(0);
        Atom a1 = measurement.getAtom(1);
        Atom a2 = measurement.getAtom(2);
        
        Vector4f vX1 = new Vector4f(a0.getPosition());
        vX1.w = 1;
        Matrix4f m1 = new Matrix4f(renderManager.getRenderableStructure(a0.getStructure()).getTransformation());
        m1.transpose();
        m1.transform(vX1);
        Vector3f v1 = new Vector3f(vX1.x, vX1.y, vX1.z);
        
        Vector4f vCenterX = new Vector4f(a1.getPosition());
        vCenterX.w = 1;
        Matrix4f mCenter = new Matrix4f(renderManager.getRenderableStructure(a1.getStructure()).getTransformation());
        mCenter.transpose();
        mCenter.transform(vCenterX);
        Vector3f vCenter = new Vector3f(vCenterX.x, vCenterX.y, vCenterX.z);
        
        Vector4f vX2 = new Vector4f(a2.getPosition());
        vX2.w = 1;
        Matrix4f m2 = new Matrix4f(renderManager.getRenderableStructure(a2.getStructure()).getTransformation());
        m2.transpose();
        m2.transform(vX2);
        Vector3f v2 = new Vector3f(vX2.x, vX2.y, vX2.z);

        float angle = MeasurementComputations.radToDeg(MeasurementComputations.angle(v1, vCenter, v2));

        // get line color
//        Color bckgColor = (Color) configuration.getParameter("BACKGROUND_COLOR");
        Color lineColor = measurement.getColor();
//        if (Color.areCloseColors(bckgColor, lineColor)) {
//            lineColor = Color.invert(lineColor);
//        }
        
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Matrix4f view = new Matrix4f(camera.getMatrix());
        Matrix4f viewProj = new Matrix4f(camera.getProjectionMatrix());
        view.transpose();
        viewProj.transpose();
        viewProj.mul(view);
        
        // set OpenGL state, TODO move to RenderStateManager
        gl.glLineWidth(3.0f);
        
        // prepare buffer
        ColoredGeomBuffer buffer = getBuffer(gl, 16);
        buffer.clear();
        buffer.addColoredVertex(v1, lineColor);
        buffer.addColoredVertex(vCenter, lineColor);
        buffer.addColoredVertex(vCenter, lineColor);
        buffer.addColoredVertex(v2, lineColor);
        
        List<Vector3f> points = getPointsOnCircle(v1, vCenter, v2, 10);
        //gl.glVertex3f(vCenter.x, vCenter.y, vCenter.z);
        for (Vector3f v : points) {
            buffer.addColoredVertex(v, lineColor);
        }
        
        // binds also the buffer
        prepareRendering(gl, buffer);
        
        GLSLProgram program = GLSLUsableProgram.getCurrent();
        program.setUniformMatrix4("mvpMatrix", GLUtils.asArray(viewProj));
        
        gl.glDrawArrays(GL.GL_LINES, 0, 6);

        buffer.unbind();

        List<Label> labels = new ArrayList<>();
        //labels.add(new Label(a1.getName(), v1));
        Vector3f center = VectorUtilities.computeCenter(v1, v2);
        labels.add(new Label(String.format("%.1f°", angle), center));
        //labels.add(new Label(a2.getName(), v2));
        //labels.add(new Label(aCenter.getName(), vCenter));

        renderLabels(gl, labels, this.getFontSize());
    }

    /**
     *
     * @param v1
     * @param vCenter
     * @param v2
     * @param num
     * @return
     */
    private List<Vector3f> getPointsOnCircle(Vector3f v1, Vector3f vCenter, Vector3f v2, int steps) {
        List<Vector3f> points = new ArrayList<>();

        Vector3f n1 = new Vector3f(v1.x - vCenter.x, v1.y - vCenter.y, v1.z - vCenter.z);
        n1.normalize();
        Vector3f n2 = new Vector3f(v2.x - vCenter.x, v2.y - vCenter.y, v2.z - vCenter.z);
        n2.normalize();

        float radius = Math.min(VectorUtilities.distance(v1, vCenter) / 3, VectorUtilities.distance(v2, vCenter) / 3);
        Vector3f f1 = new Vector3f(vCenter.x + n1.x * radius, vCenter.y + n1.y * radius, vCenter.z + n1.z * radius);
        Vector3f f2 = new Vector3f(vCenter.x + n2.x * radius, vCenter.y + n2.y * radius, vCenter.z + n2.z * radius);

        float dx = (f2.x - f1.x) / steps;
        float dy = (f2.y - f1.y) / steps;
        float dz = (f2.z - f1.z) / steps;

        points.add(f1);
//        for (int i = 0; i < steps; i++) {
//            Vector3f v = new Vector3f(f1.x + (i + 1) * dx, f1.y+ (i + 1) * dy, f1.z + (i + 1) * dz);
//            float dist = VectorUtilities.distance(vCenter, v);
//
//            float diff = radius - dist;
//
//            Vector3f norm = new Vector3f(v.x - vCenter.x, v.y - vCenter.y, v.z - vCenter.z);
//            v = new Vector3f(v.x + norm.x * diff, v.y + norm.y * diff, v.z + norm.z * diff);
//            //v = new Vector3f(vCenter.x + norm.x * radius, vCenter.y + norm.y * radius, vCenter.z + norm.z * radius);
//
//            points.add(v);
//        }
        points.add(f2);

        return points;
    }

    /**
     * Render distance between two atoms.
     *
     * @param gl
     */
    private void renderDistance(GL2GL3 gl, Measurement measurement) {
        Atom a0 = measurement.getAtom(0);
        Atom a1 = measurement.getAtom(1);
        
        Vector4f vX1 = new Vector4f(a0.getPosition());
        vX1.w = 1;
        Matrix4f m1 = new Matrix4f(renderManager.getRenderableStructure(a0.getStructure()).getTransformation());
        m1.transpose();
        m1.transform(vX1);
        Vector3f v1 = new Vector3f(vX1.x, vX1.y, vX1.z);

        Vector4f vX2 = new Vector4f(a1.getPosition());
        vX2.w = 1;
        Matrix4f m2 = new Matrix4f(renderManager.getRenderableStructure(a1.getStructure()).getTransformation());
        m2.transpose();
        m2.transform(vX2);
        Vector3f v2 = new Vector3f(vX2.x, vX2.y, vX2.z);

        float dist = MeasurementComputations.distance(v1, v2);

        // get line color
//        Color bckgColor = (Color) configuration.getParameter("BACKGROUND_COLOR");
        Color lineColor = measurement.getColor();
//        if (Color.areCloseColors(bckgColor, lineColor)) {
//            lineColor = Color.invert(lineColor);
//        }
        
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Matrix4f view = new Matrix4f(camera.getMatrix());
        Matrix4f viewProj = new Matrix4f(camera.getProjectionMatrix());
        view.transpose();
        viewProj.transpose();
        viewProj.mul(view);
        
        // set OpenGL state, TODO move to RenderStateManager
        gl.glLineWidth(3.0f);
        
        // prepare buffer
        ColoredGeomBuffer buffer = getBuffer(gl, 2);
        buffer.clear();
        buffer.addColoredVertex(v1, lineColor);
        buffer.addColoredVertex(v2, lineColor);
        
        // binds also the buffer
        prepareRendering(gl, buffer);
        
        GLSLProgram program = GLSLUsableProgram.getCurrent();
        program.setUniformMatrix4("mvpMatrix", GLUtils.asArray(viewProj));
        
        gl.glDrawArrays(GL.GL_LINES, 0, 2);

        buffer.unbind();
        
        List<Label> labels = new ArrayList<>();
        //labels.add(new Label(a1.getName(), v1));
        Vector3f center = VectorUtilities.computeCenter(v1, v2);
        labels.add(new Label(String.format("%.1fÅ", dist), center));
        //labels.add(new Label(a2.getName(), v2));

        renderLabels(gl, labels, getFontSize());
    }

    private void renderDihedral(GL2GL3 gl, Measurement measurement) {
        Atom a0 = measurement.getAtom(0);
        Atom a1 = measurement.getAtom(1);
        Atom a2 = measurement.getAtom(2);
        Atom a3 = measurement.getAtom(3);
        
        Vector4f vX1 = new Vector4f(a0.getPosition());
        vX1.w = 1;
        Matrix4f m1 = new Matrix4f(renderManager.getRenderableStructure(a0.getStructure()).getTransformation());
        m1.transpose();
        m1.transform(vX1);
        Vector3f v1 = new Vector3f(vX1.x, vX1.y, vX1.z);
                
        Vector4f vX2 = new Vector4f(a1.getPosition());
        vX2.w = 1;
        Matrix4f m2 = new Matrix4f(renderManager.getRenderableStructure(a1.getStructure()).getTransformation());
        m2.transpose();
        m2.transform(vX2);
        Vector3f v2 = new Vector3f(vX2.x, vX2.y, vX2.z);
        
        Vector4f vX3 = new Vector4f(a2.getPosition());
        vX3.w = 1;
        Matrix4f m3 = new Matrix4f(renderManager.getRenderableStructure(a2.getStructure()).getTransformation());
        m3.transpose();
        m3.transform(vX3);
        Vector3f v3 = new Vector3f(vX3.x, vX3.y, vX3.z);
        
        Vector4f vX4 = new Vector4f(a3.getPosition());
        vX4.w = 1;
        Matrix4f m4 = new Matrix4f(renderManager.getRenderableStructure(a3.getStructure()).getTransformation());
        m4.transpose();
        m4.transform(vX4);
        Vector3f v4 = new Vector3f(vX4.x, vX4.y, vX4.z);

        float angle = MeasurementComputations.radToDeg(MeasurementComputations.dihedralAngle(v1, v2, v3, v4));

        // get line color
//        Color bckgColor = (Color) configuration.getParameter("BACKGROUND_COLOR");
        Color lineColor = measurement.getColor();
//        if (Color.areCloseColors(bckgColor, lineColor)) {
//            lineColor = Color.invert(lineColor);
//        }
        
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Matrix4f view = new Matrix4f(camera.getMatrix());
        Matrix4f viewProj = new Matrix4f(camera.getProjectionMatrix());
        view.transpose();
        viewProj.transpose();
        viewProj.mul(view);
        
        // set OpenGL state, TODO move to RenderStateManager
        gl.glLineWidth(3.0f);
        
        // prepare buffer
        ColoredGeomBuffer buffer = getBuffer(gl, 24);
        buffer.clear();
        buffer.addColoredVertex(v1, lineColor);
        buffer.addColoredVertex(v2, lineColor);
        buffer.addColoredVertex(v3, lineColor);
        buffer.addColoredVertex(v4, lineColor);
        
        // dash
        List<Vector3f> points = LinesHelper.getDashLine(v2, v3, 20);
        for (Vector3f v : points) {
            buffer.addColoredVertex(v, lineColor);
        }
        
        // binds also the buffer
        prepareRendering(gl, buffer);
        
        GLSLProgram program = GLSLUsableProgram.getCurrent();
        program.setUniformMatrix4("mvpMatrix", GLUtils.asArray(viewProj));
        
        gl.glDrawArrays(GL.GL_LINES, 0, 24);

        buffer.unbind();

        // TODO: angle
//        gl.glBegin(GL2.GL_LINES);
//        gl.glColor3f(1.0f, 1.0f, 0.0f);
//
//        List<Vector3f> points = this.getPointsOnCircle(v1, vCenter, v2, 10);
//        //gl.glVertex3f(vCenter.x, vCenter.y, vCenter.z);
//        for (Vector3f v : points) {
//            gl.glVertex3f(v.x, v.y, v.z);
//        }

        List<Label> labels = new ArrayList<>();
        //labels.add(new Label(a1.getName(), v1));
        //labels.add(new Label(a2.getName(), v2));
        Vector3f center = VectorUtilities.computeCenter(v2, v3);
        labels.add(new Label(String.format("%.1f°", angle), center));
        //labels.add(new Label(a3.getName(), v3));
        //labels.add(new Label(a4.getName(), v4));

        renderLabels(gl, labels, getFontSize());
    }

    private int getFontSize() {
        //Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        return 14;//(int) (1200f / Math.max(1, camera.getCenterDistance()));
    }

    private void renderLabels(GL2GL3 gl, List<Label> labels, int fontSize) {
        if (this.lastFontSize != fontSize) {
            font = new Font(font.getName(), font.getStyle(), fontSize);
            this.lastFontSize = fontSize;
            textRenderer = null;
        }

        if (textRenderer == null) {
            textRenderer = new TextRenderer(font, 0.25f);
        }

        // get viewport size
        int[] viewport = new int[4];
        gl.glGetIntegerv(GL.GL_VIEWPORT, viewport, 0);

        int resX = viewport[2];
        int resY = viewport[3];
        
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        
        // ziskani aktualnich matic
        Matrix4f view = new Matrix4f(camera.getMatrix());
        Matrix4f projection = new Matrix4f(camera.getProjectionMatrix());

        // switch rows and columns, FIXME remove when matrices are in correct orientation
        view.transpose();
        projection.transpose();

        // vytvoreni ortograficke matice
        PMVMatrix pmv = new PMVMatrix();
        pmv.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
        pmv.glLoadIdentity();
        pmv.glOrthof(0, resX, 0, resY, camera.getNearPlane(), camera.getFarPlane());

        // matici je nutno upravit, ziskame ji z OGL
        float[] projectionMatrix = new float[16];
        pmv.glGetFloatv(GLMatrixFunc.GL_PROJECTION_MATRIX, projectionMatrix, 0);
        Matrix4f ortho = MatrixConverter.fromFloatArray(projectionMatrix);

        // musi se upravit 2 hodnoty
        ortho.setM22(0.1f);
        ortho.setM32(0.0f);

        float[] orthoMatrix = MatrixConverter.toFloatArray(ortho);

        // nahrajeme zpet do OGL
        pmv.glLoadMatrixf(orthoMatrix, 0);

        textRenderer.begin3DRendering(pmv);

        Color bckgColor = (Color) configuration.getParameter("BACKGROUND_COLOR");
        Color objColor = textColor;

        if (Color.areCloseColors(bckgColor, objColor)) {
            objColor = Color.invert(objColor);
        }

        textRenderer.setColor(objColor.toColor());

//        List<ClipPlane> clipPlanes = renderableStructure.getClipPlanes();
        for (Label label : labels) {
            Vector4f pos = new Vector4f(label.getPosition().x, label.getPosition().y, label.getPosition().z, 1f);

            // Clip planes must not influence measurement rendering. xjurc
//            //test the atom center against all clip planes
//            boolean isClipped = false;
//            for (ClipPlane clipPlane : clipPlanes) {
//                if (clipPlane.getEquation().dot(pos) < 0f) {
//                    isClipped = true;
//                    break;
//                }
//            }
//            if (isClipped) {
//                continue;
//            }
            view.transform(pos);
            Vector3f shift = new Vector3f(pos.x, pos.y, pos.z);
            shift.normalize();
            shift.scale(.2f);
            pos.x -= shift.x;
            pos.y -= shift.y;
            pos.z -= shift.z;
            projection.transform(pos);

            Rectangle2D bounds = textRenderer.getBounds(label.getText());

            int x = (int) (((pos.x / pos.w * .5f + .5f) * resX) - bounds.getWidth() * .6f);
            int y = (int) (((pos.y / pos.w * .5f + .5f) * resY) - bounds.getHeight() * .6f);
            float z = pos.z / pos.w;

            textRenderer.draw3D(label.getText(), x, y, z, 1.0f);
        }
        
        textRenderer.end3DRendering();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        buffer = null;
        textRenderer = null;
    }
    
}
