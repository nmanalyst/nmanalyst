package cz.caver.renderer.selection;

import com.caversoft.core.math.geometry.utilities.Ray;
import cz.caver.renderer.renderable.Renderable;
import java.util.HashSet;
import java.util.Set;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Matrix4f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * 
 * @deprecated Uses old fixed OpenGL pipeline. Must be rewritten to modern GL
 * before using. See <code>GeomBuffer</code>.
 */
@Deprecated
public class RayRenderer implements Renderable {

    private Set<Ray> rays = new HashSet<>();
    private boolean visible = true;
    private Matrix4f mat = null;

    public RayRenderer() {
    }

    public RayRenderer(Matrix4f mat) {
        this.mat = mat;
    }
    
    public void setTransformation(Matrix4f mat) {
        this.mat = new Matrix4f(mat);        
        this.mat.invert();
        this.mat.transpose();
    }

    @Override
    public boolean isVisible() {
        return visible;
    }

    @Override
    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public void clear() {
        this.rays.clear();
    }

    public void add(Ray ray) {
        rays.add(ray);
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        gl.glColor4f(0.0f, 0.0f, 1.0f, 1.0f);
//        gl.glBegin(GL2.GL_LINES);
//
//        float mult = 500;
//
//        for (Ray ray : rays) {
//            Vector3f o = ((SelectionRay)ray).getOriginalPosition();
//            Vector3f d = ((SelectionRay)ray).getOriginalDirection();
//            
//            Vector3f e = new Vector3f(o);
//            e.x += d.x * mult;
//            e.y += d.y * mult;
//            e.z += d.z * mult;
//
//            gl.glVertex3f(o.x, o.y, o.z);
//            gl.glVertex3f(e.x, e.y, e.z);
//        }
//
//        gl.glEnd();
    }
}
