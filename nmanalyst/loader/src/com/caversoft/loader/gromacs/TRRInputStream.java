package com.caversoft.loader.gromacs;

import com.caversoft.core.lang.PrimitiveConstants;
import com.caversoft.log.Log;
import com.caversoft.structure.io.AtomPositionsInput;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Input stream for reading TRR Gromacs trajectory files.
 * <p>
 * TODO doubles
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TRRInputStream implements AtomPositionsInput, AutoCloseable {

    protected static final int MAGIC = 1993;
    protected static final int DIM = 3;
    protected static final String VERSION = "GMX_trn_file";
    
    /**
     * Log.
     */
    private Log log = new Log(TRRInputStream.class);
    /**
     * Data input.
     */
    protected DataInputStream in;
    /**
     * Header.
     */
    protected Header header = new Header();
    
    public TRRInputStream(InputStream is) {
        in = new DataInputStream(is);
    }
    
    protected void readHeader() throws IOException {
        // int MAGIC (1993)
        int magic = in.readInt();
        if (magic != MAGIC) {
            log.warn("Expected MAGIC value = 1993, but was: " + magic);
        }
        
        // int VERSION length?
        in.skipBytes(PrimitiveConstants.SIZE_INT);
        
        // int VERSION string character count
        int versionLength = in.readInt();
        if (versionLength != VERSION.length()) {
            log.warn("Expected VERSION length = " + VERSION.length() + ", but was: " + versionLength);
        }
        
        // read VERSION string byte[]
        byte[] versionBytes = new byte[versionLength];
        in.read(versionBytes);
        String version = new String(versionBytes, StandardCharsets.US_ASCII);
        if (!version.equals(VERSION)) {
            log.warn("Expected VERSION string = '" + VERSION + "', but was: '" + version + "'");
        }
        
        header.irSize = in.readInt();
        header.eSize = in.readInt();
        header.boxSize = in.readInt();
        header.virSize = in.readInt();
        header.presSize = in.readInt();
        header.topSize = in.readInt();
        header.symSize = in.readInt();
        header.xSize = in.readInt();
        header.vSize = in.readInt();
        header.fSize = in.readInt();
        header.natoms = in.readInt();
        header.step = in.readInt();
        header.nre = in.readInt();
        // TODO handle double data
        header.t = in.readFloat();
        header.lambda = in.readFloat();
    }
    
    @Override
    public List<Vector3f> readPositions() throws IOException {
        // each frame starts with TRR header
        readHeader();
        
        if (header.boxSize > 0) {
            // skip box, TODO double data
            in.skipBytes(DIM * DIM * PrimitiveConstants.SIZE_FLOAT);
        }
        
        if (header.virSize > 0) {
            // skip virial, TODO double data
            in.skipBytes(DIM * DIM * PrimitiveConstants.SIZE_FLOAT);
        }
        
        if (header.presSize > 0) {
            // skip pressure, TODO double data
            in.skipBytes(DIM * DIM * PrimitiveConstants.SIZE_FLOAT);
        }
        
        List<Vector3f> x = new ArrayList<>(header.natoms);
        if (header.xSize > 0) {
            // read positions, TODO double data
            for (int i = 0; i < header.natoms; i++) {
                x.add(new Vector3f(
                        10 * in.readFloat(),
                        10 * in.readFloat(),
                        10 * in.readFloat()));
            }
        }
        
        if (header.vSize > 0) {
            // skip velocities, TODO double data
            in.skipBytes(header.natoms * DIM * PrimitiveConstants.SIZE_FLOAT);
        }
        
        if (header.fSize > 0) {
            // skip forces, TODO double data
            in.skipBytes(header.natoms * DIM * PrimitiveConstants.SIZE_FLOAT);
        }
        
        return x;
    }
    
    @Override
    public void close() throws IOException {
        if (in != null) {
            in.close();
            in = null;
        }
    }
    
    protected static class Header {
        
        int irSize;
        int eSize;
        int boxSize;
        int virSize;
        int presSize;
        int topSize;
        int symSize;
        int xSize;
        int vSize;
        int fSize;
        int natoms;
        int step;
        int nre;
        // TODO double data
        float t;
        float lambda;
        
    }
    
}
