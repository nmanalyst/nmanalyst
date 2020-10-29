package cz.caver.renderer.strategy;

import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.caversoft.clipplane.ClipPlane;
import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.math.utilities.MatrixConverter;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.util.awt.gl2es2.TextRenderer;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import java.awt.Font;
import java.awt.geom.Rectangle2D;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.renderer.util.GLUtils;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for displaying text for every atom.
 */
public class LabelingStrategy extends StructureRenderingStrategy {

    private static final int MIN_FONT_SIZE = 5;
    private static final int MAX_FONT_SIZE = 100;
    /**
     * Last font size. Custom font size for zooming.
     */
    private int lastFontSize;
    private TextRenderer textRenderer;
    private Font font;
    private DisplayManager displayManager;
    private Configuration configuration;

    public LabelingStrategy(Font font) {
        this.font = font;

        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        configuration = Lookup.getDefault().lookup(Configuration.class);

        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    private int getFontSize() {
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        
        Vector3f structureCenter = new Vector3f();
        structureCenter.sub(renderableStructure.getTranslation(), renderableStructure.getSceneCenter());
        
        Matrix4f cameraRotMat = new Matrix4f(camera.getRotationMatrix());
        cameraRotMat.transpose();
        cameraRotMat.transform(structureCenter);
        
        int fontSize = (int) (500f / Math.max(1, camera.getCenterDistance() - structureCenter.z));

        return Math.min(Math.max(fontSize, MIN_FONT_SIZE), MAX_FONT_SIZE);
    }

    @Override
    public void render(GL2GL3 gl) {
        int fontSize = getFontSize();
        if (lastFontSize != fontSize) {
            font = new Font(font.getName(), font.getStyle(), fontSize);
            lastFontSize = fontSize;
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

        float[] projectionArray = new float[16];
        
        // ziskani aktualnich matic
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Matrix4f modelMatrix = new Matrix4f(renderableStructure.getTransformation());
        Matrix4f viewMatrix = new Matrix4f(camera.getMatrix());
        Matrix4f projectionMatrix = new Matrix4f(camera.getProjectionMatrix());

        // TODO remove transposes Switch rows and columns
        modelMatrix.transpose();
        viewMatrix.transpose();
        viewMatrix.mul(modelMatrix);
        projectionMatrix.transpose();

        // vytvoreni ortograficke matice
        PMVMatrix orthoMatrix = new PMVMatrix();
        orthoMatrix.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
        orthoMatrix.glPushMatrix();
        orthoMatrix.glLoadIdentity();
        orthoMatrix.glOrthof(0, resX, 0, resY, camera.getNearPlane(), camera.getFarPlane());
        
        // matici je nutno upravit
        GLUtils.copy(orthoMatrix.glGetPMatrixf(), projectionArray);
        Matrix4f orthoProjectionMatrix = new Matrix4f(projectionArray);

        // musi se upravit 2 hodnoty
        orthoProjectionMatrix.setM22(1.0f);
        orthoProjectionMatrix.setM32(0.0f);

        float[] orthoMatrixValues = MatrixConverter.toFloatArray(orthoProjectionMatrix);
        orthoMatrix.glLoadMatrixf(orthoMatrixValues, 0);
        
        textRenderer.begin3DRendering(orthoMatrix);
        List<ClipPlane> clipPlanes = renderableStructure.getClipPlanes();

        Vector4f pos = new Vector4f();
        Vector4f worldPos = new Vector4f();
        Matrix4f structureWorldMat = new Matrix4f(renderableStructure.getTransformation());
        structureWorldMat.transpose();
        
        for (Atom atom : structure.getAtoms()) {
            pos.set(atom.getPosition());
            pos.w = 1f;
            // TODO we could transform clip plane equations instead of atom positions (small optimization)
            worldPos.set(pos);
            structureWorldMat.transform(worldPos);
            // test the atom center against all clip planes
            float threshold = -0.75f * Chemistry.getElementVDWRadius(atom);
            boolean isClipped = false;
            for (ClipPlane clipPlane : clipPlanes) {
                if (clipPlane.getEquation().dot(worldPos) < threshold) {
                    isClipped = true;
                    break;
                }
            }
            if (isClipped) {
                continue;
            }

            Color bgColor = (Color) configuration.getParameter("BACKGROUND_COLOR");

            Color color;
            if (renderableStructure.isRenderingStrategyActive(StructureRenderingType.STRUCTURE_VDW_AO)
                    || renderableStructure.isRenderingStrategyActive(StructureRenderingType.STRUCTURE_STICKS_AO)
                    || renderableStructure.isRenderingStrategyActive(StructureRenderingType.STRUCTURE_BSTICKS_AO)) {
                color = Color.BLACK;
            } else if (renderableStructure.getRenderingTypes().contains(StructureRenderingType.STRUCTURE_SURFACE)) {
                color = Color.WHITE;
                if (atom.getResidue().isSolvent()) {
                    color = new Color(Math.min(1, 1 - color.getR() + 0.2f), Math.min(1, 1 - color.getG() + 0.2f), Math.min(1, 1 - color.getB() + 0.2f));
                }
            } else {
                color = getAtomColor(atom);
                if (Color.areCloseColors(color, bgColor)) {
                    color = new Color(Math.min(1, 1 - color.getR() + 0.2f), Math.min(1, 1 - color.getG() + 0.2f), Math.min(1, 1 - color.getB() + 0.2f));
                }
            }

            /*if ((Color.pythDistSquared(color, bgColor) < 78400)) {
             color = Color.WHITE;
             } else {
             color = Color.BLACK;
             }*/

            textRenderer.setColor(color.toColor());

            viewMatrix.transform(pos);
            Vector3f shift = new Vector3f(pos.x, pos.y, pos.z);
            shift.normalize();
            shift.scale((.2f + Chemistry.getAtomType(atom.getElement()).getVDWRadius()));
            pos.x -= shift.x;
            pos.y -= shift.y;
            pos.z -= shift.z;
            projectionMatrix.transform(pos);

            Rectangle2D bounds = textRenderer.getBounds(atom.getName());

            float x = (float) (((pos.x / pos.w * .5f + .5f) * resX) - bounds.getWidth() * .5f);
            float y = (float) (((pos.y / pos.w * .5f + .5f) * resY) - bounds.getHeight() * .5f);
            float z = pos.z / pos.w;
            
            textRenderer.draw3D(atom.getName(), x, y, z, 1.0f);
        }
        textRenderer.end3DRendering();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        textRenderer = null;
    }
    
}
