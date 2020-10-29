package cz.caver.renderer;

import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.math.utilities.MathUtilities;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.renderable.RenderableStructure;
import java.util.Collection;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Calculates the optimal start and end of the fog according to position of all
 * structures on the scene. <<singleton>>
 */
@ServiceProvider(service = FogManager.class)
public class FogManager {

    private DisplayManager displayManager;
    private SettingsController settingsController;
    private Configuration configuration;
    /**
     * Maximum possible fog intensity.
     */
    private static final float MAX_FOG_INTENSITY = 0.99f;
    /**
     * Miminum posible distance of camera where fog can start.
     */
    public static final float START_LIMIT = 0.5f;
    /**
     * Miminum posible distance of camera where fog can end.
     */
    public static final float END_LIMIT = 1f;
    /**
     * This constant can be used to move the start of the fog little further
     * (according to size of the nearest structure in the scene).
     */
    public static final float START_OFFSET = 0.4f;
    /**
     * This constant can be used to move the end of the fog little closer
     * (according to size of the farthest structure in the scene).
     */
    public static final float END_OFFSET = 0.2f;
    /**
     * Constants that are used to cut off the fog when the camera is inside a
     * structure.
     */
    private static final float RADIUS_SCALE_INSIDE = 0.65f;
    private static final float RADIUS_SCALE_CUTOFF = 0.5f;

    private final Vector4f color = new Vector4f();
    private float density;
    private float start;
    private float end;
    
    public FogManager() {
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        configuration = Lookup.getDefault().lookup(Configuration.class);
    }

    public Vector4f getColor() {
        return color;
    }

    public float getDensity() {
        return density;
    }

    public float getStart() {
        return start;
    }

    public float getEnd() {
        return end;
    }

    public void updateFog(GL2GL3 gl) {
        RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
        Collection<RenderableStructure> structures = renderManager.getRenderableStructures();
        if (structures.isEmpty()) {
            return;
        }
        if (!settingsController.isFogEnabled()) {
            density = 0;
            return;
        }

        // set fog color to background color
        Color bgColor = (Color) configuration.getParameter("BACKGROUND_COLOR");
        float[] fogColor = new float[] { bgColor.getR(), bgColor.getG(), bgColor.getB(), 0f };
        color.set(fogColor);
        
        start = Float.MAX_VALUE;
        end = -Float.MAX_VALUE;

        // adaptivny vypocet startu a endu hmly
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        for (RenderableStructure struct : structures) {
            if (!struct.isVisible()) {
                // do not take into account invisible structures
                continue;
            }
            
            Vector3f center = new Vector3f(struct.getTranslation()); // (relativna) poloha molekuly
            center.sub(struct.getSceneCenter());
            center.sub(camera.getInvZPos()); // vektor kamera->molekula
            float dist = center.length(); // vzdialenost od kamery
            float r = struct.getBoundingBox().getRadius(); // polomer bounding sphere
            if (dist < RADIUS_SCALE_INSIDE * r) {
                // we are inside of a structure, turn fog off
                float t = MathUtilities.smoothstep(RADIUS_SCALE_CUTOFF * r, RADIUS_SCALE_INSIDE * r, dist);
                density = (0.5f + 0.5f * t) * MAX_FOG_INTENSITY;
                // set fog start and end according to this structure
                start = dist - r * (1 - START_OFFSET);
                end = dist + r * (1 - END_OFFSET);
                return;
            }
            
            // adapt fog start and end to all structures
            if (dist - r * (1 - START_OFFSET) < start) {
                start = dist - r * (1 - START_OFFSET);
            }
            if (dist + r * (1 - END_OFFSET) > end) {
                end = dist + r * (1 - END_OFFSET);
            }
        }

        if (start < START_LIMIT) {
            start = START_LIMIT;
        }
        if (end < END_LIMIT) {
            end = END_LIMIT;
        }
        
        density = MAX_FOG_INTENSITY;
    }
    
}
