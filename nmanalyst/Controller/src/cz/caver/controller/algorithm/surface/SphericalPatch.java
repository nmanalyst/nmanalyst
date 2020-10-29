package cz.caver.controller.algorithm.surface;

import java.util.ArrayList;
//import javax.media.opengl.GL2;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 *
 */
public class SphericalPatch {
    //z jednotkove krychle

    private int edgeSegments;
    private float[] verts;
    private int[] faces;
    private float resolution;
    //hranice sousedu vertexu
    private List<Set<Integer>> neighborList;
    //trojuhelniky - ke kazde dvojici vrcholu mnozina vrcholu tretich
    private Map<Integer, Map<Integer, Set<Integer>>> triangleMap;

//    public SphericalPatch(int edgeSegments) {
//        this.edgeSegments = edgeSegments;
//
//        //sestaveni jednotkove krychle
//        float step = 1.0f / edgeSegments;
//
//        //Sphere unitSphere = new Sphere(0,0,0,1);
//
//        int vindex = 0;
//        int edgeVerts = edgeSegments + 1;
//        int voffset = edgeVerts*edgeVerts*3;
//        verts = new float[((edgeVerts)*(edgeVerts)*2 + 4 * (edgeSegments) * (edgeSegments-1))*3];
//
//        int fvoffset = edgeVerts*edgeVerts;
//        int findex = 0;
//        int foffset = edgeSegments*edgeSegments*6;
//
//        faces = new int[edgeSegments*edgeSegments*36];
//        float[] point = new float[3];
//        //2 steny
//        for (int i = 0; i < edgeVerts; i++) {
//            for (int j = 0; j < edgeVerts; j++) {
//                int fvindex = (i*edgeVerts+j);
//                vindex = fvindex*3;
//                point[0] = -0.5f + i * step;
//                point[1] = -0.5f + j * step;
//                point[2] = -0.5f;
//
//                SurfaceLibrary.uncheckedNormalizeModify(point);
//
//                verts[vindex] = verts[voffset + vindex] = point[0];
//                verts[vindex+1] = verts[voffset + vindex+1] = point[1];
//                verts[vindex+2] =  point[2];
//                verts[voffset + vindex+2] = -point[2];
//
//                if (i>0&&j>0) {
//                    faces[findex] = fvindex;
//                    faces[findex+1] = fvindex - 1;
//                    faces[findex+2] = fvindex - edgeVerts - 1;
//
//                    faces[findex+3] = fvindex - edgeVerts - 1;
//                    faces[findex+4] = fvindex - edgeVerts;
//                    faces[findex+5] = fvindex;
//
//                    faces[foffset+findex] = fvoffset+fvindex;
//                    faces[foffset+findex+1] = fvoffset+fvindex - edgeVerts;
//                    faces[foffset+findex+2] = fvoffset+fvindex - 1;
//
//                    faces[foffset+findex+3] = fvoffset+fvindex - 1;
//                    faces[foffset+findex+4] = fvoffset+fvindex - edgeVerts;
//                    faces[foffset+findex+5] = fvoffset+fvindex - edgeVerts - 1;
//
//                    findex+=6;
//                }
//            }
//        }
//        int secondFace = fvoffset;
//        voffset*=2;
//        foffset*=2;
//        fvoffset*=2;
//        findex = 0;
//        //"vypln" mezi nimi
//        for (int i = 1; i < edgeSegments; i++) {
//            float z = -0.5f + i*step;
//            int fvindex = (i-1)*4*edgeSegments;
//            vindex = fvindex*3;
//            for (int j = 0; j< edgeSegments; j++) {
//                point[0] = -0.5f + j*step;
//                point[1] = 0.5f;
//                point[2] = z;
//
//                SurfaceLibrary.uncheckedNormalizeModify(point);
//
//                verts[voffset+vindex+j*3] = point[0];
//                verts[voffset+vindex+j*3+1] = point[1];
//                verts[voffset+vindex+j*3+2] = point[2];
//
//                verts[voffset+vindex + edgeSegments*3 + j*3] = point[1];
//                verts[voffset+vindex + edgeSegments*3 + j*3+1] = -point[0];
//                verts[voffset+vindex + edgeSegments*3 + j*3+2] = point[2];
//
//                verts[voffset+vindex + edgeSegments*6 + j*3] = -point[0];
//                verts[voffset+vindex + edgeSegments*6 + j*3+1] = -point[1];
//                verts[voffset+vindex + edgeSegments*6 + j*3+2] = point[2];
//
//                verts[voffset+vindex + edgeSegments*9 + j*3] = -point[1];
//                verts[voffset+vindex + edgeSegments*9 + j*3+1] = point[0];
//                verts[voffset+vindex + edgeSegments*9 + j*3+2] = point[2];
//
//                //vnitrek
//                if (i>1&&j>0) {
//                    for (int k = 0; k<4; k++) {
//                        faces[foffset + findex+k*6] = fvoffset+fvindex+j+k*edgeSegments;
//                        faces[foffset + findex+k*6 + 1] = fvoffset+fvindex+j-edgeSegments*4+k*edgeSegments;
//                        faces[foffset + findex+k*6 + 2] = fvoffset+fvindex+j-1+k*edgeSegments;
//
//                        faces[foffset + findex+k*6 + 3] = fvoffset+fvindex+j-1+k*edgeSegments;
//                        faces[foffset + findex+k*6 + 4] = fvoffset+fvindex+j-edgeSegments*4+k*edgeSegments;
//                        faces[foffset + findex+k*6 + 5] = fvoffset+fvindex+j-edgeSegments*4-1+k*edgeSegments;
//                    }
//
//                    findex+=24;
//
//                    if (j==edgeSegments-1) {
//                        for (int k = 0; k<4; k++) {
//                            faces[foffset + findex+k*6] = fvoffset+fvindex+j+k*edgeSegments;
//                            faces[foffset + findex+k*6 + 1] = fvoffset+fvindex+((k+1)%4)*edgeSegments;
//                            faces[foffset + findex+k*6 + 2] = fvoffset+fvindex-4*edgeSegments+((k+1)%4)*edgeSegments;
//
//                            faces[foffset + findex+k*6 + 3] = fvoffset+fvindex+j+k*edgeSegments;
//                            faces[foffset + findex+k*6 + 4] = fvoffset+fvindex-4*edgeSegments+((k+1)%4)*edgeSegments;
//                            faces[foffset + findex+k*6 + 5] = fvoffset+fvindex+j-edgeSegments*4+k*edgeSegments;
//                        }
//
//                        findex+=24;
//                    }
//                }
//                if ((i==1 || i==edgeSegments-1) && j>0) {
//                    boolean first = i==1;
//                    int bord1[] = new int[]{
//                        j*edgeVerts-1+edgeVerts,
//                        edgeVerts*edgeVerts-j-1,
//                        (edgeVerts-j)*edgeVerts-edgeVerts,
//                        j};
//                    int bord2[] = new int[]{
//                        j*edgeVerts-1,
//                        edgeVerts*edgeVerts-j,
//                        (edgeVerts-j)*edgeVerts,
//                        j-1};
//
//                    if (first) for (int k = 0; k<4; k++) {
//                        faces[foffset + findex+k*6] = fvoffset+fvindex+j+k*edgeSegments;
//                        faces[foffset + findex+k*6 + 1] = bord1[k];
//                        faces[foffset + findex+k*6 + 2] = fvoffset+fvindex+j-1+k*edgeSegments;
//
//                        faces[foffset + findex+k*6 + 3] = fvoffset+fvindex+j-1+k*edgeSegments;
//                        faces[foffset + findex+k*6 + 4] = bord1[k];
//                        faces[foffset + findex+k*6 + 5] = bord2[k];
//                    } else for (int k = 0; k<4; k++) {
//                        faces[foffset + findex+k*6] = fvoffset+fvindex+j+k*edgeSegments;
//                        faces[foffset + findex+k*6 + 1] = fvoffset+fvindex+j-1+k*edgeSegments;
//                        faces[foffset + findex+k*6 + 2] = bord2[k] + secondFace;
//
//                        faces[foffset + findex+k*6 + 3] = bord2[k] + secondFace;
//                        faces[foffset + findex+k*6 + 4] = bord1[k] + secondFace;
//                        faces[foffset + findex+k*6 + 5] = fvoffset+fvindex+j+k*edgeSegments;
//                    }
//
//                    findex += 24;
//
//                    if (j==edgeSegments-1) {
//                        int[] corner = new int[]{edgeVerts*edgeVerts-1,edgeVerts*edgeVerts-edgeVerts,0,edgeVerts-1};
//                        if (first) for (int k = 0; k<4; k++) {
//                            faces[foffset + findex+k*6] = fvoffset+fvindex+j+k*edgeSegments;
//                            faces[foffset + findex+k*6 + 1] = fvoffset+fvindex+((k+1)%4)*edgeSegments;
//                            faces[foffset + findex+k*6 + 2] = corner[k];
//
//                            faces[foffset + findex+k*6 + 3] = corner[k];
//                            faces[foffset + findex+k*6 + 4] = bord1[k];
//                            faces[foffset + findex+k*6 + 5] = fvoffset+fvindex+j+k*edgeSegments;
//                        } else for (int k = 0; k<4; k++) {
//                            faces[foffset + findex+k*6] = fvoffset+fvindex+j+k*edgeSegments;
//                            faces[foffset + findex+k*6 + 2] = fvoffset+fvindex+((k+1)%4)*edgeSegments;
//                            faces[foffset + findex+k*6 + 1] = bord1[k] + secondFace;
//
//                            faces[foffset + findex+k*6 + 4] = bord1[k] + secondFace;
//                            faces[foffset + findex+k*6 + 3] = fvoffset+fvindex+((k+1)%4)*edgeSegments;
//                            faces[foffset + findex+k*6 + 5] = corner[k] + secondFace;
//                        }
//
//                        findex+=24;
//                    }
//                }
//            }
//        }
//        makeNeighborList();
//    }
    public SphericalPatch(int edgeSegments, float resolution) {
        this.resolution = resolution;
        this.edgeSegments = edgeSegments;

        Sphere unitSphere = new Sphere(0, 0, 0, 1);

        int vertSize = 2 + edgeSegments * 4;
        for (int i = edgeSegments - 1; i > 0; i--) {
            vertSize += i * 8;
        }
        vertSize *= 3;

        int faceSize = edgeSegments * 8;
        for (int i = edgeSegments - 1; i > 0; i--) {
            faceSize += i * 16;
        }
        faceSize *= 3;
        verts = new float[vertSize];
        int vindex = 0;
        faces = new int[faceSize];
        int findex = 0;
        float[] point = new float[3];

        float step = 1.0f / edgeSegments;
        //"ram" - ctverec uprostred
        for (int i = 0; i < 4; i++) {
            int xs = (i % 2 == i / 2) ? 1 : -1;
            int ys = (i / 2 == 0) ? 1 : -1;
            float startx = xs;
            float starty = ys;
            float stepx = (-xs - ys) * step;
            float stepy = (xs - ys) * step;
            for (int j = 0; j < edgeSegments; j++) {
                point[0] = startx + stepx * j;
                point[1] = starty + stepy * j;
                point[2] = 0;

                point = SurfaceLibrary.uncheckedProject(point, unitSphere);

                verts[vindex++] = point[0];
                verts[vindex++] = point[1];
                verts[vindex++] = point[2];
            }
        }

        float diag = (float) Math.sqrt(2);

        for (int side = 0; side < 2; side++) {
            int dir = side == 0 ? 1 : -1;
            int oldVi = 0;
            for (int slice = 1; slice < edgeSegments; slice++) {
                float newHalfL = (edgeSegments - slice) / ((float) edgeSegments);
                float shift = 1 - newHalfL;

                int newSegs = edgeSegments - slice;
                int nextoVi = vindex / 3;
                int oldSegs = newSegs + 1;

                for (int i = 0; i < 4; i++) {
                    int xs = (i % 2 == i / 2) ? 1 : -1;
                    int ys = (i / 2 == 0) ? 1 : -1;
                    float startx = xs - shift * xs;
                    float starty = ys - shift * ys;
                    float stepx = (-xs - ys) * step;
                    float stepy = (xs - ys) * step;
                    for (int j = 0; j < newSegs; j++) {
                        point[0] = startx + stepx * j;
                        point[1] = starty + stepy * j;
                        point[2] = (diag / edgeSegments) * slice * dir;

                        point = SurfaceLibrary.uncheckedProject(point, unitSphere);

                        faces[findex++] = oldVi + i * oldSegs + j + side;
                        faces[findex++] = oldVi + i * oldSegs + j + 1 - side;
                        faces[findex++] = vindex / 3;

                        faces[findex++] = nextoVi + (i * newSegs + j + side) % (4 * newSegs);
                        faces[findex++] = oldVi + i * oldSegs + j + 1;
                        faces[findex++] = nextoVi + (i * newSegs + j + 1 - side) % (4 * newSegs);

                        verts[vindex++] = point[0];
                        verts[vindex++] = point[1];
                        verts[vindex++] = point[2];
                    }
                    faces[findex + side] = oldVi + (i + 1) * oldSegs - 1;
                    faces[findex + 1 - side] = oldVi + ((i + 1) % 4) * oldSegs;
                    findex += 2;
                    faces[findex++] = nextoVi + ((i + 1) % 4) * newSegs;
                }

                oldVi = nextoVi;
            }
            verts[vindex++] = 0;
            verts[vindex++] = 0;
            verts[vindex++] = dir;

            for (int i = 0; i < 4; i++) {
                faces[findex++] = vindex / 3 - 5 + (i + side) % 4;
                faces[findex++] = vindex / 3 - 5 + (i + 1 - side) % 4;
                faces[findex++] = vindex / 3 - 1;
            }
        }

        makeNeighborList();
    }

