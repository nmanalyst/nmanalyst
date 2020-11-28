package cz.caver.asymmetric.crosssection;

import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.vecmath.Plane3f;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.core.vecmath.Vector3i;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.asymmetric.mesh.ClippableMesh;
import cz.caver.controller.algorithm.lsms.BitMatrix3D;
import cz.caver.controller.algorithm.lsms.LevelSetSurface;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.marchingcubes.MarchingCubes;
import cz.caver.renderer.util.levelsetsurf.DetailedTunnelIDAnalyzer;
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

    private float cellSize;
    private Point3f min;
    private Tuple3i size;
    private BitSet data;
    private Mesh mesh;

    public Volume(float cellSize, Point3f min, Tuple3i size, BitSet data) {
        this.cellSize = cellSize;
        this.min = min;
        this.size = size;
        this.data = data;
    }

    public float getCellSize() {
        return cellSize;
    }

    public Point3f getMin() {
        return min;
    }

    public Tuple3i getSize() {
        return size;
    }

    public BitSet getData() {
        return data;
    }

    public boolean get(int x, int y, int z) {
        return data.get(x * size.y * size.z + y * size.z + z);
    }

    public void set(int x, int y, int z, boolean val) {
        data.set(x * size.y * size.z + y * size.z + z, val);
    }

    /**
     * The method computes cross-section of a volume using a plane which is obtained from the specified direction and up
     * vector. The cross-section is computed by cutting a mesh which is obtained using marching cubes.
     *
     * @param position       the position of the cutting plane
     * @param dir            the direction vector for the cutting plane
     * @param dirUp          the up vector for the cutting plane
     * @param contourPoints  at the end of the method this will contain the number of contour points
     * @param incircleRadius at the end of the method this will contain the radius of an incircle for the computed
     *                       contour
     * @param excircleRadius at the end of the method this will contain the radius of excircle for the computed contour
     *
     * @return the contour shape as path 2D
     */
    public Path2D.Float crossSection(Point3f position, Vector3f dir, Vector3f dirUp, MutableInt contourPoints, MutableFloat incircleRadius, MutableFloat excircleRadius) {
        Plane3f plane = new Plane3f(dir, position);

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
            // DEBUG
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

    public static void save(File dir, Tunnel tunnel, TunnelSnapshot ts) throws IOException {
        save(dir, tunnel, ts, null, null);
    }

    public static void save(File dir, Tunnel tunnel, TunnelSnapshot ts,
            MutableInt uncompressed, MutableInt compressed) throws IOException {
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

        int headerSize = 32;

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

            if (uncompressed != null) {
                uncompressed.setValue(headerSize + bytes.length);
            }

            // compress
//            bytes = RLE.encode(bytes);
            // use LZ4, a bit better then RLE, instance is cached by the factory
            LZ4Factory factory = LZ4Factory.fastestInstance();
            LZ4Compressor compressor = factory.fastCompressor();
            bytes = compressor.compress(bytes);

            dos.writeInt(bytes.length);
            dos.write(bytes);

            if (compressed != null) {
                compressed.setValue(headerSize + bytes.length);
            }
        }
    }

    /**
     * Loads previously stored volume from disk.
     *
     * @param dir
     * @param tunnel
     * @param keyframe starts from 1, keeps CAVER 3.0 snapshot naming convetion
     *
     * @return
     *
     * @throws IOException
     */
    public static Volume load(File dir, Tunnel tunnel, int keyframe) throws IOException {
        File file = new File(dir.getAbsolutePath(), tunnel.getName() + "_" + keyframe + ".dat");
        return load(file);
    }

    public static Volume load(File file) throws IOException {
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
//            voxels = RLE.decode(voxels);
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

    /*
     * Experimental code to find smoother tunnel centerline
     */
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
