package cz.caver.renderer.selection;

import cz.caver.renderer.renderable.Renderable;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.glu.GLU;
import com.jogamp.opengl.glu.GLUquadric;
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
public class RenderableSelectionSphere implements Renderable {
    
    private boolean visible;
    private Matrix4f matrix;
    private GLUquadric quadric;
    private GLU glu;
    
    private Vector3f position;
    private float radius;
    
    public RenderableSelectionSphere() {
        visible = true;
        matrix = new Matrix4f();
        matrix.setIdentity();
        glu = new GLU();
        quadric = null;
        
        position = new Vector3f();
        radius = 0.5f;
    }

    @Override
    public boolean isVisible() {
        return visible;
    }

    @Override
    public void setVisible(boolean visible) {
        this.visible = visible;
    }
    
    public void setMatrix(Matrix4f matrix) {
        this.matrix.set(matrix);
    }
    
    public void setPosition(Vector3f pos) {
        position.set(pos);
        transformationChanged();
    }
    
    public void setPosition(float x, float y, float z) {
        position.set(x, y, z);
        transformationChanged();
    }
    
    public void setRadius(float rad) {
        radius = rad;
        transformationChanged();
    }
    
    public void transformationChanged() {
        matrix.setIdentity();
        matrix.setTranslation(position);
        matrix.setScale(radius*2.0f);
        matrix.transpose();
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        float[] modelMatrix = MatrixConverter.toFloatArray(matrix);
//        gl.glMatrixMode(GL2.GL_MODELVIEW);
//        gl.glPushMatrix();
//        gl.glMultMatrixf(modelMatrix, 0);
//                
//        if(quadric == null) {
//            quadric = glu.gluNewQuadric();
//        }
//        
//        gl.glEnable(GL2.GL_CULL_FACE);
//        gl.glCullFace(GL2.GL_BACK);
//        gl.glFrontFace(GL2.GL_CCW);
//        
//        gl.glColor4f(0.0f, 0.0f, 1.0f, 0.3f);
//        glu.gluQuadricDrawStyle(quadric, GLU.GLU_FILL);
//        glu.gluSphere(quadric, 0.5, 64, 64);        
//        gl.glColor4f(0.0f, 0.0f, 1.0f, 1.0f);
//        glu.gluQuadricDrawStyle(quadric, GLU.GLU_SILHOUETTE);
//        glu.gluSphere(quadric, 0.5, 64, 64);  
//        gl.glPopMatrix();
    }
}
