package cz.caver.controller.algorithm.surface;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.List;
import java.util.Set;
//import javax.media.opengl.GL2;

/**
 *
 */
public interface TrianglePatch {
    //pro pridavani do velkeho bufferu

    void setVertsOffset(int offset);

    void setNormalsOffset(int offset);

    void setIndicesOffset(int offset);

    int getVertsOffset();

    int getNormalsOffset();

    int getIndicesOffset();
    
    Sphere[] getDefiningSpheres();

    //neni treba nastavovat offsety
    void AddToBuffers(FloatBuffer vb, FloatBuffer nb);

    void AddToBuffers(IntBuffer ib);

    void AddToBuffers(FloatBuffer vb, FloatBuffer nb, IntBuffer ib);
    
    void AddToColoringBuffers(FloatBuffer cb);

    //vrati plat, ktery "zasije" mezeru mezi odpovidajicimi hranicemi
    List<Integer> connectBorders(TrianglePatch second);

    Set<List<Integer>> getBorders();

    List<Float> getVerts();

    List<Integer> getInds();

    //velikost pole vrcholu a indexu
    int getVertArraySize();

    int getIndArraySize();
//    //jen glvertex apod. v immediate modu
//    void immediateShow(GL2 gl);
//    //pro debugovaci ucely, obsahuje i glBegin glEnd
//    void debugShow(GL2 gl);
}
