package cz.caver.controller.algorithm.surface;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
//import javax.media.opengl.GL2;

/**
 * Class storing local data for adding.
 */
public abstract class AbstractTrianglePatch implements TrianglePatch {
    //lokalni data pro pridavani, vse public, cela trida je spis datova struktura

    protected List<Float> verts;
    protected List<Float> normals;
    protected List<Integer> indices;
    //relativni vzdalenosti od prislusnych atomu pro obarveni
    protected List<Float> coloringInfo;
    //offsety ve velkem bufferu
    protected int vertOffset, indOffset, normOffset;
    protected Set<List<Integer>> borders;
    
    //urcujici atomy - vrcholy trojuhelniku, konce hran atd
    protected Sphere[] definingSpheres;

    @Override
    public void setVertsOffset(int offset) {
        vertOffset = offset;
    }

    @Override
    public void setNormalsOffset(int offset) {
        normOffset = offset;
    }

    @Override
    public void setIndicesOffset(int offset) {
        indOffset = offset;
    }

    @Override
    public int getVertsOffset() {
        return vertOffset;
    }

    @Override
    public int getNormalsOffset() {
        return normOffset;
    }

    @Override
    public int getIndicesOffset() {
        return indOffset;
    }

    @Override
    public void AddToBuffers(FloatBuffer vb, FloatBuffer nb, IntBuffer ib) {
        AddToBuffers(vb, nb);
        AddToBuffers(ib);
    }

    @Override
    public void AddToBuffers(FloatBuffer vb, FloatBuffer nb) {
        vertOffset = vb.position();
        normOffset = nb.position();

        for (Float v : verts) {
            vb.put(v);
        }

        for (Float n : normals) {
            nb.put(n);
        }
    }

    @Override
    public void AddToBuffers(IntBuffer ib) {
        indOffset = ib.position();

        int ivOffset = vertOffset / 3;
        for (Integer i : indices) {
            ib.put(ivOffset + i);
        }
    }
    
    @Override
    public void AddToColoringBuffers(FloatBuffer cb)
    {
        for (Float c : coloringInfo)
        {
            cb.put(c);
        }
    }

    @Override
    public Set<List<Integer>> getBorders() {
        return Collections.unmodifiableSet(borders);
    }

    @Override
    public List<Float> getVerts() {
        return Collections.unmodifiableList(verts);
    }

    @Override
    public List<Integer> getInds() {
        return Collections.unmodifiableList(indices);
    }
    
    @Override
    public Sphere[] getDefiningSpheres()
    {
        return definingSpheres;
    }

