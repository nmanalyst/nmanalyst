package cz.caver.renderer.strategy.deprecated;

import com.caversoft.color.Color;
import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.buffer.ColoredGeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.ArrayList;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering binding sites (octahedron on the binding site
 * position).
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class BindingSiteStrategy extends StructureRenderingStrategy {

    /**
     * Mesh representation of the binding site object.
     */
    private Mesh mesh;
    private List<Color> colorList = new ArrayList<>();
    private GLSLProgram programS;
    private int uniformColorLocation;

    public BindingSiteStrategy(float size) {
        float top[] = {0.0f, 0.5f * size, 0.0f};
        float bottom[] = {0.0f, -0.5f * size, 0.0f};
        float middle[] = {-0.5f * size, 0.0f, 0.0f,
            0.0f, 0.0f, -0.5f * size,
            0.5f * size, 0.0f, 0.0f,
            0.0f, 0.0f, 0.5f * size};

        /* OCTAHEDRON
         mesh = new Mesh();
         for (int i = 0; i < 8; i++) {
         Vertex vert1 = new Vertex();
         Vertex vert2 = new Vertex();
         Vertex vert3 = new Vertex();
         if (i < 4) {
         vert1.x = top[0];
         vert1.y = top[1];
         vert1.z = top[2];
         vert2.x = middle[((i + 1) % 4) * 3 + 0];
         vert2.y = middle[((i + 1) % 4) * 3 + 1];
         vert2.z = middle[((i + 1) % 4) * 3 + 2];
         vert3.x = middle[(i % 4) * 3 + 0];
         vert3.y = middle[(i % 4) * 3 + 1];
         vert3.z = middle[(i % 4) * 3 + 2];
         } else {
         vert1.x = bottom[0];
         vert1.y = bottom[1];
         vert1.z = bottom[2];
         vert2.x = middle[(i % 4) * 3 + 0];
         vert2.y = middle[(i % 4) * 3 + 1];
         vert2.z = middle[(i % 4) * 3 + 2];
         vert3.x = middle[((i + 1) % 4) * 3 + 0];
         vert3.y = middle[((i + 1) % 4) * 3 + 1];
         vert3.z = middle[((i + 1) % 4) * 3 + 2];
         }

         vert1.nx = vert2.nx = vert3.nx = i % 4 == 0 || i % 4 == 3 ? -1.0f : 1.0f;
         vert1.ny = vert2.ny = vert3.ny = i < 4 ? 1.0f : -1.0f;
         vert1.nz = vert2.nz = vert3.nz = i % 4 > 1 ? 1.0f : -1.0f;

         mesh.addVertex(vert1);
         mesh.addVertex(vert2);
         mesh.addVertex(vert3);
         mesh.addFace(new Face(i * 3, i * 3 + 1, i * 3 + 2));
         }
         */
        // CROSS
        mesh = new Mesh(true);
        mesh.addVertex(new Vertex(new Vector3f(top[0], top[1], top[2])));
        mesh.addVertex(new Vertex(new Vector3f(bottom[0], bottom[1], bottom[2])));
        mesh.addVertex(new Vertex(new Vector3f(middle[0], middle[1], middle[2])));
        mesh.addVertex(new Vertex(new Vector3f(middle[6], middle[7], middle[8])));
        mesh.addVertex(new Vertex(new Vector3f(middle[3], middle[4], middle[5])));
        mesh.addVertex(new Vertex(new Vector3f(middle[9], middle[10], middle[11])));
        mesh.addFace(new Face(0, 1, 0));
        mesh.addFace(new Face(2, 3, 0));
        mesh.addFace(new Face(4, 5, 0));
        employNormals = false;
        transparent = true;

        Color color = Lookup.getDefault().lookup(SettingsController.class).getBindingSiteColor();
        for (int i = 0; i < 6; i++) {
            colorList.add(color);
        }
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        if (geomBuffer == null) {
            ColoredGeomBuffer cbfr = new ColoredGeomBuffer(mesh);
            cbfr.setColors(colorList);
            geomBuffer = cbfr;
            geomBuffer.generateGLBuffers(gl);
        }
    }

    /**
     * Attaches the proper shaders for binding site rendering. Custom shader is
     * only required in octahedron mode.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        // FIXME generate effect instead of keeping additional shader
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/zeroDepth.vert",
                "/resources/shaders/bindingSiteSolid.frag");
        programS = pg.getProgram(gl);
        
        pg = new GLSLProgramGenerator("/resources/shaders/zeroDepth.vert", "/resources/shaders/zeroDepthTransparent.frag");
        
        return pg.getProgram(gl);
    }

    /**
     * Rendering of binding site.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        super.prepareRendering(gl);
//        SiteController siteController = Lookup.getDefault().lookup(SiteController.class);
//
//        if (siteController.getCurrentSite() == null) {
//            return;
//        }
//
//        Vector3f position = siteController.getCurrentSite().getPosition();
//
//        gl.glMatrixMode(GL2.GL_MODELVIEW);
//        gl.glPushMatrix();
//        gl.glTranslatef(position.x, position.y, position.z);
//
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glEnableClientState(GL2.GL_COLOR_ARRAY);
//        //gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//
//        geomBuffer.employGLBuffers(employNormals);
//        // OCTAHEDRON
////        gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3,
////                GL2.GL_UNSIGNED_INT, 0);
//
//        // LINES
//        gl.glLineWidth(3);
//
//        gl.glEnable(GL2.GL_BLEND);
//
//        gl.glDrawElements(GL2.GL_LINES, geomBuffer.getFacetsCount() * 2,GL2.GL_UNSIGNED_INT, 0);
//
//        gl.glDisable(GL2.GL_BLEND);
//
//        programS.use();
//        gl.glDrawElements(GL2.GL_LINES, geomBuffer.getFacetsCount() * 2,GL2.GL_UNSIGNED_INT, 0);
//
//        gl.glLineWidth(1);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_COLOR_ARRAY);
//        //gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//
//        gl.glPopMatrix();
    }
}
