package cz.caver.renderer.display;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.log.Log;
import com.jogamp.opengl.GLAnimatorControl;
import com.jogamp.opengl.GLCapabilities;
import com.jogamp.opengl.GLContext;
import com.jogamp.opengl.GLException;
import com.jogamp.opengl.GLProfile;
import com.jogamp.opengl.awt.GLJPanel;
import com.jogamp.opengl.util.Animator;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.util.EnumMap;
import java.util.Map;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Controls displaying types, panels for displaying and cameras.
 *
 * @author Vilem Sustr <author11@nmanalyst.invalid>
 * @author Matus Kotry <author16@nmanalyst.invalid>
 * @author Igor Aleksandrowicz <author18@nmanalyst.invalid>
 * @author Michal Pavelka <author14@nmanalyst.invalid>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = DisplayManager.class)
@WorkspaceMember(uuid = "3da6b677-6ff1-4ef4-af9a-c60d8731ffcc", dependecies = {
    "cz.caver.renderer.RenderManager" // only to create visual effect when loading
})
public class DisplayManager implements WorkspaceListener {

    private final Log log = new Log(DisplayManager.class);
    
    private Map<DisplayType, GLJPanel> panels;
    private Map<DisplayType, Camera> cameras;
    private Map<DisplayType, GLAnimatorControl> animators;

    public static DisplayManager getDefault() {
        return Lookup.getDefault().lookup(DisplayManager.class);
    }
    
    public DisplayManager() {
        panels = new EnumMap<>(DisplayType.class);
        cameras = new EnumMap<>(DisplayType.class);
        animators = new EnumMap<>(DisplayType.class);

        // setup OpenGL, get max programmable version
        GLProfile profile;
        try {
            // for development purposes
//            profile = GLProfile.get(GLProfile.GL4);
            profile = GLProfile.getMaxProgrammableCore(true);
        } catch (GLException ex) {
            log.error("GLSL is not supported", ex);
            Dialogs.showErrorMessageDialog(
                    "<html>Your graphics card (or driver) does not support OpenGL 2.0."
                    + "<br>Application will be closed.", "OpenGL Error");
            // ends with dead-lock
//            LifecycleManager.getDefault().exit();
            System.exit(0);
            return;
        }
        
        // multisampling
        GLCapabilities capabilities = new GLCapabilities(profile);
        capabilities.setSampleBuffers(true);
        capabilities.setNumSamples(4);

        // the canvas is the widget that's drawn in the JFrame
        GLJPanel glPanel = new GLJPanel(capabilities);
        glPanel.setContextCreationFlags(GLContext.CTX_OPTION_DEBUG);
        
        // DEFAULT display type is set by default
        panels.put(DisplayType.DEFAULT, glPanel);
        cameras.put(DisplayType.DEFAULT, new Camera());
        animators.put(DisplayType.DEFAULT, new Animator(glPanel));

        System.setProperty("sun.awt.noerasebackground", "true");
    }

    public GLJPanel getGLPanel(DisplayType type) {
        return panels.get(type);
    }

    public Camera getCamera(DisplayType type) {
        return cameras.get(type);
    }

    public void setCamera(DisplayType type, Camera camera) {
        cameras.put(type, camera);
        display(type);
    }
    
    public GLAnimatorControl getAnimator(DisplayType type) {
        return animators.get(type);
    }

    public void display(DisplayType type) {
        GLJPanel canvas = panels.get(type);
        if (canvas != null && canvas.isValid()) {
            canvas.display();
        }
    }

    @Override
    public Object save(SaveContext context) {
        Camera camera = getCamera(DisplayType.DEFAULT);
        return camera;
    }

    @Override
    public void load(Object data, LoadContext context) {
        Camera storedCamera = (Camera) data;

        // xjurc: Reset sceny rusi ulozeni poloh struktur ve workspace
        //RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        //rm.resetScene(false);
        
        Camera camera = getCamera(DisplayType.DEFAULT);
        // xjurc: Byl ulozen aspekt podle otevrenych panelu, uzivatel nemusi
        // mit otevreny panel vpravo nebo muze mit nastavenu jinou sirku
        //camera.setAspect(storedCamera.getAspect());
        camera.setRotationMatrixTo(storedCamera.getRotationMatrix());
        camera.setCenterDistance(storedCamera.getCenterDistance());
        camera.compute();

        display(DisplayType.DEFAULT);
    }
        
}