    public float getResolution() {
        return resolution;
    }

    public int getEdgeSegments() {
        return edgeSegments;
    }

    private void makeNeighborList() {
        neighborList = new ArrayList<Set<Integer>>();
        triangleMap = new HashMap<Integer, Map<Integer, Set<Integer>>>();
        for (int i = 0; i < verts.length / 3; i++) {
            neighborList.add(new HashSet<Integer>());
            triangleMap.put(i, new HashMap<Integer, Set<Integer>>());
        }

        for (int i = 0; i < faces.length; i += 3) {
            Integer fst = faces[i];
            Integer snd = faces[i + 1];
            Integer trd = faces[i + 2];

            neighborList.get(fst).add(snd);
            neighborList.get(fst).add(trd);

            neighborList.get(snd).add(fst);
            neighborList.get(snd).add(trd);

            neighborList.get(trd).add(snd);
            neighborList.get(trd).add(fst);

            Map<Integer, Set<Integer>> tmap = triangleMap.get(fst);
            if (!tmap.containsKey(snd)) {
                tmap.put(snd, new HashSet<Integer>());
            }
            tmap.get(snd).add(trd);
            if (!tmap.containsKey(trd)) {
                tmap.put(trd, new HashSet<Integer>());
            }
            tmap.get(trd).add(snd);

            tmap = triangleMap.get(snd);
            if (!tmap.containsKey(fst)) {
                tmap.put(fst, new HashSet<Integer>());
            }
            tmap.get(fst).add(trd);
            if (!tmap.containsKey(trd)) {
                tmap.put(trd, new HashSet<Integer>());
            }
            tmap.get(trd).add(fst);

            tmap = triangleMap.get(trd);
            if (!tmap.containsKey(fst)) {
                tmap.put(fst, new HashSet<Integer>());
            }
            tmap.get(fst).add(snd);
            if (!tmap.containsKey(snd)) {
                tmap.put(snd, new HashSet<Integer>());
            }
            tmap.get(snd).add(fst);
        }
    }

