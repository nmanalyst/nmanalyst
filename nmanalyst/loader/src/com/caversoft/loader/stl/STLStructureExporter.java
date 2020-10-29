package com.caversoft.loader.stl;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.loader.AbstractStructureFileExporter;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.structure.Structure;
import cz.caver.caver2.math.VectorMath;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import javax.vecmath.Vector3f;
import org.openide.util.Exceptions;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class STLStructureExporter extends AbstractStructureFileExporter {

    private Mesh mesh = null;
    private Vector3f scale = new Vector3f(1f, 1f, 1f);
    byte[] buf = new byte[4];

    public STLStructureExporter(Mesh mesh, Vector3f scale) {
        super("STL", new STLStructureFileFilter());
        
        this.scale = scale;
        this.mesh = mesh;
    }

    private void writeFloat(OutputStream stream, float f) throws IOException {
        prepareBuffer(Float.floatToRawIntBits(f));
        stream.write(buf, 0, 4);
    }

    private void writeInt(OutputStream stream, int i) throws IOException {
        prepareBuffer(i);
        stream.write(buf, 0, 4);
    }

    protected void writeVector(OutputStream fos, Vector3f v) throws IOException {
        writeFloat(fos, v.x * scale.x);
        writeFloat(fos, v.y * scale.y);
        writeFloat(fos, v.z * scale.z);
    }

    private void prepareBuffer(int a) {
        buf[3] = (byte) (a >>> 24);
        buf[2] = (byte) (a >> 16 & 0xff);
        buf[1] = (byte) (a >> 8 & 0xff);
        buf[0] = (byte) (a & 0xff);
    }

    @Override
    public void exportStructure(Structure structure, File outputFile) throws StructureExportException {

        if (mesh == null) {
            return;
        }

        try (OutputStream fos = new BufferedOutputStream(new FileOutputStream(outputFile), 1024)) {
            ByteBuffer header = ByteBuffer.allocate(80);

            for (int i = 0; i < 80; i++) {
                header.put(i, (byte) 32);
            }

            fos.write(header.order(ByteOrder.LITTLE_ENDIAN).array());
            writeInt(fos, mesh.getFaces().size());

            ByteBuffer footer = ByteBuffer.allocate(2);

            for (int i = 0; i < 2; i++) {
                footer.put(i, (byte) 32);
            }

            List<Vector3f> vectors = mesh.getVectors();
            
            for (Face f : mesh.getFaces()) {

                Vector3f p1 = vectors.get(f.vertices[0]);
                Vector3f p2 = vectors.get(f.vertices[1]);
                Vector3f p3 = vectors.get(f.vertices[2]);

                Vector3f n = VectorMath.computeNormal(p2, p1, p3);
                writeVector(fos, n);

                writeVector(fos, p2);
                writeVector(fos, p1);
                writeVector(fos, p3);

                fos.write(footer.array());
            }

        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    @Override
    public void exportStructure(Structure structure, int snapId, File outputFile) throws StructureExportException {
        exportStructure(structure, outputFile);
    }
}
