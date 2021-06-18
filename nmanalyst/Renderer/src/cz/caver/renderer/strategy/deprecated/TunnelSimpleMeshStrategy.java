package cz.caver.renderer.strategy.deprecated;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.color.strategy.TunnelStructureColoringStrategy;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.controller.algorithm.loopsubdivision.LoopSubdivision;
import cz.caver.controller.algorithm.tunnelVisualisation.TunnelSpheresToMeshConverter;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableTunnel;
import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector4f;

/**
 * A simple mesh strategy.
 *
 * @author xkotry
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class TunnelSimpleMeshStrategy extends TunnelRenderingStrategy {

    private int sides;
    private int subdivisionSteps;
    private int subdivisionStepsDynamics;
    private int spheresSkippingDynamics;
    private boolean solid;
    private Map<Tunnel, GeomBuffer> buffers = new HashMap<>();

    public TunnelSimpleMeshStrategy(int sides, int subdivisionSteps,
            int subdivisionStepsDynamics, int spheresSkippingDynamics, boolean solid) {
        this.sides = sides;
        this.subdivisionSteps = subdivisionSteps;
        this.subdivisionStepsDynamics = subdivisionStepsDynamics;
        this.spheresSkippingDynamics = spheresSkippingDynamics;
        this.solid = solid;
        registerColorable(TunnelColoringGroup.SURFACE, ColoringGlobalType.TUNNEL);
    }

    @Override
    public void setTunnel(RenderableTunnel renderableTunnel) {
        super.setTunnel(renderableTunnel);
        if (renderableTunnel.isColorDirty(ColoringGlobalType.TUNNEL, this)
                || (renderableTunnel.isColorDirty(ColoringGlobalType.STRUCTURE, this) && colorProfile.getColoringStrategy() instanceof TunnelStructureColoringStrategy)) {
            recolor(renderableTunnel);
        }
    }

    public void recolor(RenderableTunnel renderableTunnel) {
        if (buffers.containsKey(renderableTunnel.getTunnel())) {
            ColoredVertexBuffer buffer = (ColoredVertexBuffer) buffers.get(renderableTunnel.getTunnel());
            
            List<Color> colors = colorProfile.getColors(buffer.getVertices(), tunnel);
            buffer.setColors(colors);
        }
        
        renderableTunnel.setColorDirty(ColoringGlobalType.TUNNEL, this, false);
        renderableTunnel.setColorDirty(ColoringGlobalType.STRUCTURE, this, false);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = buffers.get(tunnel);
        geomBuffer.generateGLBuffers(gl);
    }

    public Map<Tunnel, GeomBuffer> getGeomBuffers() {
        return buffers;
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/coloredSurface.vert",
                "/resources/shaders/coloredSurface.frag");
        
        return pg.getProgram(gl);
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        if (colorProfile == null) {
//            // color profile not computed yet
//            return;
//        }
//        Structure structure = tunnel.getStructure();
//        if (structure == null) {
//            return;
//        }
//
//        if (structure.isDynamic() || !buffers.containsKey(tunnel)) {
//            List<List<Vector4f>> spheresResult = TunnelSpheresInterpolation.calculateInterpolation(tunnel);
//            if (spheresResult == null) {
//                return;
//            }
//            Mesh mesh = prepareMesh(structure, spheresResult.get(0));
//            for (int i = 1; i < spheresResult.size(); i++) {
//                mesh = mesh.join(prepareMesh(structure, spheresResult.get(i)));
//            }
//
//            if (!buffers.containsKey(tunnel)) {
//                ColoredVertexBuffer buffer = new ColoredVertexBuffer(mesh);
//                buffers.put(tunnel, buffer);
//                recolor(renderableTunnel);
//                buffer.generateGLBuffers(gl);
//            } else {
//                DefaultGeomBuffer bfr = (DefaultGeomBuffer) buffers.get(tunnel);
//                bfr.generateFromMesh(mesh);
//                recolor(renderableTunnel);
//                bfr.generateGLBuffers(gl);
//            }
//        }
//
//        geomBuffer = buffers.get(tunnel);
//        if (geomBuffer == null) {
//            return;
//        }
//
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_COLOR_ARRAY);
//
//        super.prepareRendering(gl);
//
//        if (!solid) {
//            gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_POINT);
//        }
//
//        gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
//
//        gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_FILL);
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glDisableClientState(GL2.GL_COLOR_ARRAY);
    }

    /**
     * Deletes buffers and sets the gl to null.
     */
    @Override
    public void invalidateGeomBuffers() {
        for (GeomBuffer buffer : buffers.values()) {
            buffer.invalidateGLBuffers();
        }
        buffers.clear();
    }

    @Override
    public void removeTunnel(RenderableTunnel renderableTunnel) {
        GeomBuffer buf = buffers.get(renderableTunnel.getTunnel());
        if (buf != null) {
            buf.invalidateAndDeleteGLBuffers();
        }
        buffers.remove(renderableTunnel.getTunnel());
    }

    private Mesh prepareMesh(Structure structure, List<Vector4f> tunnelSpheres) {
        if (structure.isDynamic() && spheresSkippingDynamics > 0) {
            List<Vector4f> thinnedSpheres = new ArrayList<>();
            for (int i = 0; i < tunnelSpheres.size(); i++) {
                if (i % (spheresSkippingDynamics + 1) == 0) {
                    thinnedSpheres.add(tunnelSpheres.get(i));
                }
            }
            tunnelSpheres = thinnedSpheres;
        }

        Mesh mesh = TunnelSpheresToMeshConverter.convertToMesh(tunnelSpheres, sides);
        if (!mesh.getVertices().isEmpty()) {
            LoopSubdivision.SubdivideMesh(mesh, structure.isDynamic() ? subdivisionStepsDynamics : subdivisionSteps, true);
        }
        return mesh;
    }
}
