package cz.caver.controller.algorithm.lsms;

import com.caversoft.core.vecmath.Vector3i;
import java.util.BitSet;
import javax.vecmath.Point3i;
import javax.vecmath.Tuple3i;

/**
 * 3D cube shaped binary matrix, where every value is represented as a single
 * bit (not 1 Byte, like boolean). Ideal for representation of voxel grid.
 */
public class BitMatrix3D {

    private BitSet matrix;
    private Tuple3i size;

    /**
     * Initializes the matrix, given size of one side (therefore, total number
     * of elements will be size^3).
     *
     * @param size Size of one side of the cube matrix.
     */
    public BitMatrix3D(int size) {
        this.size = new Point3i(size, size, size);
        matrix = new BitSet(size * size * size);
    }

    public BitMatrix3D(BitMatrix3D other) {
        if (other != null) {
            this.size = other.size;
            this.matrix = (BitSet) other.matrix.clone();
        }
    }

    public BitMatrix3D(Tuple3i size) {
        this.size = size;
        matrix = new BitSet(size.x * size.y * size.z);
    }
    
    public BitMatrix3D(BitSet values, Tuple3i size) {
        matrix = values;
        this.size = new Vector3i(size.x, size.y, size.z);
    }

    public boolean get(int x, int y, int z) {
        return matrix.get(x * size.y * size.z + y * size.z + z);
    }

    public void set(int x, int y, int z, boolean val) {
        matrix.set(x * size.y * size.z + y * size.z + z, val);
    }
    
    public void flip(){
        matrix.flip(0,size.x*size.y*size.z);
    }

    /**
     * Get the BitSet representation of matrix, which allows you to preform
     * quick logical operations on all bits.
     *
     * @return Pointer to BitSet ecnapsulated in this class (not a copy!)
     */
    public BitSet getValues() {
        return matrix;
    }

    public Tuple3i getSize() {
        return size;
    }

    public int getTotalSize() {
        return size.x * size.y * size.z;
    }
}
