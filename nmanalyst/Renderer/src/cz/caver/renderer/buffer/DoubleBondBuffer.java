package cz.caver.renderer.buffer;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;

/**
 *
 * @author Matúš
 */
public class DoubleBondBuffer extends BatchedGeomBuffer {
    public static float WIDTH = 0.1f;
    public static float FORK_SCALE = 0.05f;
    public static int LINES_COUNT = 6;

    public DoubleBondBuffer(int batchSize) {
        super(batchSize);
        
        Mesh mesh = new Mesh(true);
        Vertex start = new Vertex(0,0,0);
        Vertex end = new Vertex(1,0,0);
        Vertex tl = new Vertex(FORK_SCALE, WIDTH, 0);
        Vertex tr = new Vertex(1-FORK_SCALE, WIDTH, 0);
        Vertex bl = new Vertex(FORK_SCALE, -WIDTH, 0);
        Vertex br = new Vertex(1-FORK_SCALE, -WIDTH, 0);
        mesh.addVertex(start);
        mesh.addVertex(tl);
        mesh.addVertex(tr);
        mesh.addVertex(end);
        mesh.addVertex(br);
        mesh.addVertex(bl);
        for (int i = 0; i < 5; i++) {
            mesh.addFace(new Face(i, i+1, 0));
        }
        mesh.addFace(new Face(5, 0, 0));
        generateBatch(mesh);
    }
    
    
    
}
