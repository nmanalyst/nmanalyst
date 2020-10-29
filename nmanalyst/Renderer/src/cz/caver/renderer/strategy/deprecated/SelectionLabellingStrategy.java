package cz.caver.renderer.strategy.deprecated;

import cz.caver.renderer.strategy.selection.SelectionRenderingStrategy;
import com.jogamp.opengl.util.awt.TextRenderer;
import java.awt.Font;
import com.jogamp.opengl.GL2GL3;

/**
 * Strategy for displaying text for every atom.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class SelectionLabellingStrategy extends SelectionRenderingStrategy {

    private TextRenderer textRenderer;
    private Font font;

    public SelectionLabellingStrategy(Font font) {
        this.font = font;
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        //RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
//
//        if (textRenderer == null) {
//            textRenderer = new TextRenderer(font);
//        }
//
//        GLSLEmptyProgram.getInstance(gl).use();
//
//        int[] viewport = new int[4];
//        gl.glGetIntegerv(GL2.GL_VIEWPORT, viewport, 0);
//
//        int resX = viewport[2];
//        int resY = viewport[3];
//
//        float[] modelviewArray = new float[16];
//        float[] projectionArray = new float[16];
//
//        gl.glGetFloatv(GL2.GL_MODELVIEW_MATRIX, modelviewArray, 0);
//        gl.glGetFloatv(GL2.GL_PROJECTION_MATRIX, projectionArray, 0);
//
//        //Ziskani aktualnich matic
//        Matrix4f viewMatrix = MatrixConverter.fromFloatArray(modelviewArray);
//        Matrix4f projectionMatrix = MatrixConverter.fromFloatArray(projectionArray);
//        //Matrix4f viewProjectionMatrix = new Matrix4f(viewMatrix);
//        //viewProjectionMatrix.mul(projectionMatrix);
//
//        viewMatrix.transpose();
//        projectionMatrix.transpose();
//        //viewProjectionMatrix.transpose();
//
//        //Povoleni a nastaveni alpha testu
//        gl.glEnable(GL2.GL_ALPHA_TEST);
//        gl.glAlphaFunc(GL2.GL_GREATER, 0.25f);
//
//        gl.glMatrixMode(GL2.GL_MODELVIEW);
//        gl.glPushMatrix();
//        gl.glLoadIdentity();
//
//        //Vytvoreni ortograficke matice
//        gl.glMatrixMode(GL2.GL_PROJECTION);
//        gl.glPushMatrix();
//        gl.glLoadIdentity();
//        DisplayManager displayManager = Lookup.getDefault().lookup(DisplayManager.class);
//        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
//        //gl.glOrthof(0, resX, 0, resY, 1.0f, 1000.0f);
//        gl.glOrthof(0, resX, 0, resY, camera.getNearPlane(), camera.getFarPlane());
//
//        //Matici je nutno upravit, ziskame ji z OGL
//        gl.glGetFloatv(GL2.GL_PROJECTION_MATRIX, projectionArray, 0);
//        Matrix4f orthoProjectionMatrix = ((MatrixConverter.fromFloatArray(projectionArray)));
//
//        //Musi se upravit 2 hodnoty
//        orthoProjectionMatrix.setM22(1f);
//        orthoProjectionMatrix.setM32(0f);
//
//        float[] orthoMatrix = MatrixConverter.toFloatArray(orthoProjectionMatrix);
//
//        //Nahrajeme zpet do OGL
//        gl.glLoadMatrixf(orthoMatrix, 0);
//
//        //float maxRadiusScale = renderableStructure.getMaxAtomRadiusScale();
//        //small radii - use atoms' colors
//        //boolean useAtomColor = maxRadiusScale < .3f;
//
//        textRenderer.begin3DRendering();
//        for (Atom atom : structureSelection.getAtoms()) {
//            //Color color = colorProfile.getColor(atom);
//            Color color = colorProfile.getColor(SelectionColorController.uniformColoringType, structureSelection.getGlobalSelection().getId());
//            //if(!useAtomColor) {
//            //if ((DefaultColors.pythDist(acolor, Color.BLACK) < 280) && (acolor.getGreen() < 180)) {
//            //sqrt is very slow
//            if ((Color.pythDistSquared(color, Color.BLACK) < 280 * 280) && (color.getGreen() < 180 * 180)) {
//                color = Color.WHITE;
//            } else {
//                color = Color.BLACK;
//            }
//            //}
//            textRenderer.setColor(color.toColor());
//
//            Vector4f pos = new Vector4f(atom.getPosition().x, atom.getPosition().y, atom.getPosition().z, 1f);
//            viewMatrix.transform(pos);
//            Vector3f shift = new Vector3f(pos.x, pos.y, pos.z);
//            shift.normalize();
//            shift.scale((.2f + Chemistry.getAtomType(atom.getElement()).getVDWRadius()));
//            pos.x -= shift.x;
//            pos.y -= shift.y;
//            pos.z -= shift.z;
//            projectionMatrix.transform(pos);
//
//            Rectangle2D bounds = textRenderer.getBounds(atom.getName());
//
//            int x = (int) (((pos.x / pos.w * .5f + .5f) * resX) - bounds.getWidth() * .5f);
//            int y = (int) (((pos.y / pos.w * .5f + .5f) * resY) - bounds.getHeight() * .5f);
//            float z = pos.z / pos.w;
//
//            textRenderer.draw3D(atom.getName(), x, y, z, 1.0f);
//        }
//        textRenderer.end3DRendering();
//
//        gl.glMatrixMode(GL2.GL_PROJECTION);
//        gl.glPopMatrix();
//        gl.glMatrixMode(GL2.GL_MODELVIEW);
//        gl.glPopMatrix();
//
//        gl.glDisable(GL2.GL_ALPHA_TEST);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        textRenderer = null;
    }
}
