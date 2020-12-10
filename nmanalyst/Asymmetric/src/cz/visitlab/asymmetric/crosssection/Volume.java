package cz.visitlab.asymmetric.crosssection;

import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.vecmath.Vector3i;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.asymmetric.mesh.ClippableMesh;
import cz.caver.controller.algorithm.lsms.BitMatrix3D;
import cz.caver.controller.algorithm.lsms.LevelSetSurface;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.marchingcubes.MarchingCubes;
import cz.caver.renderer.util.levelsetsurf.DetailedTunnelIDAnalyzer;
import cz.visitlab.core.math.VecmathUtils;
import cz.visitlab.core.math.geometry.Plane3f;
import java.awt.geom.Path2D;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.BitSet;
import java.util.List;
import javax.vecmath.Matrix3f;
import javax.vecmath.Point3f;
import javax.vecmath.Tuple3i;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import lombok.NonNull;
import net.jpountz.lz4.LZ4Compressor;
import net.jpountz.lz4.LZ4Factory;
import net.jpountz.lz4.LZ4FastDecompressor;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.apache.commons.lang3.mutable.MutableInt;

/**
 * The basic representation of a tunnel volume.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Volume {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The size of one voxel.
     */
    private float cellSize;
    /**
     * The minimum (bottom-left-front) point defining the location of the volume.
     */
    private Point3f min;
    /**
     * The number of voxels in each direction.
     */
    private Tuple3i size;
    /**
     * The voxel data.
     */
    private BitSet data;
    /**
     * The mesh representation of this volume.
     */
    private Mesh mesh;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link Volume} from the specified values.
     *
     * @param cellSize the size of one voxel
     * @param min      the minimum (bottom-left-front) point defining the location of the volume
     * @param size     number of voxels in each direction
     * @param data     the voxel data
     */
    public Volume(float cellSize, @NonNull Point3f min, @NonNull Tuple3i size, @NonNull BitSet data) {
        this.cellSize = cellSize;
        this.min = min;
        this.size = size;
        this.data = data;
    }

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Computes and saves the volume to the hard disk.
     *
     * @param dir    the directory where the volume will be stored
     * @param tunnel the tunnel for which the volume will be computed
     * @param ts     the tunnel snapshot which the volume will be computed
     *
     * @throws IOException if the the attempt to store the volume fails
     */
    public static void save(@NonNull File dir, @NonNull Tunnel tunnel, @NonNull TunnelSnapshot ts) throws IOException {
        // get lining atoms for given tunnel snapshot
        DetailedTunnelIDAnalyzer analyzer = new DetailedTunnelIDAnalyzer();
        List<Vector4f> maskSpheres = analyzer.getMaskSphereList(tunnel, ts.getSnapshotId());

        if (ts.getSphereCount() == 0 || maskSpheres.isEmpty()) {
            return;
        }

        // compute LSMS surface
        LevelSetSurface surface = new LevelSetSurface(180, 0.5f, maskSpheres, LevelSetSurfaceMode.TUNNEL, ts.getSpheres());

        // !!IT DOES NOT keep CAVER 3.0 naming conventions, snapshots start from 0 (in CAVER from 1)
        File file = new File(dir, tunnel.getName() + "_" + ts.getSnapshotId() + ".dat");

        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            dos.writeFloat(surface.getCellSize());

            dos.writeFloat(surface.getMinXYZ().x);
            dos.writeFloat(surface.getMinXYZ().y);
            dos.writeFloat(surface.getMinXYZ().z);

            dos.writeInt(surface.getResult().getSize().x);
            dos.writeInt(surface.getResult().getSize().y);
            dos.writeInt(surface.getResult().getSize().z);

            // write full length
            byte[] bytes = surface.getResult().getValues().toByteArray();
            dos.writeInt(bytes.length);

            // compress
            // bytes = RLE.encode(bytes);
            // use LZ4, a bit better then RLE, instance is cached by the factory
            LZ4Factory factory = LZ4Factory.fastestInstance();
            LZ4Compressor compressor = factory.fastCompressor();
            bytes = compressor.compress(bytes);

            dos.writeInt(bytes.length);
            dos.write(bytes);
        }
    }

    /**
     * Loads previously stored volume from a hard disk.
     *
     * @param dir      the directory where the volume should be stored
     * @param tunnel   the tunnel for which a volume should be loaded
     * @param snapshot the snapshot for which a volume should be loaded (starts from 1, keeps CAVER 3.0 snapshot naming
     *                 convention)
     *
     * @return the loaded volume
     *
     * @throws IOException if the the attempt to load the volume fails
     */
    public static Volume load(@NonNull File dir, @NonNull Tunnel tunnel, int snapshot) throws IOException {
        File file = new File(dir.getAbsolutePath(), tunnel.getName() + "_" + snapshot + ".dat");
        return load(file);
    }

    /**
     * Loads previously stored volume from a hard disk.
     *
     * @param file the file with the stored volume
     *
     * @return the loaded volume
     *
     * @throws IOException if the the attempt to load the volume fails
     */
    public static Volume load(@NonNull File file) throws IOException {
        float loadedCellSize;
        int lx, ly, lz, full, compressed;
        float minx, miny, minz;
        BitSet loadedBitSet;

        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            loadedCellSize = dis.readFloat();
            minx = dis.readFloat();
            miny = dis.readFloat();
            minz = dis.readFloat();
            lx = dis.readInt();
            ly = dis.readInt();
            lz = dis.readInt();

            full = dis.readInt();
            compressed = dis.readInt();
            byte[] bytes = new byte[compressed];
            dis.read(bytes);

            // decode from RLE
            // voxels = RLE.decode(voxels);
            // use LZ4, a bit better then RLE, instance is cached by the factory
            LZ4Factory factory = LZ4Factory.fastestInstance();
            LZ4FastDecompressor decompressor = factory.fastDecompressor();
            bytes = decompressor.decompress(bytes, full);

            loadedBitSet = new BitSet(bytes.length * 8);
            for (int v = 0; v < bytes.length; v++) {
                for (int i = 0; i < 8; i++) {
                    if ((bytes[v] & (1 << i)) > 0) {
                        loadedBitSet.set(v * 8 + i);
                    }
                }
            }
        }

        Point3f min = new Point3f(minx, miny, minz);
        Tuple3i size = new Vector3i(lx, ly, lz);

        return new Volume(loadedCellSize, min, size, loadedBitSet);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * The method computes cross-section of a volume using a plane which is obtained from the specified direction and up
     * vector. The cross-section is computed by cutting a mesh which is obtained using marching cubes.
     *
     * @param position       the position of the cutting plane
     * @param dir            the direction vector for the cutting plane
     * @param dirUp          the up vector for the cutting plane
     * @param contourPoints  at the end this parameter will contain the number of contour points
     * @param incircleRadius at the end this parameter will contain the radius of the incircle for the computed contour
     * @param excircleRadius at the end this parameter will contain the radius of the excircle for the computed contour
     *
     * @return the contour shape as path 2D
     */
    public Path2D.Float crossSection(@NonNull Point3f position, @NonNull Vector3f dir, @NonNull Vector3f dirUp, @NonNull MutableInt contourPoints, @NonNull MutableFloat incircleRadius, @NonNull MutableFloat excircleRadius) {
        Plane3f plane = new Plane3f(dir, position);

        // Computes the mesh if not yet computed.
        if (mesh == null) {
            MarchingCubes mc = new MarchingCubes(new BitMatrix3D(data, size), 3);
            mesh = mc.generateMesh(cellSize, min);
        }

        ClippableMesh clippable = new ClippableMesh(mesh);
        List<List<Point3f>> contours = clippable.generateCappings(plane);

        Matrix3f basis = plane.getBasis(dirUp);
        Vector3f up = new Vector3f();
        Vector3f right = new Vector3f();
        basis.getRow(0, right);
        basis.getRow(1, up);

        Path2D.Float contour = null;
        for (List<Point3f> cs : contours) {
            float maxRadiusSq, minRadiusSq, radiusSq;
            contour = new Path2D.Float(Path2D.WIND_EVEN_ODD);
            contourPoints.setValue(cs.size());

            Point3f start = cs.get(0);
            start.sub(position);
            float x = VecmathUtils.dot(start, right);
            float y = VecmathUtils.dot(start, up);
            contour.moveTo(x, y);
            radiusSq = x * x + y * y;
            maxRadiusSq = radiusSq;
            minRadiusSq = radiusSq;

            for (int i = 1; i < cs.size(); i++) {
                Point3f p = new Point3f(cs.get(i));
                p.sub(position);
                x = VecmathUtils.dot(p, right);
                y = VecmathUtils.dot(p, up);
                contour.lineTo(x, y);
                radiusSq = x * x + y * y;
                maxRadiusSq = Math.max(maxRadiusSq, radiusSq);
                minRadiusSq = Math.min(minRadiusSq, radiusSq);
            }

            contour.closePath();
            excircleRadius.setValue(Math.sqrt(maxRadiusSq));
            incircleRadius.setValue(Math.sqrt(minRadiusSq));

            if (contour.contains(0, 0)) {
                contourPoints.setValue(cs.size());
                break;
            }
        }

        return contour;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the voxel occupancy for a specified location.
     *
     * @param x the X index of the requested voxel
     * @param y the Y index of the requested voxel
     * @param z the Z index of the requested voxel
     *
     * @return {@code true} if the voxel is occupied; {@code false} otherwise.
     */
    public boolean get(int x, int y, int z) {
        return data.get(x * size.y * size.z + y * size.z + z);
    }

    /**
     * Sets a new value for a specified voxel location.
     *
     * @param x   the X index of the voxel to be set
     * @param y   the Y index of the voxel to be set
     * @param z   the Z index of the voxel to be set
     * @param val the value to be set
     */
    public void set(int x, int y, int z, boolean val) {
        data.set(x * size.y * size.z + y * size.z + z, val);
    }

    /**
     * Returns a size of one voxel.
     *
     * @retirm the size of one voxel
     */
    public float getCellSize() {
        return cellSize;
    }

    /**
     * Returns a point defining the location of the volume.
     *
     * @retirm the minimum (bottom-left-front) point defining the location of the volume
     */
    public Point3f getMin() {
        return min;
    }

    /**
     * Returns a number of voxels in each direction.
     *
     * @retirm the number of voxels in each direction
     */
    public Tuple3i getSize() {
        return size;
    }

    /**
     * Returns voxel data.
     *
     * @retirm the voxel data
     */
    public BitSet getData() {
        return data;
    }

//==============================================================================
// Experimental code to find smoother tunnel centerline
//==============================================================================
//    public static List<Point3i> analyze(Volume volume) {
//        ImageStack stack = ImageStack.create(volume.size.x, volume.size.y, volume.size.z, 8);
//        for (int z = 0; z < volume.size.z; z++) {
//            for (int y = 0; y < volume.size.y; y++) {
//                for (int x = 0; x < volume.size.x; x++) {
//                    double value = volume.get(x, y, z) ? 255.0 : 0.0;
//                    stack.setVoxel(x, y, z, value);
//                }
//            }
//        }
//
//        //IJ.open("/home/xjurc/Fiji.app/tun_cl_002_1_6.tif");
//        new ImagePlus("Volume", stack).show();
//
//        MorphologicalErode3DPlugin erode = new MorphologicalErode3DPlugin();
//        MorphologicalDilate3DPlugin dilate = new MorphologicalDilate3DPlugin();
//
//        erode.run("");
//        erode.run("");
//        dilate.run("");
//        dilate.run("");
//
//        Skeletonize3D_ skeletonize = new Skeletonize3D_();
//        skeletonize.setup("", IJ.getImage());
//        skeletonize.run(IJ.getImage().getProcessor());
//
//        AnalyzeSkeleton_ analyze = new AnalyzeSkeleton_();
//        analyze.setup("", IJ.getImage());
//        SkeletonResult result = analyze.run(AnalyzeSkeleton_.NONE, false, true, null, true, false);
//
//        // Save the result
//        List<Point3i> voxels = new ArrayList<>();
//        List<Point> path = analyze.getShortestPathPoints()[0];
//        for (Point p : path) {
//            voxels.add(new Point3i(p.x, p.y, p.z));
//        }
//
//        return voxels;
//    }
}
