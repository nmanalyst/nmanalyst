package cz.caver.renderer.strategy.deprecated;

import cz.caver.controller.algorithm.lsms.LevelSetSurface;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.marchingcubes.MarchingCubes;
import com.caversoft.core.math.geometry.Mesh;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector4f;

/**
 *
 * @author Matúš
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class SphereSurfaceStrategy extends StructureRenderingStrategy {
    private int subdivision;
    private int smoothness;
    private float probeSize;
    
    private Mesh mesh;

    public SphereSurfaceStrategy(int subdivision, int smoothness, float probeSize) {
        this.subdivision = subdivision;
        this.smoothness = smoothness;
        this.probeSize = probeSize;
    }
    
    public void computeSurface(List<Vector4f> spheres) {
        this.computeSurface(spheres, subdivision);
    }
    
    public Mesh computeSurface(List<Vector4f> spheres, int subdiv) {
        LevelSetSurface surface = new LevelSetSurface(150, 0.9f, spheres, LevelSetSurfaceMode.STRUCTURE, null);
        MarchingCubes mc = new MarchingCubes(surface.getResult(), smoothness);
        mesh = mc.generateMesh(surface.getCellSize(), surface.getMinXYZ());
        invalidateGeomBuffers();
        
        return mesh;
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/basic.vert", 
                "/resources/shaders/basic.frag");
        return pg.getProgram(gl);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new DefaultGeomBuffer(mesh);
        geomBuffer.generateGLBuffers(gl);
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        if (mesh == null) {
//            return;
//        }
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glDisable(GL2.GL_CULL_FACE);
//        
//        super.prepareRendering(gl);
//
//        gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
    }
    
}