    public List<Set<Integer>> getNeighborList() {
        return Collections.unmodifiableList(neighborList);
    }

    public Map<Integer, Map<Integer, Set<Integer>>> getTriangleMap() {
        return Collections.unmodifiableMap(triangleMap);
    }

    //TODO: bez kopie?
    public float[] getVertsCopy() {
        return Arrays.copyOf(verts, verts.length);
    }

    public int[] getFacesCopy() {
        return Arrays.copyOf(faces, faces.length);
    }
//    public void deb_show(GL2 gl) {
//        gl.glEnable(GL2.GL_CULL_FACE);
//        gl.glPolygonMode(GL2.GL_FRONT, GL2.GL_LINE);
//        gl.glDisable(GL2.GL_LIGHTING);
//        gl.glBegin(GL2.GL_POINTS);
//        for (int i=0; i<verts.length; i+=3) {
//            gl.glVertex3fv(verts,i);
//        }
//        gl.glEnd();
//        gl.glBegin(GL2.GL_TRIANGLES);
//        for (int i=0; i<faces.length; i+=3) {
//            gl.glVertex3fv(verts,faces[i]*3);
//            gl.glVertex3fv(verts,faces[i+1]*3);
//            gl.glVertex3fv(verts,faces[i+2]*3);
//        }
//        gl.glEnd();
//        gl.glEnable(GL2.GL_LIGHTING);
//    }
}
