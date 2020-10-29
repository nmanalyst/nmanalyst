package cz.caver.renderer.strategy.deprecated;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.utilities.MeshUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.controller.algorithm.loopsubdivision.AtomColoredVertex;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.buffer.AtomColoredVertexBuffer;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableTunnel;
import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import org.openide.util.Lookup;

/**
 *
 * @author xkotry
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class TunnelSubdivisionStrategy extends TunnelRenderingStrategy {

    private int subdivisionSteps;
    private int subdivisionStepsDynamics;
    private SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class);
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private Map<Tunnel, Integer> prevKeyframe = new HashMap<>();
    private Map<Tunnel, GeomBuffer> buffers = new HashMap<>();

    public TunnelSubdivisionStrategy(int subdivisionSteps, int subdivisionStepsDynamics) {
        this.subdivisionSteps = subdivisionSteps;
        this.subdivisionStepsDynamics = subdivisionStepsDynamics;
    }

    public void recolor(RenderableTunnel renderableTunnel) {
        if (buffers.containsKey(renderableTunnel.getTunnel())) {
            //((AtomColoredVertexBuffer) buffers.get(renderableTunnel.getTunnel())).recolor(colorProfile);
        }
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = buffers.get(tunnel);
        geomBuffer.generateGLBuffers(gl);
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
//        Structure structure = tunnel.getStructure();
//        if (structure == null) {
//            return;
//        }
//
//        if (structure.isDynamic() || !buffers.containsKey(tunnel)) {
//            List<TunnelSnapshot> tunnelsInSnapshot = tunnel.getTunnelsInSnapshot(structure.getNearestSnaphotId());
//            if (tunnelsInSnapshot.isEmpty()) {
//                return;
//            }
//            Mesh mesh = prepareMesh(structure, tunnelsInSnapshot.get(0));
//            for (int i = 1; i < tunnelsInSnapshot.size(); i++) {
//                mesh.join(prepareMesh(structure, tunnelsInSnapshot.get(i)));
//            }
//
//            if (!buffers.containsKey(tunnel)) {
//                AtomColoredVertexBuffer buffer = new AtomColoredVertexBuffer(mesh);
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
//        gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
//
//        gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_FILL);
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//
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

    private Mesh prepareMesh(Structure structure, TunnelSnapshot tsn) {
        // channel subdivision surface is computed
        if (tsn.getGates().isEmpty()) {
            System.err.println("ERROR: Chanel gates are not present.");
            return null;
        }
//        AbstractTunnelGeometry paths = new TriangularChannelGeometry(tsn.getGates(), structure.getAtoms(), structure.getNearestSnaphotId());
//        Mesh mesh = paths.toTriangleMesh(0);

        Mesh mesh = new Mesh();
        int i = 0;
        for (Gate gate : tsn.getGates()) {
            for (int v : gate.getVertices()) {
                Atom a = structure.getAtoms().get(v);
                mesh.addVertex(new AtomColoredVertex(a.getPosition(), a));
            }
            mesh.addFace(new Face(i, i + 1, i + 2));
            i += 3;
        }

        MeshUtilities.generateNormals(mesh);

//        if (!mesh.getVertices().isEmpty()) {
//            LoopSubdivision.SubdivideMesh(mesh, structure.isDynamic() ? subdivisionStepsDynamics : subdivisionSteps, true);
//        }
        return mesh;
    }
}
