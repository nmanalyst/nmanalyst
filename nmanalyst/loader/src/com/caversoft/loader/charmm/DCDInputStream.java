package com.caversoft.loader.charmm;

import static com.caversoft.core.lang.PrimitiveConstants.SIZE_FLOAT;
import com.caversoft.structure.io.AtomPositionsInput;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.StreamCorruptedException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * http://www.ks.uiuc.edu/Research/vmd/plugins/molfile/dcdplugin.html
 * http://www.charmm.org/ubbthreads/ubbthreads.php?ubb=showflat&Number=4092
 * https://github.com/thatchristoph/vmd-cvs-github/blob/master/plugins/molfile_plugin/doc/dcdplugin.html
 * 
 * @author Lukas
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class DCDInputStream implements AtomPositionsInput, AutoCloseable {
    
    protected static final int FIRST_BLOCK_SIZE = 84;
    protected static final int TITLE_SIZE = 80;
    
    /**
     * Input stream.
     */
    protected InputStream is;
    /**
     * Data input.
     */
    protected DataInput in;
    /**
     * Header.
     */
    protected DCDHeader header = new DCDHeader();
    /**
     * Temporary arrays for coordinates.
     */
    private float[] x;
    private float[] y;
    private float[] z;
    /**
     * First step.
     */
    protected List<Vector3f> first;
    /**
     * Current step index.
     */
    protected int step = 0;
    
    public DCDInputStream(InputStream is) throws IOException {
        this.is = is;
        
        // get data input
        in = newDataInput(is);
        
        // read header
        header = readHeader(in);
        
        // create temporary arrays for coordinates
        x = new float[header.atomCount];
        y = new float[header.atomCount];
        z = new float[header.atomCount];
        
        // read first step
        first = readCoordinates(header.atomCount);
    }
    
    private DataInput newDataInput(InputStream is) throws IOException {
        DataInput di = new DataInputStream(is);
        
        // first block should be 84 bytes long. In fact, blocks in FORTRAN
        // unformatted binary file can be of arbitrary length depending on the
        // code which wrote them.
        int blockSize = di.readInt();
        if (blockSize != FIRST_BLOCK_SIZE) {
            blockSize = Integer.reverseBytes(blockSize);
            if (blockSize == FIRST_BLOCK_SIZE) {
                // file was written on little endian machine, i.e., Intel, AMD
                di = new LEDataInputStream(is);
            } else {
                // TODO change exception class
                throw new StreamCorruptedException("Bad format: the first blok size must be 84");
            }
        }
        
        return di;
    }
    
    private DCDHeader readHeader(DataInput in) throws IOException {
        DCDHeader header = new DCDHeader();
        
        byte[] bytes = new byte[FIRST_BLOCK_SIZE];
        in.readFully(bytes);
        ByteBuffer firstBlock = ByteBuffer.wrap(bytes);
        if (in instanceof LEDataInputStream) {
            firstBlock.order(ByteOrder.LITTLE_ENDIAN);
            header.littleEndian = true;
        }
        
        // skip to the last int in the header - read first block from buffer
        // CHARMm-genereate DCD files set the last integer in the    
        // header, which is unused by X-PLOR, to its version number. 
        // Checking if this is nonzero tells us this is a CHARMm file
        header.charmm = (firstBlock.getInt(TITLE_SIZE) != 0); // 80-83

        // first block size was already read
        int startBlockSize = FIRST_BLOCK_SIZE;
        int endBlockSize;
        
        System.out.print("Start: " + startBlockSize + "\n Reading magic 'CORD'");

        // read CORD 4-7
        for (int i = 0; i < 4; i++) {
            byte a = firstBlock.get();
            System.out.print((char) a);
        }
        // Imp. Note: here starts the hrdbuf from vmd plugin (ie., the offset shift is 8) 
        // NSET-number of sets of coordinates
        header.nset = firstBlock.getInt(); // 8-11
        System.out.print("\nNSET: " + header.nset + "\n");

        // ISTRT, starting timestep
        header.istrt = firstBlock.getInt(); // 12-15
        System.out.print("ISTRT: " + header.istrt + "\n");

        // NSAVC, number of timesteps between saves
        header.nsavc = firstBlock.getInt(); // 16-19
        System.out.print("NSAVC: " + header.nsavc + "\n");

        // skip blank integers 20-39
        firstBlock.position(36); // first 4 bytes were read when creating input

        // NAMF, number of fixed atoms
        header.namnf = firstBlock.getInt(); // 40-43
        System.out.print("NAMNF: " + header.namnf + "\n");

        // DELTA, lenght of a timestep
        // DELTA is stored as a double with X-PLOR but as a float with CHARMm
        if (header.charmm) {
            header.delta = firstBlock.getFloat(); // 44-47
            // check for extra block
            header.hasExtraBlock = (firstBlock.getInt() != 0); // 48-51
            // check for 4DIMS
            header.has4Dims = (firstBlock.getInt() != 0); // 52-55        
        } else {
            header.delta = (float) firstBlock.getDouble(); // 44-51
        }
        System.out.print("DELTA: " + header.delta + "\n");

        // read other header data directly from data input
        endBlockSize = in.readInt(); // 88-91
        if (startBlockSize != endBlockSize) {
            throw new StreamCorruptedException(
                    "Bad format: The end size of the first block is not " + FIRST_BLOCK_SIZE);
        }

        // get the title
        startBlockSize = in.readInt(); // 92-95
        if (((startBlockSize - 4) % TITLE_SIZE) == 0) {
            System.out.print("Reading title: ");
            // read lines of 80 chars
            int ntitle = in.readInt(); // number of lines 96-99

            if (ntitle > 1000) {
                System.out.print("WARNING: ntitle > 1000 - value: " + ntitle + "\n");
                if (ntitle == 1095062083) {
                    System.out.print("WARNING: Broken Vega ZZ 2.4.0 DCD file detected\n");
                    System.out.print("Assuming 2 title lines, good luck...\n");
                    ntitle = 2;
                } else {
                    System.out.print("Assuming zero title lines, good luck...\n");
                    ntitle = 0;
                }
            }
            header.ntitle = ntitle;

            header.comment = new char[ntitle][TITLE_SIZE];
            byte[] buffer = new byte[TITLE_SIZE];
            for (int i = 0; i < ntitle; i++) {
                in.readFully(buffer, 0, TITLE_SIZE);
                for (int j = 0; j < TITLE_SIZE; j++) {
                    System.out.print((char) buffer[j]);
                    header.comment[i][j] = (char) buffer[j];
                }
            }
        } else {
            throw new StreamCorruptedException("Bad format: The title block can't be divided by 80.");
        }

        endBlockSize = in.readInt();
        if (startBlockSize != endBlockSize) {
            throw new StreamCorruptedException("Bad format: The end size of title block does not match the starting block size.");
        }

        // read in an integer (4)
        startBlockSize = in.readInt();
        if (startBlockSize != 4) {
            throw new StreamCorruptedException("Bad format: The third block size must be 4.");
        }

        // read number of atoms
        header.atomCount = in.readInt();

        // get ending size of this block (4)
        endBlockSize = in.readInt();
        if (startBlockSize != endBlockSize) {
            throw new StreamCorruptedException("Bad format: The end size of the third block size must be 4.");
        }

        if (header.namnf != 0) {
            int freeAtomCount = header.atomCount - header.namnf;
            // size (number of free atoms * 4)
            startBlockSize = in.readInt();
            if (startBlockSize != freeAtomCount * 4) {
                throw new StreamCorruptedException("Bad format: The size of namf block size is wrong.");
            }
            // read indexes of free atoms into an array
            header.freeIndexes = new int[header.atomCount - header.namnf];
            for (int i = 0; i < header.freeIndexes.length; i++) {
                //field containing indexes of atoms, which are free
                header.freeIndexes[i] = in.readInt();
            }

            header.atomFree = new boolean[header.atomCount];
            //for (int i = 0; i < header.numberOfAtoms; i++) {
            //    header.atomFree[i] = false;
            //}

            // here we distinguish, which atoms are free, so their coordinates are changing
            for (int i = 0; i < header.freeIndexes.length; i++) {
                header.atomFree[header.freeIndexes[i] - 1] = true;
            }

            // end size
            endBlockSize = in.readInt();
            if (startBlockSize != endBlockSize) {
                throw new StreamCorruptedException("Bad format: The end size of namf block does not match the starting block size.");
            }
        }

        return header;
    }
    
    /**
     * Reads a step sequentially.
     * 
     * @return
     * @throws IOException 
     */
    @Override
    public List<Vector3f> readPositions() throws IOException {
        if (step == 0) {
            step++;
            return first;
        }
        
        List<Vector3f> freeCoords = readCoordinates(header.atomCount - header.namnf);
        List<Vector3f> coordinates = new ArrayList<>(header.atomCount);
        for (int i = 0, f = 0; i < header.atomCount; i++) {
            if (header.atomFree == null || header.atomFree[i]) {
                coordinates.add(freeCoords.get(f));
                f++;
            } else {
                // atom coordinates are fixed, copy from first step
                coordinates.add(new Vector3f(first.get(i)));
            }
        }
        
        step++;
        
        return coordinates;
    }

    private List<Vector3f> readCoordinates(int atomCount) throws IOException {
        skipExtraBlock();
        
        int blockSize = in.readInt();
        if (blockSize == 0) {
            // end of file
            throw new EOFException();
        }
        
        // read X
        if (blockSize != atomCount * SIZE_FLOAT) {
            throw new StreamCorruptedException("Error while reading coordinates.");
        }
        for (int i = 0; i < atomCount; i++) {
            x[i] = in.readFloat();
        }
        blockSize = in.readInt();
        if (blockSize != atomCount * SIZE_FLOAT) {
            throw new StreamCorruptedException("Error while reading coordinates.");
        }

        // read Y
        blockSize = in.readInt();
        if (blockSize != atomCount * SIZE_FLOAT) {
            throw new StreamCorruptedException("Error while reading coordinates.");
        }
        for (int i = 0; i < atomCount; i++) {
            y[i] = in.readFloat();
        }
        blockSize = in.readInt();
        if (blockSize != atomCount * SIZE_FLOAT) {
            throw new StreamCorruptedException("Error while reading coordinates.");
        }

        // read Z
        blockSize = in.readInt();
        if (blockSize != atomCount * SIZE_FLOAT) {
            throw new StreamCorruptedException("Error while reading coordinates.");
        }
        for (int i = 0; i < atomCount; i++) {
            z[i] = in.readFloat();
        }
        blockSize = in.readInt();
        if (blockSize != atomCount * SIZE_FLOAT) {
            throw new StreamCorruptedException("Error while reading coordinates.");
        }
        
        List<Vector3f> coordinates = new ArrayList<>(atomCount);
        for (int i = 0; i < atomCount; i++) {
            coordinates.add(new Vector3f(x[i], y[i], z[i]));
        }
        
        return coordinates;
    }
    
    private void skipExtraBlock() throws IOException {        
        if (header.hasExtraBlock) {
            int startBlockSize = in.readInt();
            in.skipBytes(startBlockSize);
            int endBlockSize = in.readInt();
            if (startBlockSize != endBlockSize) {
                throw new StreamCorruptedException("Bad format: start and end size of extra block does not match.");
            }
        }
    }
    
    @Override
    public void close() throws IOException {
        if (is != null) {
            is.close();
            is = null;
        }
    }
    
    protected static class DCDHeader {
        
        boolean littleEndian;   // true if DCD file is LE
        int atomCount;
        int nset;               // number of sets of coordinates
        int istrt;              // starting timestep
        int nsavc;              // number of timesteps between saves
        float delta;            // lenght of a timestep
        int ntitle;             // number of comment lines
        int namnf;              // number of fixed atoms
        int[] freeIndexes;      // indexes of free atoms
        boolean[] atomFree;
        boolean charmm;         // true - CHARMM format DCD file (also NAMD 2.1 and later)
                                // false - X-PLOR format DCD file (also NAMD 2.0 and earlier)
        boolean hasExtraBlock;
        boolean has4Dims;       // 4th dimension block
        char[][] comment;       // [line][character]
        
    }
    
}
