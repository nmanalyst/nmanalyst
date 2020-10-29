package cz.caver.renderer.strategy;

import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.util.awt.gl2es2.TextRenderer;
import cz.caver.controller.window.text.WindowTextController;
import cz.caver.controller.window.text.WindowTextObject;
import java.awt.Font;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;
import org.openide.util.Lookup;

/**
 * Strategy for displaying text for every atom.
 */
public class WindowTextStrategy extends StructureRenderingStrategy {

    private Map<String, TextRenderer> textRenderers = new HashMap<>();
    private WindowTextController windowTextController = Lookup.getDefault().lookup(WindowTextController.class);
    Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    private float lastRatio = 1f;

    @Override
    public void render(GL2GL3 gl) {
        // get viewport size
        int[] viewport = new int[4];
        gl.glGetIntegerv(GL.GL_VIEWPORT, viewport, 0);

        int resX = viewport[2];
        int resY = viewport[3];

        float ratio = ((float) resX / resY);

        for (WindowTextObject obj : windowTextController.getVisibleTextObjects()) {
            if (lastRatio != ratio) {
                textRenderers.remove(obj.getName());
            }

            if (!textRenderers.containsKey(obj.getName())) {
                Font font = new Font(obj.getFontName(), obj.getFontStyle(), obj.getFontSize());
                TextRenderer textRenderer = new TextRenderer(font, 0.25f);
                textRenderer.setSmoothing(true);

                textRenderers.put(obj.getName(), textRenderer);
            }

            TextRenderer textRenderer = textRenderers.get(obj.getName());

            // if the color of text and background color are similar, have to
            // invert the color            
            Color bckgC = (Color) configuration.getParameter("BACKGROUND_COLOR");
            Color objC = new Color(obj.getColor());

            if (Color.areCloseColors(bckgC, objC)) {
                textRenderer.setColor(Color.invert(objC).toColor());
            } else {
                textRenderer.setColor(objC.toColor());
            }

            // draw the text
            textRenderer.beginRendering(resX, resY);
            textRenderer.draw(obj.getText(), obj.getX(), resY - obj.getY() - 5);
            textRenderer.flush();
            textRenderer.endRendering();
        }

        lastRatio = ratio;
    }

    @Override
    public void invalidate() {
        super.invalidate();
    }
    
}
