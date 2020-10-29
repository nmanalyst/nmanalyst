package cz.caver.renderer.strategy.deprecated;

import cz.caver.controller.algorithm.tunnelVisualisation.AbstractTunnelGeometry;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;

/**
 * Strategy for channel surface rendering using the loop subdivision method.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class DynamicChannelTestStrategy extends StructureRenderingStrategy {

    /**
     * True if channel displayed by the set of points.
     */
    private boolean drawAsPoints = false;
    private float prevFrame = -1;
    private AbstractTunnelGeometry channelSurface;
    private Map<Integer, ColoredVertexBuffer> buffers;
    private Map<Integer, AbstractTunnelGeometry> surfaces;

    /**
     * Strategy for rendering channels using subdivision method.
     */
    public DynamicChannelTestStrategy() {
        buffers = new HashMap<>();
        surfaces = new HashMap<>();
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
    }

    /**
     * Attaches the proper shaders for subdivided channel rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/channelSubdivision.vert",
                "/resources/shaders/channelSubdivision.frag");
        
        return pg.getProgram(gl);
//        program = GLSLProgramGenerator.getEmptyProgram(gl);
    }

    /**
     * Rendering of batches of triangles (or points if drawAsPoints is true).
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        gl.glPointSize(4.0f);
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glEnableClientState(GL2.GL_COLOR_ARRAY);
//
//        prepareRendering(gl);
//        
//        float currFrame = structure.getCurrentFrame();
//
//        for (int tunnelID = 1; tunnelID < 2; tunnelID++) {
//            if (structure.isDynamic()) {
//                if ((int) currFrame != (int) prevFrame) { // new key frame
//
//
//
//                    TunnelSnapshot c1 = DynamicTunnelLoader.loadTestFrame((int) currFrame, tunnelID, structure);
//                    TunnelSnapshot c2 = DynamicTunnelLoader.loadTestFrame((int) (currFrame + 1) % structure.getSnapshotCount(), tunnelID, structure);
//
//                    if (c1 == null || c2 == null) {
//                        return;
//                    }
//
//                    List<Gate> g1 = new ArrayList<>();
//                    List<Gate> g2 = new ArrayList<>();
//                    for (int i = 0; i < c1.getGates().size(); i++) {
//                        g1.add(c1.getGate(i));
//                    }
//                    for (int i = 0; i < c2.getGates().size(); i++) {
//                        g2.add(c2.getGate(i));
//                    }
//
//                    geomBuffer = buffers.get(tunnelID);
//                    channelSurface = TriangularChannelGeometry.linearInterpolate(g1, g2, structure, (int) currFrame);
//                    surfaces.put(tunnelID, channelSurface);
//
////                Channel c1 = DynamicTunnelLoader.loadTestFrame((int)currFrame, structure.getStructure());
////                Channel c2 = DynamicTunnelLoader.loadTestFrame((int)(currFrame+1)%structure.getFrameCount(), structure.getStructure());
////                Channel c0 = DynamicTunnelLoader.loadTestFrame((int)(currFrame+structure.getFrameCount()-1)%structure.getFrameCount(), structure.getStructure());
////                Channel c3 = DynamicTunnelLoader.loadTestFrame((int)(currFrame+2)%structure.getFrameCount(), structure.getStructure());
////                List<Gate>[] gates = new List[4];
////                gates[0] = c0.getGates();
////                gates[1] = c1.getGates();
////                gates[2] = c2.getGates();
////                gates[3] = c3.getGates();
////                channelSurface = TriangularChannelGeometry.cubicInterpolate(gates, structure.getAtoms(), (int)currFrame);
//
//                    Mesh mesh = channelSurface.toTriangleMesh(getT(currFrame));//);0.49999952f
//                    //mesh = MeshUtilities.simplify(mesh, 0.5f);
//                    LoopSubdivision.SubdivideMesh(mesh, 2, true);
//                    MeshUtilities.generateNormals(mesh);
//                    ColoredVertexBuffer bfr;
//                    if (geomBuffer == null) {
//                        bfr = new ColoredVertexBuffer(mesh);
//                        buffers.put(tunnelID, bfr);
//                        geomBuffer = bfr;
//                    } else {
//                        bfr = (ColoredVertexBuffer) geomBuffer;
//                    }
//                    TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
//                    TunnelColorController tcc = Lookup.getDefault().lookup(TunnelColorController.class);
//                    if (tc.getActiveTunnels().size() > 0) {
//                        Tunnel tunnel = tc.getActiveTunnels().iterator().next();
//                        bfr.recolor(tunnel, (TunnelColorProfile) tcc.getColorProfile(this.getColoringGroupName(),tunnel));
//                    }
//                    bfr.generateGLBuffers(gl);
//                } else if (currFrame != prevFrame) {
//                    geomBuffer = buffers.get(tunnelID);
//                    channelSurface = surfaces.get(tunnelID);
//                    Mesh mesh = channelSurface.toTriangleMesh(getT(currFrame));
//                    //mesh = MeshUtilities.simplify(mesh, 0.5f);
//                    LoopSubdivision.SubdivideMesh(mesh, 2, true);
//                    MeshUtilities.generateNormals(mesh);
//
//                    ColoredVertexBuffer bfr = (ColoredVertexBuffer) geomBuffer;
//                    bfr.generateFromMesh(mesh);
//
//                    TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
//                    TunnelColorController tcc = Lookup.getDefault().lookup(TunnelColorController.class);
//                    if (tc.getActiveTunnels().size() > 0) {
//                        Tunnel tunnel = tc.getActiveTunnels().iterator().next();
//                        bfr.recolor(tunnel, (TunnelColorProfile) tcc.getColorProfile(this.getColoringGroupName(),tunnel));
//                    }
//                    bfr.generateGLBuffers(gl);
//                }
//            }
////            } else {
//////                if (geomBuffer == null) {
//////                    TunnelSnapshot c = DynamicTunnelLoader.loadTestFrame(0, 0, structure);
//////                    channelSurface = new HexagonalChannelGeometry(c.getGates(), structure /*.getAtoms()*/, 0);
//////                    Mesh mesh = channelSurface.toTriangleMesh(getT(currFrame));
//////                    //mesh = MeshUtilities.removeZeroWidthPolygons(mesh);
//////                    LoopSubdivision.SubdivideMesh(mesh, 3, true);
//////                    MeshUtilities.generateNormals(mesh);
//////                    ColoredVertexBuffer bfr = new ColoredVertexBuffer(mesh);
//////                    bfr.recolor(colorProfile);
//////                    bfr.generateGLBuffers(gl);
//////                    geomBuffer = bfr;
//////                }
////            }
//            // }
//
//
//
//            /*        Mesh mesh = new Mesh();
//             mesh.addVertex(new Vertex(5, 0, 0));
//             mesh.addVertex(new Vertex(0, 10, 0));
//             mesh.addVertex(new Vertex(10, 10, 0));
//             mesh.addVertex(new Vertex(4.8f, 4.8f, 0));
//             mesh.addVertex(new Vertex(5.4f, 4.6f, 0));
//             mesh.addVertex(new Vertex(5, 5.2f, 0));
//
//             mesh.addFace(new Face(0, 3, 1));
//             mesh.addFace(new Face(0, 4, 3));
//             mesh.addFace(new Face(0, 2, 4));
//             mesh.addFace(new Face(4, 2, 5));
//             mesh.addFace(new Face(5, 2, 1));
//             mesh.addFace(new Face(3, 5, 1));
//             mesh.addFace(new Face(3, 4, 5));
//
//             mesh = MeshUtilities.removeThinPolygons(mesh, 1);
//
//             geomBuffer = new DefaultGeomBuffer(mesh);
//             geomBuffer.generateGLBuffers(gl);*/
//
//            /*Mesh mesh = new Mesh();
//             mesh.addVertex(new Vertex(0,0,0));
//             for (int i = 0; i < 6; i++) {
//             mesh.addVertex(new Vertex((float)Math.sin(i*Math.PI/3f),(float)Math.cos(i*Math.PI/3f),0));
//             mesh.addFace(new Face(i+1, 0, (i+1)%6+1));
//             }
//             for (int i = 0; i < 6; i++) {
//             mesh.addVertex(new Vertex(5*(float)Math.sin(i*Math.PI/3f-Math.PI/6f),5*(float)Math.cos(i*Math.PI/3-Math.PI/6f),0));
//             mesh.addFace(new Face(i+1, i+7, (i+1)%6+7));
//             mesh.addFace(new Face(i+7, i+1, (i+5)%6+1));
//             }
//             mesh = MeshUtilities.simplify(mesh, 2f);
//             geomBuffer = new DefaultGeomBuffer(mesh);
//             geomBuffer.generateGLBuffers(gl);
//             System.out.println(mesh.getVertices().size());
//             System.out.println(mesh.getFaces().size()); */
//
//            geomBuffer.employGLBuffers(employNormals);
//
//            //gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_LINE);
//            gl.glLineWidth(2);
//            gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3,
//                    GL2.GL_UNSIGNED_INT, 0);
//            gl.glLineWidth(1);
//            gl.glDisable(GL2.GL_POINT_SMOOTH);
//            gl.glDisable(GL2.GL_BLEND);
//
//            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//            gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//        }
//        prevFrame = currFrame;
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glDisableClientState(GL2.GL_COLOR_ARRAY);
    }

    private float getT(float currFrame) {
        float t = currFrame - (int) currFrame;
        return t * t * t * (t * (t * 6 - 15) + 10);//t*t*(3-2*t); //1/(1f+(float)Math.exp(-t*12+6));
    }
}
