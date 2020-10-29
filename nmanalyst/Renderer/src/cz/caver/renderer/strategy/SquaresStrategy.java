package cz.caver.renderer.strategy;

import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.caver.renderer.display.DisplayManager;
import com.jogamp.opengl.GL2GL3;
import org.openide.util.Lookup;

/**
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class SquaresStrategy extends StructureRenderingStrategy {
    
    private DisplayManager displayManager;
    
    public SquaresStrategy() {
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        transparent = true;
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        SquaresManager squaresManager = Lookup.getDefault().lookup(SquaresManager.class);
//        List<SquaresManager.Square> squares = squaresManager.getSquareList(structure);
//        if(squares == null) {
//            return;
//        }
//        
//        GLSLEmptyProgram.getInstance(gl).use();
//        
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        
//        gl.glDisable(GL2.GL_LIGHTING);
//        gl.glDisable(GL2.GL_CLIP_PLANE0);
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnable(GL2.GL_BLEND);
//        gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE_MINUS_SRC_ALPHA);
//        
//        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
//        squaresManager.sort(renderableStructure, camera);
//        
//        float[] modelviewArray = new float[16];
//        gl.glGetFloatv(GL2.GL_MODELVIEW_MATRIX, modelviewArray, 0);
//        Matrix4f viewMatrix = MatrixConverter.fromFloatArray(modelviewArray);
//        viewMatrix.transpose();
//        Matrix4f invViewMatrix = new Matrix4f(viewMatrix);
//        invViewMatrix.invert();
//        
//        Vector3f invXAxis = new Vector3f(1f, 0f, 0f);
//        Vector3f invYAxis = new Vector3f(0f, 1f, 0f);
//        invViewMatrix.transform(invXAxis);
//        invViewMatrix.transform(invYAxis);
//        
//        gl.glBegin(GL2.GL_QUADS);
//        for (SquaresManager.Square square: squares)
//        {
//            Vector3f position = square.getPosition();
//            Vector3f normal = square.getNormal();
//            Vector3f base0 = new Vector3f();
//            base0.cross(normal, invYAxis);
//            if(base0.lengthSquared() < .001f) {
//                base0.cross(normal, invXAxis);
//            }
//            base0.normalize();
//            Vector3f base1 = new Vector3f();
//            base1.cross(base0, normal);
//            base0.scale(square.getHalfSideLength());
//            base1.scale(square.getHalfSideLength());
//            
//            Vector3f rgb = square.getColor();
//            gl.glColor4f(rgb.x, rgb.y, rgb.z, square.getAlpha());
//            gl.glVertex3f(position.x + base0.x + base1.x, position.y + base0.y + base1.y, position.z + base0.z + base1.z);
//            gl.glVertex3f(position.x + base0.x - base1.x, position.y + base0.y - base1.y, position.z + base0.z - base1.z);
//            gl.glVertex3f(position.x - base0.x - base1.x, position.y - base0.y - base1.y, position.z - base0.z - base1.z);
//            gl.glVertex3f(position.x - base0.x + base1.x, position.y - base0.y + base1.y, position.z - base0.z + base1.z);
//        }
//        gl.glEnd();
//        
//        gl.glEnable(GL2.GL_LIGHTING);
//        gl.glDisable(GL2.GL_BLEND);
    }
    
}
