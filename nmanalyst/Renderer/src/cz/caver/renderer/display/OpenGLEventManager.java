package cz.caver.renderer.display;

import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLAutoDrawable;
import com.jogamp.opengl.GLDebugListener;
import com.jogamp.opengl.GLDebugMessage;
import com.jogamp.opengl.GLEventListener;
import com.jogamp.opengl.TraceGL2;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.objects.GLFactory;
import cz.caver.renderer.pipeline.Framebuffer;
import cz.caver.renderer.state.RenderState;
import java.io.FileNotFoundException;
import java.io.PrintStream;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * The controller for managing OpenGL events for the rendering scene.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = OpenGLEventManager.class)
public class OpenGLEventManager implements GLEventListener {

    public final static float NEAR_PLANE_DIST = 1f;
    public final static int DEPTH_FUNCTION = GL.GL_LEQUAL;

    /**
     * Display manager.
     */
    private DisplayManager dm;
    /**
     * Render manager.
     */
    private RenderManager rm;
    /**
     * Configuration.
     */
    private Configuration configuration;

    private boolean versionLogged = false;
    private static final Log log = new Log(OpenGLEventManager.class);

    // profile
    private long avgRenderTime = 0;
    private int renderCount = 0;
    // debug
    private PrintStream glLog;

    @Override
    public void init(GLAutoDrawable glad) {
        dm = Lookup.getDefault().lookup(DisplayManager.class);
        rm = Lookup.getDefault().lookup(RenderManager.class);
        configuration = Lookup.getDefault().lookup(Configuration.class);

        GL2GL3 gl = glad.getGL().getGL2GL3();
        gl.setSwapInterval(0);

        if (!versionLogged) {
            // print GL and GLSL info
            log.info("Initializing OpenGL:\n" + getGLInfo(gl));
            versionLogged = true;
        }

        // debug context xjurc
        glad.getContext().addGLDebugListener(new GLDebugListener() {
            @Override
            public void messageSent(GLDebugMessage message) {
                int type = message.getDbgType();
                if (type == GL2GL3.GL_DEBUG_TYPE_ERROR) {
                    log.error(message.getDbgMsg());
                } else if (/*type == GL2GL3.GL_DEBUG_TYPE_PERFORMANCE ||*/type == GL2GL3.GL_DEBUG_TYPE_UNDEFINED_BEHAVIOR) {
                    log.warn(message.getDbgMsg());
                } else {
                    // uncomment to trace GL
                    //log.trace(message.getDbgMsg());
                }
            }
        });

        Color bgColor = (Color) configuration.getParameter("BACKGROUND_COLOR");
        gl.glClearColor(bgColor.getR(), bgColor.getG(), bgColor.getB(), 0f);
//        gl.glShadeModel(GL2.GL_SMOOTH);

        // TODO a LightingManager could be introduced, setup OpenGL lighting
//        gl.glEnable(GL.GL_COLOR_MATERIAL);
//        gl.glColorMaterial(GL.GL_FRONT, GL.GL_AMBIENT_AND_DIFFUSE);
        float[] color = {.7f, .7f, .7f, 1f};
        float[] pos = {0f, 0f, 1f, 0f};
//        gl.glMaterialfv(GL.GL_FRONT, GL.GL_SPECULAR, color, 0);
//        gl.glMateriali(GL.GL_FRONT, GL.GL_SHININESS, 50);
//        gl.glEnable(GL.GL_LIGHTING);
//        gl.glLightfv(GL.GL_LIGHT0, GL.GL_DIFFUSE, color, 0);
//        gl.glLightfv(GL.GL_LIGHT0, GL.GL_POSITION, pos, 0);
//        gl.glEnable(GL.GL_LIGHT0);

        RenderState rs = new RenderState(gl);
        rs.setCullFaceEnabled(gl, true);
        rs.setDepthTestEnabled(gl, true);
        rs.getDepthTest().setFunc(gl, DEPTH_FUNCTION);

        // TODO move to pipeline, initialize render state manager
        RenderStateManager rsm = Lookup.getDefault().lookup(RenderStateManager.class);
        rsm.init(rs);

        rm.init(gl);
    }

    @Override
    public void dispose(GLAutoDrawable glad) {
        GL gl = glad.getGL();

        rm.invalidateAll();
        GLSLProgramGenerator.invalidate();

        GLFactory factory = GLFactory.getInstance(gl);
        factory.deleteAllObjects(gl);
        factory.removeInstance();
    }

    @Override
    public void display(GLAutoDrawable glad) {
        GL latestGL = glad.getGL();

        // Delete dead GL objects
        GLFactory factory = GLFactory.getInstance(latestGL);
        factory.deleteDeadObjects(latestGL);

        GL2GL3 gl = latestGL.getGL2GL3();

        int vao[] = new int[1];
        gl.glGetIntegerv(GL2GL3.GL_VERTEX_ARRAY_BINDING, vao, 0);

        gl.glUseProgram(0);

        // profile
        long elapsed = System.nanoTime();

        render(gl /*new DebugGL2(gl)*/);

        elapsed = System.nanoTime() - elapsed;
        avgRenderTime += elapsed;
        renderCount++;
        if (renderCount >= 8) {
//            log.trace(String.format("Avg render CPU time: %.2f ms", avgRenderTime / (float) renderCount / 1000000f));
            avgRenderTime = 0;
            renderCount = 0;
        }

        gl.glBindVertexArray(vao[0]);

        // Delete dead GL objects
        factory.deleteDeadObjects(latestGL);
    }

    public void render(GL2GL3 gl) {
        Camera camera = dm.getCamera(DisplayType.DEFAULT);

        // TODO update projection matrix on camera parameter change
        camera.updateProjectionMatrix();

        rm.render(gl);
    }

    @Override
    public void reshape(GLAutoDrawable glad, int x, int y, int width, int height) {
        GL2GL3 gl = glad.getGL().getGL2GL3();

        Framebuffer.getDefault(gl).reshape(gl, width, height);

        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        camera.setAspect((float) width / (float) height);

        gl.glViewport(0, 0, width, height);
        rm.reshape(gl, width, height);
    }

    public static void reportError(GL2GL3 gl) {
        int code = gl.glGetError();
        if (code != GL.GL_NO_ERROR) {
//            GLU glu = GLU.createGLU(gl);
//            log.error(glu.gluErrorString(code));
        }
    }

    private String getGLInfo(GL gl) {
        StringBuilder info = new StringBuilder();
        info.append("----------------------------------------------------\n");
        info.append("OpenGL version: ").append(gl.getContext().getGLVersion()).append("\n");
        info.append("GLSL version:   ").append(gl.getContext().getGLSLVersionString());
        info.append("----------------------------------------------------");
        return info.toString();
    }

    private GL2 getTraceGL(GL2 gl) {
        try {
            if (glLog == null) {
                DateFormat sdf = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss");
                glLog = new PrintStream("/home/xjurc/caver" + sdf.format(new Date()) + ".opengl.log");
            }
            return new TraceGL2(gl, glLog);
        } catch (FileNotFoundException ex) {
            throw new IllegalStateException(ex);
        }
    }

}