    @Override
    public List<Integer> connectBorders(TrianglePatch second) {
        //smer prochazeni druhe hranice
        boolean inverted = false;
        float min = -1;

        Set<List<Integer>> secondBorders = second.getBorders();
        List<Float> secondVerts = second.getVerts();
        List<Integer> firstBorder = null;
        List<Integer> secondBorder = null;
        for (List<Integer> border : borders) {
            for (List<Integer> sBorder : secondBorders) {
                //TODO: odstranit
                if (border.isEmpty() || sBorder.isEmpty()) {
                    break;
                }
                //krajni vrcholy hranic
                int ibF = border.get(0);
                int ibL = border.get(border.size() - 1);
                int isF = sBorder.get(0);
                int isL = sBorder.get(sBorder.size() - 1);

                float[] vbF = new float[]{verts.get(ibF * 3), verts.get(ibF * 3 + 1), verts.get(ibF * 3 + 2)};
                float[] vbL = new float[]{verts.get(ibL * 3), verts.get(ibL * 3 + 1), verts.get(ibL * 3 + 2)};
                float[] vsF = new float[]{secondVerts.get(isF * 3), secondVerts.get(isF * 3 + 1), secondVerts.get(isF * 3 + 2)};
                float[] vsL = new float[]{secondVerts.get(isL * 3), secondVerts.get(isL * 3 + 1), secondVerts.get(isL * 3 + 2)};

                //spocita normu rozdilu koncovych bodu
                float norm1 = SurfaceLibrary.uncheckedGetSquaredDistance(vbF, vsF) + SurfaceLibrary.uncheckedGetSquaredDistance(vbL, vsL);
                float norm2 = SurfaceLibrary.uncheckedGetSquaredDistance(vbF, vsL) + SurfaceLibrary.uncheckedGetSquaredDistance(vbL, vsF);

                float norm = Math.min(norm1, norm2);

                if (norm < min || min < 0) {
                    min = norm;
                    inverted = norm2 < norm1;
                    firstBorder = border;
                    secondBorder = sBorder;
                }
            }
        }

        if (firstBorder == null) {
            return null;
        }

        if (inverted) {
            List<Integer> temp = new LinkedList<Integer>(secondBorder);
            Collections.reverse(temp);
            secondBorder = temp;
        }

        //vhodnejsi pro prochazeni
        Integer[] fArray = new Integer[firstBorder.size()];
        fArray = firstBorder.toArray(fArray);
        Integer[] sArray = new Integer[secondBorder.size()];
        sArray = secondBorder.toArray(sArray);

        List<Integer> result = new LinkedList<Integer>();
        int fi = 0, si = 0;
        int fOffset = vertOffset / 3;
        int sOffset = second.getVertsOffset() / 3;

        //"zasije" mezeru mezi hranicemi
        float[] oldFPoint = new float[]{verts.get(fArray[0] * 3), verts.get(fArray[0] * 3 + 1), verts.get(fArray[0] * 3 + 2)};
        float[] oldSPoint = new float[]{secondVerts.get(sArray[0] * 3), secondVerts.get(sArray[0] * 3 + 1), secondVerts.get(sArray[0] * 3 + 2)};

        while (fi < fArray.length && si < sArray.length) {
            int tempF = fi < fArray.length - 1 ? fi + 1 : fi;
            int tempS = si < sArray.length - 1 ? si + 1 : si;

            float[] fPoint = new float[]{verts.get(fArray[tempF] * 3), verts.get(fArray[tempF] * 3 + 1), verts.get(fArray[tempF] * 3 + 2)};
            float[] sPoint = new float[]{secondVerts.get(sArray[tempS] * 3), secondVerts.get(sArray[tempS] * 3 + 1), secondVerts.get(sArray[tempS] * 3 + 2)};

            if (SurfaceLibrary.uncheckedGetSquaredDistance(sPoint, oldFPoint) < SurfaceLibrary.uncheckedGetSquaredDistance(fPoint, oldSPoint)) {
                result.add(sArray[si] + sOffset);
                result.add(fArray[fi] + fOffset);
                result.add(sArray[tempS] + sOffset);
                si++;
                oldSPoint = sPoint;
            } else {
                result.add(fArray[fi] + fOffset);
                result.add(sArray[si] + sOffset);
                result.add(fArray[tempF] + fOffset);
                fi++;
                oldFPoint = fPoint;
            }
        }

        return result;
    }

    @Override
    public int getVertArraySize() {
        return verts.size();
    }

    @Override
    public int getIndArraySize() {
        return indices.size();
    }
//    @Override
//    public void immediateShow(GL2 gl) {
//        for (Integer i: indices) {
//            gl.glNormal3f(normals.get(i*3), normals.get(i*3+1), normals.get(i*3+2));
//            gl.glVertex3f(verts.get(i*3), verts.get(i*3+1), verts.get(i*3+2));
//        }
//    }
//    @Override
//    public void debugShow(GL2 gl) {
//        gl.glColor3f(0,1,0);
//        gl.glBegin(GL2.GL_TRIANGLES);
//        immediateShow(gl);
//        gl.glEnd();
//        gl.glColor3f(1,0,0);
//        gl.glDisable(GL2.GL_LIGHTING);
//        for (List<Integer> border: borders) {
//            gl.glBegin(GL2.GL_LINE_STRIP);
//            for (Integer ind: border) {
//                gl.glVertex3f(verts.get(ind*3), verts.get(ind*3+1), verts.get(ind*3+2));
//            }
//            gl.glEnd();
//        }
//        gl.glEnable(GL2.GL_LIGHTING);
//    }
}
