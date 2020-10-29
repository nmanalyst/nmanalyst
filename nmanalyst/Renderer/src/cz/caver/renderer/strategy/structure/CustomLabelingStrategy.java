package cz.caver.renderer.strategy.structure;

import com.caversoft.core.math.utilities.MatrixConverter;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.util.awt.gl2es2.TextRenderer;
import cz.caver.controller.labeling.CustomLabel;
import cz.caver.controller.labeling.CustomLabelingController;
import cz.caver.controller.labeling.CustomPointLabel;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import java.awt.Font;
import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.renderer.util.GLUtils;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for displaying text for every atom.
 * 
 * FIXME text renderer is recreated in each frame for screen texts.
 */
public class CustomLabelingStrategy extends StructureRenderingStrategy {
    
    private String fontName = "tahoma";
    private int fontStyle = 1;
    private DisplayManager displayManager = null;
    private CustomLabelingController labelingController;
    private Map<Object, TextRenderer> textRenderers = new IdentityHashMap<>();
    
    public CustomLabelingStrategy(String fontName, int fontStyle) {
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        labelingController = Lookup.getDefault().lookup(CustomLabelingController.class);
        
        this.fontName = fontName;
        this.fontStyle = fontStyle;
    }
    
    @Override
    public void render(GL2GL3 gl) {
        // get viewport size
        int[] viewport = new int[4];
        gl.glGetIntegerv(GL.GL_VIEWPORT, viewport, 0);
        
        int resX = viewport[2];
        int resY = viewport[3];
        
        float[] projectionArray = new float[16];

        // get camera
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        
        // get transformation matrices
        Matrix4f structureMat = new Matrix4f(renderableStructure.getTransformation());
        Matrix4f viewMat = new Matrix4f(camera.getMatrix());
        Matrix4f projectionMat = new Matrix4f(camera.getProjectionMatrix());

        // TODO remove when matrices corrected
        structureMat.transpose();
        viewMat.transpose();
        projectionMat.transpose();

        // get ortho projection
        PMVMatrix orthoMat = new PMVMatrix();
        orthoMat.glMatrixMode(PMVMatrix.GL_PROJECTION);
        orthoMat.glLoadIdentity();
        orthoMat.glOrthof(0, resX, 0, resY, camera.getNearPlane(), camera.getFarPlane());

        // matici je nutno upravit
        GLUtils.copy(orthoMat.glGetPMatrixf(), projectionArray);
        Matrix4f orthoProjectionMat = new Matrix4f(projectionArray);

        // musi se upravit 2 hodnoty
        orthoProjectionMat.m22 = 1.0f;
        orthoProjectionMat.m32 = 0.0f;
        
        float[] orthoMatValues = MatrixConverter.toFloatArray(orthoProjectionMat);
        orthoMat.glLoadMatrixf(orthoMatValues, 0);

        // remove all text renderers that aren't necessary
        Set<Object> toRemove = new HashSet<>();
        for (Object element : textRenderers.keySet()) {
            if (labelingController.getCustomLabel(element) == null) {
                toRemove.add(element);
            }
        }
        
        for (Object element : toRemove) {
            textRenderers.remove(element);
        }
        
        List<CustomLabel> labels = new ArrayList<>(labelingController.getCustomLabels());
        for (int i = labelingController.getCustomLabels().size() - 1; i >= 0; i--) {
            CustomLabel label = labels.get(i);
            if (!label.getStructure().equals(structure)) {
                continue;
            }

            Object key;
            if (label.getElement() != null) {
                key = label.getElement();
            } else {
                key = ((CustomPointLabel) label).getPoint();
            }

            if (!textRenderers.containsKey(key)) {
                Font font = new Font(fontName, fontStyle, label.getFontSize());
                TextRenderer textRenderer = new TextRenderer(font, 0.25f);
                textRenderer.setColor(label.getColor().toColor());
                textRenderers.put(key, textRenderer);
            }

            TextRenderer textRenderer = textRenderers.get(key);

            textRenderer.begin3DRendering(orthoMat);
            //ClipPlane clipPlane = renderableStructure.getClipPlane();
            //boolean testClipPlane = clipPlane != null && clipPlane.isActive();
            Vector3f v = new Vector3f();
            if (key instanceof Vector3f) {
                v = (Vector3f) key;
            } else {
                if (key instanceof Residue) {
                    v = StructureHelper.getCenter((Residue) key);
                } else if (key instanceof Atom) {
                    v = ((Atom) key).getPosition();
                }
            }
            Vector4f pos = new Vector4f(v.x, v.y, v.z, 1f);

            //test the clip plane against atom center
            //if (testClipPlane && clipPlane != null && clipPlane.getPlaneEquation().dot(pos) < 0f) {
            //    continue;
            //}
            structureMat.transform(pos);
            viewMat.transform(pos);
            Vector3f shift = new Vector3f(pos.x, pos.y, pos.z);
            
            shift.normalize();
            
            shift.scale(1.5f);
            pos.x -= shift.x;
            pos.y -= shift.y;
            pos.z -= shift.z;
            
            projectionMat.transform(pos);
            Rectangle2D bounds = textRenderer.getBounds(label.getText());
            float x = (float) (((pos.x / pos.w * .5f + .5f) * resX) - bounds.getWidth() * .5f);
            float y = (float) (((pos.y / pos.w * .5f + .5f) * resY) - bounds.getHeight() * .5f);
            float z = pos.z / pos.w;
            
            textRenderer.draw3D(label.getText(), x, y, z, 1.0f);
            
            textRenderer.end3DRendering();
        }

        // draw all custom text
        if (!labelingController.getCustomScreenTexts().isEmpty()) {
            Font font = new Font(fontName, fontStyle, 8);
            TextRenderer renderer = new TextRenderer(font, 0.25f);
            
            renderer.begin3DRendering(orthoMat);
            
            for (Map.Entry<Point, String> pair : labelingController.getCustomScreenTexts().entrySet()) {
                renderer.draw3D(pair.getValue(), pair.getKey().x, resY - pair.getKey().y, 0, 1.0f);
            }
            
            renderer.endRendering();
        }
    }
    
}
