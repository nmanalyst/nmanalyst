package com.caversoft.loader.obj;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.loader.AbstractStructureFileExporter;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.structure.Structure;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import org.openide.util.Exceptions;

/**
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class OBJStructureExporter extends AbstractStructureFileExporter {

    private Mesh mesh = null;
    byte[] buf = new byte[4];

    public OBJStructureExporter(Mesh mesh) {
        super("OBJ", new OBJStructureFileFilter());

        this.mesh = mesh;
    }

    @Override
    public void exportStructure(Structure structure, File outputFile) throws StructureExportException {

        if (mesh == null) {
            return;
        }

        PrintWriter stream = null;
        try {
            stream = new PrintWriter(outputFile, "UTF-8");
            // header
            stream.println("#File created by CAVER Analyst (www.caversoft.cz).");

            // vertices
            stream.println("# vertices");
            for (Vertex v : mesh.getVertices()) {
                stream.printf("v %f %f %f \n", v.x, v.y, v.z);
            }

            // faces
            stream.println("# vertices");
            for (Face f : mesh.getFaces()) {
                stream.printf("f %d %d %d \n", f.vertices[0] + 1, f.vertices[1] + 1, f.vertices[2] + 1);
            }
            
            // TODO normals
        } catch (FileNotFoundException | UnsupportedEncodingException ex) {
            Exceptions.printStackTrace(ex);
        } finally {
            stream.close();
        }

    }

    @Override
    public void exportStructure(Structure structure, int snapId, File outputFile) throws StructureExportException {
        exportStructure(structure, outputFile);
    }
}
