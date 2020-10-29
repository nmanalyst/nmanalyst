package com.caversoft.loader.amber;

import com.caversoft.structure.io.RandomAccessAtomPositionsInput;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import ucar.ma2.Array;
import ucar.ma2.Index2D;
import ucar.ma2.InvalidRangeException;
import ucar.nc2.Dimension;
import ucar.nc2.NetcdfFile;
import ucar.nc2.Variable;

/**
 * Amber NetCDF trajectory input stream.
 * http://ambermd.org/netcdf/nctraj.xhtml
 * https://www.unidata.ucar.edu/software/netcdf/docs/netcdf/File-Format-Specification.html
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class NetCDFFileInputStream implements RandomAccessAtomPositionsInput, AutoCloseable {
    
    private final NetcdfFile nc;
    private final Dimension atomDim;
    private final Dimension frameDim;
    private final Variable coordinates;
    
    private int frame = 0;
    
    public NetCDFFileInputStream(File file) throws IOException {
        nc = NetcdfFile.open(file.getPath());
        atomDim = nc.findDimension("atom");
        frameDim = nc.findDimension("frame");
        coordinates = nc.findVariable("coordinates");
    }
    
    public int getAtomCount() {
        return atomDim.getLength();
    }
    
    public int getFrameCount() {
        return frameDim.getLength();
    }

    @Override
    public int getSnapshotCount() {
        return getFrameCount();
    }

    @Override
    public List<Vector3f> readPositions() throws IOException {
        return readPositions(frame++);
    }
    
    @Override
    public List<Vector3f> readPositions(int snapshot) throws IOException {
        int frameCount = frameDim.getLength();
        int atomCount = atomDim.getLength();

        if (snapshot < 0 || snapshot >= frameCount) {
            throw new IllegalArgumentException("Invalid snapshot: " + snapshot);
        }
        
        try {
            Array snapshotCoors = coordinates
                    .read(new int[] { snapshot, 0, 0 }, new int[] { 1, atomCount, 3 })
                    .reduce();

            List<Vector3f> positions = new ArrayList<>();
            Index2D idx = new Index2D(snapshotCoors.getShape());
            for (int a = 0; a < atomCount; a++) {
                // read atom coordinates
                float x = snapshotCoors.getFloat(idx.set(a, 0));
                float y = snapshotCoors.getFloat(idx.set(a, 1));
                float z = snapshotCoors.getFloat(idx.set(a, 2));
                positions.add(new Vector3f(x, y, z));
            }
            
            return positions;
        } catch (InvalidRangeException ex) {
            // Should happen only when this method contains a bug
            throw new IOException("Invalid range", ex);
        }
    }
    
    @Override
    public List<List<Vector3f>> readPositions(int begin, int end) throws IOException {
        List<List<Vector3f>> snapshots = new ArrayList<>();
        for (int s = begin; s < end; s++) {
            snapshots.add(readPositions(s));
        }
        return snapshots;
    }
    
    public static List<List<Vector3f>> readCoordinates(File file, int begin, int end) throws IOException {
        try (NetCDFFileInputStream reader = new NetCDFFileInputStream(file)) {
            return reader.readPositions(begin, end);
        }
    }
    
    @Override
    public void close() throws IOException {
        nc.close();
    }
    
}
