package cz.caver.renderer.util;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.log.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/* Tuto triedu som prerobil tak, ze vracia Mesh, namiesto vertexArrays, 
 * normalArrays... atd, pretoze tieto veci sa vytvaraju vzdy v geomBufferoch.
 */

/** Class for loading .obj files. */
public class ObjLoader {

    private Log log = new Log(ObjLoader.class);
    
    /** Path to the .obj file for loading. */
    private String path = null;
    
    /** Obj reader. */
    private BufferedReader inReader = null;
    /** Parameter which is used when reading vertices. For COIL the value has to be set to 2.0f. */
    float consx = 1.0f;
    /** Parameter which is used when reading vertices. For COIL the value has to be set to -0.05f. */
    float off = 0.0f;

    /**
     * Constructor for OBJ loader.
     * @param path path to the .obj file
     */
    public ObjLoader(String path) {
        this.path = path;
    }

    /**
     * Constructor for OBJ loader, parameter consx is used for multiplying the x vertex coordinate,
     * parameter off is added to the y vertex coordinate.
     * When loading COIL object, consx has to be set to 2.0f.
     * When loading COIL object, off has to be set to -0.05f.
     * @param path path to the .obj file
     * @param consx parameter for multiplying the x coordinate of vertex
     * @param off parameter for adding to the y coordinate of vertex
     */
    public ObjLoader(String path, float consx, float off) {
        this.path = path;
        this.consx = consx;
        this.off = off;
    }

    /**
     * Loads the .obj file given in the path and returns it as a Mesh.
     * 
     * @return the mesh containing the geometry from the .obj file.
     */
    public Mesh load() {
        /** Mesh containing the loaded object */
        Mesh mesh = new Mesh();
        List<Vector3f> normals = new ArrayList<>();
        
        String line;
        try {
            inReader = new BufferedReader(new InputStreamReader(
                    this.getClass().getResource(path).openStream()));
        } catch (IOException ex) {
            log.error("Failed to open " + path, ex);
            return null;
        }
        try {
            while ((line = inReader.readLine()) != null) {
                if (line.startsWith("v ")) {
                    String[] vertStr = line.split(" ");
                    Vertex vertex = new Vertex();
                            
                    vertex.x = Float.parseFloat(vertStr[1]) * consx;
                    vertex.y = Float.parseFloat(vertStr[2]) + off;
                    vertex.z = Float.parseFloat(vertStr[3]);
                    mesh.addVertex(vertex);
                } else if (line.startsWith("vn ")) {
                    String[] normStr = line.split(" ");
                    Vector3f normal = new Vector3f(
                        Float.parseFloat(normStr[1]),
                        Float.parseFloat(normStr[2]),
                        Float.parseFloat(normStr[3]));
                    normals.add(normal);
                } else if (line.startsWith("f ")) {
                    String[] faceStr = line.split(" ");
                    if (faceStr.length == 4) {
                        Face face = new Face(
                            Integer.parseInt(faceStr[1].split("//")[0]) - 1,
                            Integer.parseInt(faceStr[2].split("//")[0]) - 1,
                            Integer.parseInt(faceStr[3].split("//")[0]) - 1
                        );
                        
                        for(int i=1; i<=3; i++) {
                            Vertex v = mesh.getVertices().get(face.vertices[i-1]);
                            Vector3f n = normals.get(Integer.parseInt(faceStr[i].split("//")[1]) - 1);
                            if (v.normalsDefined && ((v.nx != n.x) || (v.ny != n.y) || (v.nz != n.z))) {
                                mesh.addVertex(new Vertex(v.getPosition(), n.x, n.y, n.z));
                                face.vertices[i-1] = mesh.getVertices().size()-1;
                            } else if (!v.normalsDefined) {
                                v.setNormal(n);
                            }
                        }
                        mesh.addFace(face);
                    }
                }
            }
        } catch (IOException ex) {
            log.error("Failed to load " + path, ex);
        }
        
        return mesh;
    }
}
