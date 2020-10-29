package cz.caver.renderer.selection;

import com.caversoft.core.math.geometry.Plane;
import cz.caver.renderer.renderable.Renderable;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * 
 * @deprecated Uses old fixed OpenGL pipeline. Must be rewritten to modern GL
 * before using. See <code>GeomBuffer</code>.
 */
@Deprecated
public class RenderableSelectionBox implements Renderable {

    private boolean visible;
    private Matrix4f matrix;
    private Vector3f position;
    private Vector3f rotation;
    private float scale;
    private float width = 1, height = 1, depth = 1;
    
    public RenderableSelectionBox() {
        visible = true;
        matrix = new Matrix4f();
        matrix.setIdentity();
        position = new Vector3f();
        rotation = new Vector3f();
        scale = 1.0f;               
    }
    
    public void update(Cube cube) {
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        Vector3f center = new Vector3f();                
        for(Plane plane : cube.getPlanes()) {
            Vector3f c = plane.getCenter();
            center.add(c);
            
            minX = Math.min(minX, c.x);
            minY = Math.min(minY, c.y);
            minZ = Math.min(minZ, c.z);
            
            maxX = Math.max(maxX, c.x);
            maxY = Math.max(maxY, c.y);
            maxZ = Math.max(maxZ, c.z);
        }
        center.scale(1f / cube.getPlanes().length);
        
        this.width = maxX - minX;
        this.height = maxY - minY;
        this.depth = maxZ - minZ;
    }

    @Override
    public boolean isVisible() {
        return visible;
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
        //m.setIdentity();
        //m.setScale(scale);
        //matrix.mul(m);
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
//        float dX = width / 2;
//        float dY = height / 2;
//        float dZ = depth / 2;
//        
//        gl.glBegin(GL2.GL_QUADS);
//        //front
//        gl.glVertex3f(-dX, -dY, -dZ);
//        gl.glVertex3f(dX, -dY, -dZ);
//        gl.glVertex3f(dX, dY, -dZ);
//        gl.glVertex3f(-dX, dY, -dZ);
//        //back
//        gl.glVertex3f(dX, -dY, dZ);
//        gl.glVertex3f(-dX, -dY, dZ);
//        gl.glVertex3f(-dX, dY, dZ);
//        gl.glVertex3f(dX, dY, dZ);
//        //right
//        gl.glVertex3f(dX, -dY, -dZ);
//        gl.glVertex3f(dX, -dY, dZ);
//        gl.glVertex3f(dX, dY, dZ);
//        gl.glVertex3f(dX, dY, -dZ);
//        //left
//        gl.glVertex3f(-dX, -dY, dZ);
//        gl.glVertex3f(-dX, -dY, -dZ);
//        gl.glVertex3f(-dX, dY, -dZ);
//        gl.glVertex3f(-dX, dY, dZ);
//        //top
//        gl.glVertex3f(-dX, dY, -dZ);
//        gl.glVertex3f(dX, dY, -dZ);
//        gl.glVertex3f(dX, dY, dZ);
//        gl.glVertex3f(-dX, dY, dZ);
//        //bottom
//        gl.glVertex3f(-dX, -dY, dZ);
//        gl.glVertex3f(dX, -dY, dZ);
//        gl.glVertex3f(dX, -dY, -dZ);
//        gl.glVertex3f(-dX, -dY, -dZ);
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
//        gl.glVertex3f(-dX, -dY, -dZ);
//        gl.glVertex3f(dX, -dY, -dZ);
//        gl.glVertex3f(dX, dY, -dZ);
//        gl.glVertex3f(-dX, dY, -dZ);
//        //back
//        gl.glVertex3f(dX, -dY, dZ);
//        gl.glVertex3f(-dX, -dY, dZ);
//        gl.glVertex3f(-dX, dY, dZ);
//        gl.glVertex3f(dX, dY, dZ);
//        //right
//        gl.glVertex3f(dX, -dY, -dZ);
//        gl.glVertex3f(dX, -dY, dZ);
//        gl.glVertex3f(dX, dY, dZ);
//        gl.glVertex3f(dX, dY, -dZ);
//        //left
//        gl.glVertex3f(-dX, -dY, dZ);
//        gl.glVertex3f(-dX, -dY, -dZ);
//        gl.glVertex3f(-dX, dY, -dZ);
//        gl.glVertex3f(-dX, dY, dZ);
//        //top
//        gl.glVertex3f(-dX, dY, -dZ);
//        gl.glVertex3f(dX, dY, -dZ);
//        gl.glVertex3f(dX, dY, dZ);
//        gl.glVertex3f(-dX, dY, dZ);
//        //bottom
//        gl.glVertex3f(-dX, -dY, dZ);
//        gl.glVertex3f(dX, -dY, dZ);
//        gl.glVertex3f(dX, -dY, -dZ);
//        gl.glVertex3f(-dX, -dY, -dZ);
//        gl.glEnd();
//
//        gl.glPopMatrix();
    }
}
