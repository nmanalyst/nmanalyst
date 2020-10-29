package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.Structure;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import cz.caver.nma.NMAController;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import geometry.primitives.Point;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Strategy for rendering correlation lines.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class VoronoiStrategy extends StructureRenderingStrategy implements NMAVoronoiListener {

    private Map<Structure, ColoredVertexBuffer> buffers = new HashMap<>();

    public VoronoiStrategy() {
        NMAController.getDefault().registerListener(this);
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/uLine.vert",
                "/resources/shaders/uLine.frag");

        return pg.getProgram(gl);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer.generateGLBuffers(gl);
    }

    public static <T> List<List<T>> eachSlice(List<T> input, int size) {
        List<List<T>> r = new ArrayList<List<T>>();
        for (int i = 0; i < input.size(); i++) { // iterate input
            if (i % size == 0) {                 // every n elements
                r.add(new ArrayList<T>());         // add bucket
            }
            r.get(r.size() - 1).add(input.get(i));   // add current element to bucket
        }
        return r;
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        List<Vector4f> spheres = new ArrayList<>();
        List<Integer> colorIndices = new ArrayList<>();
        List<Integer> selectedNodeIndices = new ArrayList<>();
        List<Integer> badNodeIndices = new ArrayList<>();

        List<com.caversoft.color.Color> colorLines = new ArrayList<>();
        if (NMAController.getDefault().getVoronoiSpheresSnapMap().get(structure.getCurrentKeyframe()) != null) {
            spheres = NMAController.getDefault().getVoronoiSpheresSnapMap().get(structure.getCurrentKeyframe()).get(structure);
        }
        if (NMAController.getDefault().getVoronoiSphereColorMap(structure.getCurrentKeyframe()) != null) {
            colorLines = NMAController.getDefault().getVoronoiSphereColorMap(structure.getCurrentKeyframe()).get(structure);
        }
        if (NMAController.getDefault().getSelectedVdEdgeListMap().get(structure.getCurrentKeyframe()) != null) {
            colorIndices = NMAController.getDefault().getSelectedVdEdgeListMap().get(structure.getCurrentKeyframe());
        }
        if (NMAController.getDefault().getSelectedActualNodeListMap().get(structure.getCurrentKeyframe()) != null) {
            selectedNodeIndices = NMAController.getDefault().getSelectedActualNodeListMap().get(structure.getCurrentKeyframe());
        }
        if (NMAController.getDefault().getBadActualNodeListMap().get(structure.getCurrentKeyframe()) != null) {
            badNodeIndices = NMAController.getDefault().getBadActualNodeListMap().get(structure.getCurrentKeyframe());
        }

        Mesh mesh = new Mesh(true);
        List<Color> colors = new ArrayList<>();
        int si = 0;

        if (!buffers.containsKey(structure) || buffers.get(structure) == null) {
////            for (int ri1 = 0; ri1 < spheres.size(); ri1++) {
//            List<List<Vector4f>> output = eachSlice(spheres, 2);
//            Color lineColor = new Color("#5ab4ac");
//            for (List<Vector4f> listTest : output) {
////            Vector3f p1 = new Vector3f(spheres.get(si).x, spheres.get(si).y, spheres.get(si).z);
////            Vector3f p2 = new Vector3f(spheres.get(si + 1).x, spheres.get(si + 1).y, spheres.get(si + 1).z);
//                Vector3f p1 = new Vector3f(listTest.get(0).x, listTest.get(0).y, listTest.get(0).z);
//                Vector3f p2 = new Vector3f(listTest.get(1).x, listTest.get(1).y, listTest.get(1).z);
//
//                if (p1 == null || p2 == null) {
//                    continue;
//                }
//
//                Vertex start = new Vertex(p1);
//                Vertex end = new Vertex(p2);
//                Face line = new Face(si, si + 1, 0);
//                // add to mesh
//                mesh.addVertex(start);
//                mesh.addVertex(end);
//                mesh.addFace(line);
//                // increment
//                si += 2;
//                //buffer.addColoredVertex(p1, lineColor);
//                //buffer.addColoredVertex(p2, lineColor);
//                colors.add(lineColor);
//                colors.add(lineColor);
//            }
            for (int i = 0; i < spheres.size() - spheres.size() % 2; i += 2) {
                Vector4f s1 = spheres.get(i);
                Vector4f s2 = spheres.get(i + 1);
                Vector3f startPoint = new Vector3f(s1.x, s1.y, s1.z);
                Vector3f endPoint = new Vector3f(s2.x, s2.y, s2.z);

                Vertex start = new Vertex(startPoint);
                Vertex end = new Vertex(endPoint);
                Face line = new Face(i, i + 1, 0);
                // add to mesh
                mesh.addVertex(start);
                mesh.addVertex(end);
                mesh.addFace(line);
                //buffer.addColoredVertex(p1, lineColor);
                //buffer.addColoredVertex(p2, lineColor);
//                colors.add(lineColor);
//                colors.add(lineColor);
//                colors.add(com.caversoft.color.Color.GRAY);
//                colors.add(com.caversoft.color.Color.GRAY);
                Color color = com.caversoft.color.Color.GRAY;
                Point point1 = new Point(s1.x, s1.y, s1.z);
                Point point2 = new Point(s2.x, s2.y, s2.z);
                int startActualNode = 0;
                int endActualNode = 0;
                if (NMAController.getDefault().getVoronoiDiagramMap().get(structure.getCurrentKeyframe()) != null) {
                    startActualNode = NMAController.getDefault().getVoronoiDiagramMap().get(structure.getCurrentKeyframe()).getClosestNode(point1);
                    endActualNode = NMAController.getDefault().getVoronoiDiagramMap().get(structure.getCurrentKeyframe()).getClosestNode(point2);
                }
                if (NMAController.getDefault().getNeighbourListByActualNodeMap().get(structure.getCurrentKeyframe()) != null) {
//                    for (Integer cpt : selectedNodeIndices) {
//                        List<Integer> common = new ArrayList<Integer>(selectedNodeIndices);
////                        List<Integer> currentNeighLis = NMAController.getDefault().getNeighbourListByActualNodeMap()
////                                .get(structure.getCurrentKeyframe()).get(cpt);
//                        List<Integer> neigh = NMAController.getDefault().getVoronoiDiagramMap().get(structure.getCurrentKeyframe()).getNeighbours(startActualNode);
//                        common.retainAll(neigh);
//                        if (cpt == startActualNode && common.size() == 1) {
//                            color = com.caversoft.color.Color.YELLOW;
//                        }
//                    }
                    for (int j = 0; j < selectedNodeIndices.size() - 1; j += 1) {
                        if ((selectedNodeIndices.get(j) == startActualNode && selectedNodeIndices.get(j + 1) == endActualNode)
                                || (selectedNodeIndices.get(j) == endActualNode && selectedNodeIndices.get(j + 1) == startActualNode)) {
                            color = com.caversoft.color.Color.YELLOW;
                        }
                    }
                                        for (int j = 0; j < badNodeIndices.size() - 1; j += 1) {
                        if ((badNodeIndices.get(j) == startActualNode && badNodeIndices.get(j + 1) == endActualNode)
                                || (badNodeIndices.get(j) == endActualNode && badNodeIndices.get(j + 1) == startActualNode)) {
                            color = com.caversoft.color.Color.RED;
                        }
                    }
                }
                colors.add(color);
                colors.add(color);
//                colors.add(colorLines.get(i / 2));
//                colors.add(colorLines.get(i / 2));

            }
            buffers.put(structure, new ColoredVertexBuffer(mesh));
            buffers.get(structure).setColors(colors);
        }

        geomBuffer = buffers.get(structure);
        if (geomBuffer
                == null) {
            return;
        }

        gl.glLineWidth(
                3f);

        prepareRendering(gl, geomBuffer);

        gl.glDrawElements(GL.GL_LINES, geomBuffer.getFacetsCount() * 2, GL.GL_UNSIGNED_INT, 0);
        geomBuffer.unbind();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        geomBuffer = null;
    }

    @Override
    public void onVoronoiDiagramComputed() {
        buffers.clear();
    }
}
