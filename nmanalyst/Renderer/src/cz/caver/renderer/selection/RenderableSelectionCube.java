package cz.caver.renderer.selection;

import cz.caver.renderer.renderable.Renderable;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Michal Pavelka <author14@nmanalyst.invalid>
 * 
 * @deprecated Uses old fixed OpenGL pipeline. Must be rewritten to modern GL
 * before using. See <code>GeomBuffer</code>.
 */
@Deprecated
public class RenderableSelectionCube implements Renderable {

    private boolean visible;
    private Matrix4f matrix;
    private Vector3f position;
    private Vector3f rotation;
    private float scale;

    public RenderableSelectionCube() {
        visible = true;
        matrix = new Matrix4f();
        matrix.setIdentity();
        position = new Vector3f();
        rotation = new Vector3f();
        scale = 1.0f;
    }

    @Override
    public boolean isVisible() {
        return visible;
    }

    public void setPosition(float x, float y, float z) {
        position.set(x, y, z);
        transformationChanged();
    }

    public void setRotation(float x, float y, float z) {
        rotation.set(x, y, z);
        transformationChanged();
    }

    public void setScale(float s) {
        scale = s;
        transformationChanged();
    }

    public void transformationChanged() {
        Matrix4f m = new Matrix4f();
        matrix.setIdentity();
        m.setIdentity();
        m.setTranslation(position);
        matrix.mul(m);
        m.setIdentity();
        m.rotZ(rotation.z);
        matrix.mul(m);
        m.setIdentity();
        m.rotY(rotation.y);
        matrix.mul(m);
        m.setIdentity();
        m.rotX(rotation.x);
        matrix.mul(m);
        m.setIdentity();
        m.setScale(scale);
        matrix.mul(m);
        matrix.transpose();
    }

    @Override
    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        float[] modelMatrix = MatrixConverter.toFloatArray(matrix);
//        gl.glMatrixMode(GL2.GL_MODELVIEW);
//        gl.glPushMatrix();
//        gl.glMultMatrixf(modelMatrix, 0);
//
//        gl.glEnable(GL2.GL_CULL_FACE);
//        gl.glCullFace(GL2.GL_BACK);
//        gl.glFrontFace(GL2.GL_CW);
//
//        gl.glColor4f(0.0f, 0.0f, 1.0f, 0.3f);
//
//        gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_FILL);
//
//        gl.glBegin(GL2.GL_QUADS);
//        //front
//        gl.glVertex3f(-0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(0.5f, 0.5f, -0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, -0.5f);
//        //back
//        gl.glVertex3f(0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(-0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, 0.5f);
//        gl.glVertex3f(0.5f, 0.5f, 0.5f);
//        //right
//        gl.glVertex3f(0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(0.5f, 0.5f, 0.5f);
//        gl.glVertex3f(0.5f, 0.5f, -0.5f);
//        //left
//        gl.glVertex3f(-0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(-0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, -0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, 0.5f);
//        //top
//        gl.glVertex3f(-0.5f, 0.5f, -0.5f);
//        gl.glVertex3f(0.5f, 0.5f, -0.5f);
//        gl.glVertex3f(0.5f, 0.5f, 0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, 0.5f);
//        //bottom
//        gl.glVertex3f(-0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(-0.5f, -0.5f, -0.5f);
//        gl.glEnd();
//
//        gl.glColor4f(0.0f, 0.0f, 1.0f, 1.0f);
//
//        gl.glDisable(GL2.GL_CULL_FACE);
//
//        gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_LINE);
//
//        gl.glBegin(GL2.GL_QUADS);
//        //front
//        gl.glVertex3f(-0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(0.5f, 0.5f, -0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, -0.5f);
//        //back
//        gl.glVertex3f(0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(-0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, 0.5f);
//        gl.glVertex3f(0.5f, 0.5f, 0.5f);
//        //right
//        gl.glVertex3f(0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(0.5f, 0.5f, 0.5f);
//        gl.glVertex3f(0.5f, 0.5f, -0.5f);
//        //left
//        gl.glVertex3f(-0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(-0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, -0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, 0.5f);
//        //top
//        gl.glVertex3f(-0.5f, 0.5f, -0.5f);
//        gl.glVertex3f(0.5f, 0.5f, -0.5f);
//        gl.glVertex3f(0.5f, 0.5f, 0.5f);
//        gl.glVertex3f(-0.5f, 0.5f, 0.5f);
//        //bottom
//        gl.glVertex3f(-0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(0.5f, -0.5f, 0.5f);
//        gl.glVertex3f(0.5f, -0.5f, -0.5f);
//        gl.glVertex3f(-0.5f, -0.5f, -0.5f);
//        gl.glEnd();
//
//        gl.glPopMatrix();
    }
}
