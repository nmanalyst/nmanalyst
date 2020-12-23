package cz.caver.asymmetric.renderer;

import com.caversoft.clipplane.ClipPlaneManager;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.utilities.MathUtilities;
import com.caversoft.core.vecmath.Segment3f;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.color.TunnelColorProfile;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.color.strategy.TunnelStructureColoringStrategy;
import com.caversoft.tunnel.model.Tunnel;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.util.awt.TextRenderer;
import cz.caver.asymmetric.macrogrid.MacroGrid;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import cz.caver.asymmetric.macrogrid.MacroGridEvent;
import cz.caver.asymmetric.macrogrid.MacroGridEventListener;
import cz.caver.asymmetric.macrogrid.MacroGridSimilarityEvent;
import cz.caver.asymmetric.mesh.ClippableMesh;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.glsl.GLSLEmptyProgram;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.renderable.RenderableTunnel;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.CullFaceState;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.strategy.TransparentRenderingStrategy;
import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import java.awt.Font;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;
import com.jogamp.opengl.awt.GLJPanel;
import com.jogamp.opengl.glu.GLU;
import com.jogamp.opengl.glu.GLUtessellator;
import com.jogamp.opengl.glu.GLUtessellatorCallbackAdapter;
import cz.caver.renderer.util.levelsetsurf.TunnelSurfaceBuffer;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelAsymmetricStrategy extends TunnelRenderingStrategy implements MacroGridEventListener, TransparentRenderingStrategy {

    private GLSLProgram zeroDepthProgram;
    private static final String BASIC_TECHNIQUE = "Basic";
    private static final String DEPTH_PEELING_TECHNIQUE = "DepthPeeling";

    // Our implementation of the AsymetricGeomBuffer
    public class AsymetricGeomBuffer extends TunnelSurfaceBuffer {

        private Tunnel tunnel;
        private Integer keyframe;
        private Mesh mesh;
        private ClippableMesh clippableMesh;

        public AsymetricGeomBuffer(Tunnel tunnel, Integer keyframe, Mesh mesh) {
            super(mesh);
            this.tunnel = tunnel;
            this.keyframe = keyframe;
            this.mesh = mesh;
            this.clippableMesh = new ClippableMesh(mesh);
            TunnelColorController colorController = Lookup.getDefault().lookup(TunnelColorController.class);
            super.setColors(tunnel, (TunnelColorProfile) colorController.getColorProfile(getColoringGroup(), tunnel));
        }
    }

    // Callbacks for GLU tessellator
    private static class CapTessellatorCallback extends GLUtessellatorCallbackAdapter {

        private GL2 gl;

        public CapTessellatorCallback(GL2 gl) {
            this.gl = gl;
        }

        @Override
        public void begin(int type) {
            gl.glBegin(type);
        }

        @Override
        public void vertex(Object vertexData) {
            double[] position = (double[]) vertexData;
            gl.glVertex3dv(position, 0);
        }

        @Override
        public void end() {
            gl.glEnd();
        }

        @Override
        public void error(int errnum) {
            System.err.println("Error in GLU tessellator: " + errnum);
        }
    }
    // MacroGrid controller
    protected final MacroGridController controller;
    // ClipPlane controller
    protected final ClipPlaneManager clipPlaneManager;
    // Map of tunnels and corresponding geometric buffers.
    protected Map<Tunnel, Map<Integer, AsymetricGeomBuffer>> buffers;

    /**
     * Strategy for rendering a real tunnel surface.
     */
    public TunnelAsymmetricStrategy() {
        controller = Lookup.getDefault().lookup(MacroGridController.class);
        controller.registerEventListener(this);
        
        clipPlaneManager = Lookup.getDefault().lookup(ClipPlaneManager.class);
        
        buffers = new HashMap<>();
        
        registerColorable(TunnelColoringGroup.SURFACE, ColoringGlobalType.TUNNEL);
    }

    @Override
    public void setTunnel(RenderableTunnel renderableTunnel) {
        super.setTunnel(renderableTunnel);
        
        int keyframe = tunnel.getStructure().getCurrentKeyframe();
        // compute the grid if not computed
        if (!controller.isGridComputed(tunnel, keyframe)) {
            controller.asyncGridComputaion(tunnel, keyframe);
        }

        if (renderableTunnel.isColorDirty(ColoringGlobalType.TUNNEL, this)
                || (renderableTunnel.isColorDirty(ColoringGlobalType.STRUCTURE, this) && colorProfile.getColoringStrategy() instanceof TunnelStructureColoringStrategy)) {
            recolor(renderableTunnel);
        }
    }

    public void recolor(RenderableTunnel renderableTunnel) {
        if (buffers.containsKey(renderableTunnel.getTunnel())) {
            TunnelColorController tcc = Lookup.getDefault().lookup(TunnelColorController.class);
            TunnelColorProfile colorProfile = (TunnelColorProfile) tcc.getColorProfile(getColoringGroup(), renderableTunnel.getTunnel());
            
            for (Integer keyframe : buffers.get(renderableTunnel.getTunnel()).keySet()) {
                buffers.get(renderableTunnel.getTunnel()).get(keyframe).setColors(renderableTunnel.getTunnel(), colorProfile);
            }
        }
        renderableTunnel.setColorDirty(ColoringGlobalType.TUNNEL, this, false);
        renderableTunnel.setColorDirty(ColoringGlobalType.STRUCTURE, this, false);
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/zeroDepth.vert",
                "/resources/shaders/zeroDepth.frag");
        zeroDepthProgram = pg.getDebugProgram(gl, "TunnelAsymmetric: zeroDepth");

        pg = new GLSLProgramGenerator(
                "/resources/shaders/coloredSurface.vert",
                "/resources/shaders/coloredSurface.frag");
        
        return pg.getDebugProgram(gl, "TunnelAsymmetric: coloredSurface");
    }

    @Override
    public void gridComputed(MacroGridEvent event) {
        // compute & save the geometric buffer
        Tunnel tun = event.getTunnel();
        Integer keyframe = event.getKeyFrame();
        if (!buffers.containsKey(tun)) {
            buffers.put(tun, new HashMap<Integer, AsymetricGeomBuffer>());
        }
        buffers.get(tun).put(keyframe, new AsymetricGeomBuffer(tun, keyframe, event.getMesh()));
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void gridRemoved(MacroGridEvent event) {
        // remove buffers
        Tunnel tun = event.getTunnel();
        Integer key = event.getKeyFrame();
        if (buffers.containsKey(tun) && buffers.get(tun).containsKey(key)) {
            ColoredVertexBuffer buffer = buffers.get(tun).get(key);
            if (buffer != null) {
                buffer.invalidateAndDeleteGLBuffers();
            }
            buffers.get(tun).remove(key);
        }
    }

    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        return Effect.newEffectFromGLFX(gl, "/resources/effects/coloredSurface.glfx");
    }

    /**
     * MacroGrid rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        int keyframe = tunnel.getStructure().getCurrentKeyframe();

        geomBuffer = null;
        if (buffers.containsKey(tunnel)) {
            geomBuffer = buffers.get(tunnel).get(keyframe);
        }
        if (geomBuffer == null) {
            // the buffer is not computed yet
            return;
        }

        if (!geomBuffer.hasGLBuffers()) {
            geomBuffer.generateGLBuffers(gl);
        }

        // setup OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();

        CullFaceState cfs = rs.setCullFaceEnabled(gl, true);

        prepareRendering(gl, BASIC_TECHNIQUE);

        GLSLProgram program = GLSLUsableProgram.getCurrent();
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        program.setUniform("toon", toon);
        
        //gl.glUniform1f(unifLoc, outerSurface ? renderableTunnel.getSurfaceOpacity() : 1);
        program.setUniform("alpha", renderableTunnel.getSurfaceOpacity());
        
        cfs.setMode(gl, GL.GL_FRONT);
        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);

        rs.setBlendEnabled(gl, true);
        rs.getBlend().setFunc(gl, GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA);
        cfs.setMode(gl, GL.GL_BACK);
        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);

        // TODO move to finishRendering()
        geomBuffer.unbind();
        
        // render caps when the tunnel is clipped
//        AsymetricGeomBuffer agBuffer = ((AsymetricGeomBuffer) geomBuffer);
//        List<ClipPlane> clipPlanes = clipPlaneManager.getStructureClipPlanes(agBuffer.tunnel.getStructure());
//        if (!clipPlanes.isEmpty()) {
//            Plane3f plane = new Plane3f(clipPlanes.get(0).getEquation());
//            List<List<Point3f>> contours = agBuffer.clippableMesh.generateCappings(plane);
//            if (contours != null && contours.size() > 0) {
//                renderCaps(gl, plane.n, contours);
//            }
//        }
    }

    @Override
    public void renderTransparent(GL4 gl, int backDepthTex) {
        if (!prepareRenderingImpl(gl, DEPTH_PEELING_TECHNIQUE, 0)) {
            return;
        }

        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);

        GLSLProgram program = GLSLUsableProgram.getCurrent();
        program.setUniform("backDepthTex", 0);

        renderImpl(gl);
    }

    @Override
    public void renderTransparent(GL4 gl, int backDepthTex, int frontDepthTex) {
        if (!prepareRenderingImpl(gl, DEPTH_PEELING_TECHNIQUE, 1)) {
            return;
        }

        gl.glActiveTexture(GL.GL_TEXTURE1);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, frontDepthTex);
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);

        GLSLProgram program = GLSLUsableProgram.getCurrent();
        program.setUniform("backDepthTex", 0);
        program.setUniform("frontDepthTex", 1);

        renderImpl(gl);
    }

    protected boolean prepareRenderingImpl(GL2GL3 gl, String techniqueName, int pass) {
        int keyframe = tunnel.getStructure().getCurrentKeyframe();

        geomBuffer = null;
        if (buffers.containsKey(tunnel)) {
            geomBuffer = buffers.get(tunnel).get(keyframe);
        }
        if (geomBuffer == null) {
            // the buffer is not computed yet
            return false;
        }

        if (!geomBuffer.hasGLBuffers()) {
            geomBuffer.generateGLBuffers(gl);
        }

        prepareRendering(gl, techniqueName, pass);
        
        return true;
    }

    private void renderImpl(GL2GL3 gl) {
        // setup OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();

        rs.setCullFaceEnabled(gl, false);

        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");
        boolean toon = false;/*RenderingOptionsPanelController.isToonShadingEnabled();*/
        gl.glUniform1i(unifLoc, toon ? 1 : 0);

        unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "alpha");
        gl.glUniform1f(unifLoc, MathUtilities.sqrt(renderableTunnel.getSurfaceOpacity()));

        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);
        
        // TODO remove
        geomBuffer.unbind();
    }

    /**
     * @deprecated Do not use in production code. Needs to be ported to modern GL first.
     */
    @Deprecated
    private void renderLegend(GL2 gl) {
        //zeroDepthProgram.use();
        int legendWidth = 100;
        int legendHeight = 20;
        int margin = 32;

        DisplayManager displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        GLJPanel panel = displayManager.getGLPanel(DisplayType.DEFAULT);

        gl.glMatrixMode(GL2.GL_MODELVIEW);
        gl.glPushMatrix();
        gl.glLoadIdentity();
        gl.glTranslatef(panel.getWidth() - margin - legendWidth, margin, -1);
        gl.glMatrixMode(GL2.GL_PROJECTION);
        gl.glPushMatrix();
        gl.glLoadIdentity();
        gl.glOrthof(0, panel.getWidth(), 0, panel.getHeight(), camera.getNearPlane(), camera.getFarPlane());
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glDisable(GL2.GL_CLIP_PLANE0);

        // DRAW HEATMAP LEGEND
        zeroDepthProgram.use();
        gl.glBegin(GL2.GL_QUADS);
        // from MIN to 0
        gl.glColor3f(0f, 0f, 1f);
        gl.glVertex3f(0, 0, 0);
        gl.glColor3f(1f, 1f, 1f);
        gl.glVertex3f(legendWidth / 2, 0, 0);
        gl.glColor3f(1f, 1f, 1f);
        gl.glVertex3f(legendWidth / 2, legendHeight, 0);
        gl.glColor3f(0f, 0f, 1f);
        gl.glVertex3f(0, legendHeight, 0);
        // from 0 to MAX
        gl.glColor3f(1f, 1f, 1f);
        gl.glVertex3f(legendWidth / 2, 0, 0);
        gl.glColor3f(1f, 0f, 0f);
        gl.glVertex3f(legendWidth, 0, 0);
        gl.glColor3f(1f, 0f, 0f);
        gl.glVertex3f(legendWidth, legendHeight, 0);
        gl.glColor3f(1f, 1f, 1f);
        gl.glVertex3f(legendWidth / 2, legendHeight, 0);
        gl.glEnd();

        // DRAW LABELS
        GLSLEmptyProgram.getInstance(gl).use();
        gl.glEnable(GL2.GL_ALPHA_TEST);
        gl.glDisable(GL2.GL_DEPTH_TEST);
        gl.glAlphaFunc(GL2.GL_GREATER, 0.25f);

        Font font = new Font(Font.DIALOG, Font.PLAIN, 11);
        TextRenderer renderer = new TextRenderer(font);
        renderer.beginRendering(panel.getWidth(), panel.getHeight());

        Rectangle2D bounds = renderer.getBounds(String.format("%.2f", controller.getEleMin()));
        renderer.draw(String.format("%.2f", controller.getEleMin()), panel.getWidth() - margin - legendWidth - (int) bounds.getCenterX(), margin - (int) bounds.getHeight() - 3);

        bounds = renderer.getBounds("0");
        renderer.draw("0", panel.getWidth() - margin - legendWidth / 2 - (int) bounds.getCenterX(), margin - (int) bounds.getHeight() - 3);

        bounds = renderer.getBounds(String.format("%.2f", controller.getEleMax()));
        renderer.draw(String.format("%.2f", controller.getEleMax()), panel.getWidth() - margin - (int) bounds.getCenterX(), margin - (int) bounds.getHeight() - 3);
        renderer.endRendering();

        gl.glDisable(GL2.GL_ALPHA_TEST);
        gl.glEnable(GL2.GL_DEPTH_TEST);

        gl.glMatrixMode(GL2.GL_PROJECTION);
        gl.glPopMatrix();
        gl.glMatrixMode(GL2.GL_MODELVIEW);
        gl.glPopMatrix();
    }

    /**
     * @deprecated Do not use in production code. Needs to be ported to modern GL first.
     */
    @Deprecated
    private void renderCaps(GL2 gl, Vector3f clipNormal, List<List<Point3f>> contours) {
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glDisable(GL2.GL_CLIP_PLANE0);

        GLSLEmptyProgram.getInstance(gl).use();

        // FIXME
//        Color color = tunnel.getColor();
//        gl.glColor3f(color.getR(), color.getG(), color.getB());

        GLUtessellator tessellator = GLU.gluNewTess();
        CapTessellatorCallback callback = new CapTessellatorCallback(gl);

        GLU.gluTessCallback(tessellator, GLU.GLU_TESS_VERTEX, callback);
        GLU.gluTessCallback(tessellator, GLU.GLU_TESS_BEGIN, callback);
        GLU.gluTessCallback(tessellator, GLU.GLU_TESS_END, callback);
        GLU.gluTessCallback(tessellator, GLU.GLU_TESS_ERROR, callback);

        GLU.gluTessNormal(tessellator, clipNormal.x, clipNormal.y, clipNormal.z);
        GLU.gluTessBeginPolygon(tessellator, null);

        for (List<Point3f> contour : contours) {
            GLU.gluTessBeginContour(tessellator);
            for (Point3f point : contour) {
                double coords[] = new double[3];
                coords[0] = point.x;
                coords[1] = point.y;
                coords[2] = point.z;
                GLU.gluTessVertex(tessellator, coords, 0, coords);
            }
            GLU.gluTessEndContour(tessellator);
        }

        GLU.gluTessEndPolygon(tessellator);
        GLU.gluDeleteTess(tessellator);
    }

    /**
     * @deprecated Do not use in production code. Needs to be ported to modern GL first.
     */
    @Deprecated
    private void renderCubes(GL2 gl) {
        // render top lewel grid borders
        MacroGrid grid = controller.getComputedGrid(tunnel, 0);
        if (grid != null) {
            renderWireCube(gl, grid.getMin(), grid.getMax(), 5);
            // render the borders of low level grids
            Point3f max = new Point3f();
            for (Point3f min : grid.points) {
//            for (MacroGridNode node : grid.getLowLevel()) {
                max.set(min.x + grid.LSMScellsize, min.y + grid.LSMScellsize, min.z + grid.LSMScellsize);

                renderWireCube(gl, min, max, 1f);
//                for (int i = 0; i < grid.getLeafSize().x; i++) {
//                    for (int j = 0; j < grid.getLeafSize().y; j++) {
//                        for (int k = 0; k < grid.getLeafSize().z; k++) {
//                            if (node.getValue() == Value.SOME) {
//                                min.set(node.getMin().x + i * grid.getCellSize(), node.getMin().y + j * grid.getCellSize(), node.getMin().z + k * grid.getCellSize());
//                                max.set(min.x + grid.getCellSize(), min.y + grid.getCellSize(), min.z + grid.getCellSize());
//                                renderWireCube(gl, min, max, 0.5f);
//                            }
//                            //renderPoint(gl, node.getCenter());
//                        }
//                    }
//                }
            }
            //renderPoints(gl, grid.getPoints());
        }
    }

    /**
     * @deprecated Do not use in production code. Needs to be ported to modern GL first.
     */
    @Deprecated
    private void renderWireCube(GL2 gl, Point3f min, Point3f max, float lineWidth) {
        gl.glLineWidth(lineWidth);
        gl.glBegin(GL2.GL_LINES);

        // all lines from MIN
        gl.glVertex3f(min.x, min.y, min.z);
        gl.glVertex3f(max.x, min.y, min.z);
        gl.glVertex3f(min.x, min.y, min.z);
        gl.glVertex3f(min.x, max.y, min.z);
        gl.glVertex3f(min.x, min.y, min.z);
        gl.glVertex3f(min.x, min.y, max.z);

        // all lines from MAX
        gl.glVertex3f(max.x, max.y, max.z);
        gl.glVertex3f(min.x, max.y, max.z);
        gl.glVertex3f(max.x, max.y, max.z);
        gl.glVertex3f(max.x, min.y, max.z);
        gl.glVertex3f(max.x, max.y, max.z);
        gl.glVertex3f(max.x, max.y, min.z);

        // all lines from (min,max,min)
        gl.glVertex3f(min.x, max.y, min.z);
        gl.glVertex3f(max.x, max.y, min.z);
        gl.glVertex3f(min.x, max.y, min.z);
        gl.glVertex3f(min.x, max.y, max.z);

        // all lines from (max,min,max)
        gl.glVertex3f(max.x, min.y, max.z);
        gl.glVertex3f(min.x, min.y, max.z);
        gl.glVertex3f(max.x, min.y, max.z);
        gl.glVertex3f(max.x, min.y, min.z);

        // the rest two vertical lines
        gl.glVertex3f(max.x, min.y, min.z);
        gl.glVertex3f(max.x, max.y, min.z);
        gl.glVertex3f(min.x, min.y, max.z);
        gl.glVertex3f(min.x, max.y, max.z);

        gl.glEnd();
        gl.glLineWidth(1);
    }

    /**
     * @deprecated Do not use in production code. Needs to be ported to modern GL first.
     */
    @Deprecated
    private void renderPoints(GL2 gl, Set<Point3f> points) {
        gl.glPointSize(5f);
        gl.glBegin(GL2.GL_POINTS);
        for (Point3f p : points) {
            gl.glVertex3f(p.x, p.y, p.z);
        }
        gl.glEnd();
        gl.glPointSize(1.0f);
    }

    /**
     * @deprecated Do not use in production code. Needs to be ported to modern GL first.
     */
    @Deprecated
    private void renderPoint(GL2 gl, Point3f point) {
        gl.glPointSize(10.0f);
        gl.glBegin(GL2.GL_POINTS);
        gl.glVertex3f(point.x, point.y, point.z);
        gl.glEnd();
        gl.glPointSize(1.0f);
    }

    /**
     * @deprecated Do not use in production code. Needs to be ported to modern GL first.
     */
    @Deprecated
    private void renderLines(GL2 gl, List<Segment3f> lines) {
        Point3f p0 = new Point3f();
        Point3f p1 = new Point3f();
        gl.glColor3f(1.0f, 0.0f, 0.0f);
        gl.glLineWidth(5.0f);
        gl.glBegin(GL2.GL_LINES);
        for (Segment3f line : lines) {
            line.getP0(p0);
            line.getP1(p1);
            gl.glVertex3f(p0.x, p0.y, p0.z);
            gl.glVertex3f(p1.x, p1.y, p1.z);
        }
        gl.glEnd();
        gl.glLineWidth(1.0f);
    }

    @Override
    public void similarityComputed(MacroGridSimilarityEvent event) {
    }

    @Override
    public void residueSimilarityComputed(MacroGridSimilarityEvent event) {
    }
}
