package com.caversoft.loader.ply;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.loader.AbstractStructureFileExporter;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.structure.Structure;
import java.awt.Color;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import java.nio.FloatBuffer;
import java.util.List;
import org.openide.util.Exceptions;

/**
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PLYStructureExporter extends AbstractStructureFileExporter {

    private Mesh mesh = null;
    private FloatBuffer colors;
    byte[] buf = new byte[4];

    public PLYStructureExporter(Mesh mesh, FloatBuffer colors) {
        super("PLY", new PLYStructureFileFilter());
        this.colors = colors;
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
            stream.println("ply");
            stream.println("format ascii 1.0");
            stream.println("comment This file was created by CAVER Analyst (www.caversoft.cz).");
            stream.println("element vertex " + mesh.getVertices().size());
            stream.println("property float x");
            stream.println("property float y");
            stream.println("property float z");
            stream.println("property uchar red");
            stream.println("property uchar green");
            stream.println("property uchar blue");
            stream.println("element face " + mesh.getFaces().size());
            stream.println("property list uchar int vertex_index");
            stream.println("end_header");

            // vertices
            colors.rewind();
            for (Vertex v : mesh.getVertices()) {
                int r = Math.round(colors.get() * 255f);
                int g = Math.round(colors.get() * 255f);
                int b = Math.round(colors.get() * 255f);
                stream.printf("%f %f %f %d %d %d\n", v.x, v.y, v.z, r, g, b);
            }

            // faces
            for (Face f : mesh.getFaces()) {
                stream.printf(" 3 %d %d %d \n", f.vertices[0], f.vertices[1], f.vertices[2]);
            }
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
