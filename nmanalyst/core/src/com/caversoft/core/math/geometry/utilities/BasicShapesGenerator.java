package com.caversoft.core.math.geometry.utilities;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import static java.lang.Math.sqrt;
import java.util.*;

/**
 * Creates and returns basic geometric shapes (sphere, etc.).
 */
public final class BasicShapesGenerator {

    /**
     * Creates a new instance of BasicShapesGenerator.
     */
    public BasicShapesGenerator() {
    }

    /**
     * Creates a unit sphere.
     *
     * @param divideEps optimization factor (used for float comparing) divideEps
     * is epsilon value for optimization and enables to join vertices that are
     * close enough (epsilon is the treshold)
     * @param divisionSteps how many times perform subdivision
     */
    public static Mesh createUnitSphere(int divisionSteps) {
        // TODO remove arraylistr, add primitives directly to mesh
        ArrayList<Vertex> sphereVertices = new ArrayList<>();
        ArrayList<Face> sphereFaces = new ArrayList<>();
        //                                 x      y      z     nx     ny     nz
        sphereVertices.add(new Vertex(0f, 0f, 1f, 0f, 0f, 1f)); // top Az
        sphereVertices.add(new Vertex(-.707f, 0f, .707f, -.707f, 0f, .707f)); // <-x, Az
        sphereVertices.add(new Vertex(0f, -.707f, .707f, 0f, -.707f, .707f)); // <-y Az
        sphereVertices.add(new Vertex(.707f, 0f, .707f, .707f, 0f, .707f)); // x-> Az
        sphereVertices.add(new Vertex(0f, .707f, .707f, 0f, .707f, .707f)); // y-> Az
        sphereVertices.add(new Vertex(-1f, 0f, 0f, -1f, 0f, 0f)); // <-x
        sphereVertices.add(new Vertex(-.707f, -.707f, 0f, -.707f, -.707f, 0f)); // <-x <-y
        sphereVertices.add(new Vertex(0f, -1f, 0f, 0f, -1f, 0f)); // <-y
        sphereVertices.add(new Vertex(.707f, -.707f, 0f, .707f, -.707f, 0f)); // x-> <-y
        sphereVertices.add(new Vertex(1f, 0f, 0f, 1f, 0f, 0f)); // x->
        sphereVertices.add(new Vertex(.707f, .707f, 0f, .707f, .707f, 0f)); // x-> y->
        sphereVertices.add(new Vertex(0f, 1f, 0f, 0f, 1f, 0f)); // y->
        sphereVertices.add(new Vertex(-.707f, .707f, 0f, -.707f, .707f, 0f)); // <-x y->
        sphereVertices.add(new Vertex(-.707f, 0f, -.707f, -.707f, 0f, -.707f)); // <-x, Vz
        sphereVertices.add(new Vertex(0f, -.707f, -.707f, 0f, -.707f, -.707f)); // <-y Vz
        sphereVertices.add(new Vertex(.707f, 0f, -.707f, .707f, 0f, -.707f)); // x-> Vz
        sphereVertices.add(new Vertex(0f, .707f, -.707f, 0f, .707f, -.707f)); // y-> Vz
        sphereVertices.add(new Vertex(0f, 0f, -1f, 0f, 0f, -1f)); // bottom Vz

        //top half
        sphereFaces.add(new Face(0, 4, 1));
        sphereFaces.add(new Face(0, 1, 2));
        sphereFaces.add(new Face(0, 2, 3));
        sphereFaces.add(new Face(0, 3, 4));
        sphereFaces.add(new Face(4, 3, 10));
        sphereFaces.add(new Face(4, 10, 11));
        sphereFaces.add(new Face(4, 11, 12));
        sphereFaces.add(new Face(1, 4, 12));
        sphereFaces.add(new Face(1, 12, 5));
        sphereFaces.add(new Face(1, 5, 6));
        sphereFaces.add(new Face(1, 6, 2));
        sphereFaces.add(new Face(2, 6, 7));
        sphereFaces.add(new Face(2, 7, 8));
        sphereFaces.add(new Face(2, 8, 3));
        sphereFaces.add(new Face(3, 8, 9));
        sphereFaces.add(new Face(3, 9, 10));
        //bottom half
        sphereFaces.add(new Face(9, 15, 10));
        sphereFaces.add(new Face(15, 16, 10));
        sphereFaces.add(new Face(16, 11, 10));
        sphereFaces.add(new Face(16, 12, 11));
        sphereFaces.add(new Face(16, 13, 12));
        sphereFaces.add(new Face(13, 5, 12));
        sphereFaces.add(new Face(13, 6, 5));
        sphereFaces.add(new Face(13, 14, 6));
        sphereFaces.add(new Face(14, 7, 6));
        sphereFaces.add(new Face(14, 8, 7));
        sphereFaces.add(new Face(14, 15, 8));
        sphereFaces.add(new Face(15, 9, 8));
        sphereFaces.add(new Face(15, 17, 16));
        sphereFaces.add(new Face(16, 17, 13));
        sphereFaces.add(new Face(13, 17, 14));
        sphereFaces.add(new Face(14, 17, 15));

        Mesh mesh = new Mesh();
        mesh.setVertices(sphereVertices);
        mesh.setFaces(sphereFaces);
        for (int i = 0; i < divisionSteps; ++i) {
            mesh = divideSphere(mesh.getVertices(), mesh.getFaces());
            mesh = MeshUtilities.optimize(mesh);
        }
        return mesh;
    }

    /**
     * Creates stick beginning in (0,0,0) of radius 1, pointing in positive
     * direction of x, ending in (1,0,0).
     *
     * @param divideEps optimization factor (used for float comparing) divideEps
     * is epsilon value for optimization and enables to join vertices that are
     * close enough (epsilon is the treshold)
     * @param divisionSteps how many times perform subdivision
     */
    public static Mesh createCylinder(int divisionSteps) {
        // TODO remove arraylistr, add primitives directly to mesh
        ArrayList<Vertex> bodyVertices = new ArrayList<>();
        ArrayList<Face> bodyFaces = new ArrayList<>();

        bodyVertices.add(new Vertex(0f, 0f, -1f, 0f, 0f, -1f)); // top end    0
        bodyVertices.add(new Vertex(0f, -1f, 0f, 0f, -1f, 0f)); //            1
        bodyVertices.add(new Vertex(0f, 0f, 1f, 0f, 0f, 1f)); //            2
        bodyVertices.add(new Vertex(0f, 1f, 0f, 0f, 1f, 0f)); //            3
        bodyVertices.add(new Vertex(1f, 0f, -1f, 0f, 0f, -1f)); // bottom end 4
        bodyVertices.add(new Vertex(1f, -1f, 0f, 0f, -1f, 0f)); //            5
        bodyVertices.add(new Vertex(1f, 0f, 1f, 0f, 0f, 1f)); //            6
        bodyVertices.add(new Vertex(1f, 1f, 0f, 0f, 1f, 0f)); //            7

        bodyFaces.add(new Face(4, 0, 7));
        bodyFaces.add(new Face(7, 0, 3));
        bodyFaces.add(new Face(7, 3, 6));
        bodyFaces.add(new Face(6, 3, 2));
        bodyFaces.add(new Face(6, 2, 5));
        bodyFaces.add(new Face(5, 2, 1));
        bodyFaces.add(new Face(5, 1, 4));
        bodyFaces.add(new Face(4, 1, 0));

        Mesh mesh = new Mesh();
        mesh.setVertices(bodyVertices);
        mesh.setFaces(bodyFaces);
        for (int i = 0; i < divisionSteps; ++i) {
            mesh = divideCylinder(mesh.getVertices(), mesh.getFaces());
            mesh = MeshUtilities.optimize(mesh);
        }
        return mesh;
    }

    private static Mesh createStickSphere(int divisionSteps, boolean reverse, float pos) {
        // TODO remove arraylistr, add primitives directly to mesh
        ArrayList<Vertex> stickSphereVertices = new ArrayList<>();
        ArrayList<Face> stickSphereFaces = new ArrayList<>();
        Mesh mesh = new Mesh();

        //vertices of the top half of the sphere x      y      z     nx     ny     nz
        /* 4 sides
         stickSphereVertices.add(new Vertex(-1f * f, 0f, 0f, -1f * f, 0f, 0f)); //0
         stickSphereVertices.add(new Vertex(0f, 0f, 1f * f, 0f, 0f, 1f * f)); //1
         stickSphereVertices.add(new Vertex(0f, 1f * f, 0f, 0f, 1f * f, 0f)); //2
         stickSphereVertices.add(new Vertex(0f, 0f, -1f * f, 0f, 0f, -1f * f)); //3
         stickSphereVertices.add(new Vertex(0f, -1f * f, 0f, 0f, -1f * f, 0f)); //4
         * 
         *         //top cap
         stickSphereFaces.add(new Face(0, 1, 2));
         stickSphereFaces.add(new Face(0, 2, 3));
         stickSphereFaces.add(new Face(0, 3, 4));
         stickSphereFaces.add(new Face(0, 4, 1));
         */


        if (!reverse) {
            stickSphereVertices.add(new Vertex(-1f, 0f, 0f, -1f, 0f, 0f));
            stickSphereVertices.add(new Vertex(0f, 0f, 1f, 0f, 0f, 1f));
            float sin120 = (float) Math.sin(120 * Math.PI / 180.0);
            stickSphereVertices.add(new Vertex(0f, sin120, -0.5f, 0f, sin120, -0.5f));
            stickSphereVertices.add(new Vertex(0f, -sin120, -0.5f, 0f, -sin120, -0.5f));
        } else {
            stickSphereVertices.add(new Vertex(1f, 0f, 0f, 1f, 0f, 0f));
            for (int i = 0; i < 3; i++) {
                double ang = i * Math.PI * 2 / (double) 3 + Math.PI / (double) (3 * (int) Math.pow(2, divisionSteps));
                stickSphereVertices.add(new Vertex(0f, (float) Math.sin(ang), (float) Math.cos(ang),
                        0f, (float) Math.sin(ang), (float) Math.cos(ang)));
            }
        }

        stickSphereFaces.add(new Face(0, 1, 2));
        stickSphereFaces.add(new Face(0, 2, 3));
        stickSphereFaces.add(new Face(0, 3, 1));

        mesh.setVertices(stickSphereVertices);
        mesh.setFaces(stickSphereFaces);

        for (int i = 0; i < divisionSteps; ++i) {
            mesh = divideSphere(mesh.getVertices(), mesh.getFaces());
            mesh = MeshUtilities.optimize(mesh);
        }

        for (Vertex a : mesh.getVertices()) {
            a.x += pos;
        }

        if (reverse) {
            for (int i = 0; i < mesh.getFaces().size(); i++) {
                Face ff = mesh.getFaces().get(i);
                int tmp = ff.vertices[2];
                ff.vertices[2] = ff.vertices[0];
                ff.vertices[0] = tmp;
            }
        }

        return mesh;
    }

    private static Mesh createStickCylinder(int sides, float len, float pos) {
        Mesh mesh = new Mesh();

        /* //4 sides
         stickCylinderVertices.add(new Vertex(0f + pos, 0f, 1f, 0f, 0f, 1f));//0
         stickCylinderVertices.add(new Vertex(0f + pos, 1f, 0f, 0f, 1f, 0f));//1
         stickCylinderVertices.add(new Vertex(0f + pos, 0f, -1f, 0f, 0f, -1f));//2
         stickCylinderVertices.add(new Vertex(0f + pos, -1f, 0f, 0f, -1f, 0f));//3
         stickCylinderVertices.add(new Vertex(len + pos, 0f, 1f, 0f, 0f, 1f));//4
         stickCylinderVertices.add(new Vertex(len + pos, 1f, 0f, 0f, 1f, 0f));//5
         stickCylinderVertices.add(new Vertex(len + pos, 0f, -1f, 0f, 0f, -1f));//6
         stickCylinderVertices.add(new Vertex(len + pos, -1f, 0f, 0f, -1f, 0f));//7

         stickCylinderFaces.add(new Face(5, 1, 4));
         stickCylinderFaces.add(new Face(4, 1, 0));
         stickCylinderFaces.add(new Face(4, 0, 7));
         stickCylinderFaces.add(new Face(7, 0, 3));
         stickCylinderFaces.add(new Face(7, 3, 6));
         stickCylinderFaces.add(new Face(6, 3, 2));
         stickCylinderFaces.add(new Face(6, 2, 5));
         stickCylinderFaces.add(new Face(5, 2, 1));*/

        // n sides
        for (int i = 0; i < sides; i++) {
            double ang1 = i * Math.PI * 2 / (double) sides;
            double ang2 = i * Math.PI * 2 / (double) sides + Math.PI / (double) sides;
            mesh.addVertex(new Vertex(0f + pos, (float) Math.sin(ang1), (float) Math.cos(ang1),
                    0f, (float) Math.sin(ang1), (float) Math.cos(ang1)));
            mesh.addVertex(new Vertex(len + pos, (float) Math.sin(ang2), (float) Math.cos(ang2),
                    0f, (float) Math.sin(ang2), (float) Math.cos(ang2)));
            mesh.addFace(new Face(2 * i, 2 * i + 1, (2 * i + 2) % (2 * sides)));
            mesh.addFace(new Face(2 * i + 1, (2 * i + 2) % (2 * sides), (2 * i + 3) % (2 * sides)));
        }


//        mesh.setVertices(stickCylinderVertices);
//        mesh.setFaces(stickCylinderFaces);

//        for (int i = 0; i < divisionSteps; ++i) {
//            mesh = divideCylinder(mesh.getVertices(), mesh.getFaces());
//            mesh = MeshUtilities.optimize(mesh);
//        }

//        for (int i =0;i<help.faces.size();i++)
//        {
//            Face f = help.faces.get(i);
//            int tmp = f.vertices[2];
//            f.vertices[2] = f.vertices[0];
//            f.vertices[0] = tmp;
//        }

        return mesh;
    }

    public static Mesh createStick(int divisionSteps, float len) {
        Mesh sphs = createStickSphere(divisionSteps, false, 0);
        Mesh cyl = createStickCylinder(3 * (int) Math.pow(2, divisionSteps), len * 2, 0);
        Mesh sphs2 = createStickSphere(divisionSteps, true, 2 * len);

        return sphs.join(cyl).join(sphs2);
    }

    public static Mesh createLine() {
        Mesh mesh = new Mesh(true);
        Vertex a = new Vertex(0, 0, 0);
        Vertex b = new Vertex(1, 0, 0);
        mesh.addVertex(a);
        mesh.addVertex(b);
        Face f = new Face(0, 1, 0);
        mesh.addFace(f);
        return mesh;
    }

    /**
     * Divides every face of a sphere into four.
     */
    private static Mesh divideSphere(List<Vertex> verts, List<Face> fcs) {
        Mesh ret = new Mesh();
        for (Face f : fcs) {
            Vertex fst = verts.get(f.vertices[0]);
            Vertex sec = verts.get(f.vertices[1]);
            Vertex trd = verts.get(f.vertices[2]);

            Vertex fstsec = new Vertex((fst.x + sec.x) / 2f, (fst.y + sec.y) / 2f, (fst.z + sec.z) / 2f, 0f, 0f, 0f);
            Vertex fsttrd = new Vertex((fst.x + trd.x) / 2f, (fst.y + trd.y) / 2f, (fst.z + trd.z) / 2f, 0f, 0f, 0f);
            Vertex sectrd = new Vertex((sec.x + trd.x) / 2f, (sec.y + trd.y) / 2f, (sec.z + trd.z) / 2f, 0f, 0f, 0f);

            float fstsecNormInv = 1f / fstsec.norm();
            fstsec.x *= fstsecNormInv;
            fstsec.y *= fstsecNormInv;
            fstsec.z *= fstsecNormInv;
            fstsec.nx = fstsec.x;
            fstsec.ny = fstsec.y;
            fstsec.nz = fstsec.z;

            float fsttrdNormInv = 1f / fsttrd.norm();
            fsttrd.x *= fsttrdNormInv;
            fsttrd.y *= fsttrdNormInv;
            fsttrd.z *= fsttrdNormInv;
            fsttrd.nx = fsttrd.x;
            fsttrd.ny = fsttrd.y;
            fsttrd.nz = fsttrd.z;

            float sectrdNormInv = 1f / sectrd.norm();
            sectrd.x *= sectrdNormInv;
            sectrd.y *= sectrdNormInv;
            sectrd.z *= sectrdNormInv;
            sectrd.nx = sectrd.x;
            sectrd.ny = sectrd.y;
            sectrd.nz = sectrd.z;

            ret.addVertex(fst);
            ret.addVertex(sec);
            ret.addVertex(trd);
            ret.addVertex(fstsec);
            ret.addVertex(fsttrd);
            ret.addVertex(sectrd);
            int end = ret.getVertices().size();
            ret.addFace(new Face(end - 6, end - 3, end - 2));
            ret.addFace(new Face(end - 3, end - 1, end - 2));
            ret.addFace(new Face(end - 1, end - 3, end - 5));
            ret.addFace(new Face(end - 1, end - 4, end - 2));
            //ret.faces.add(new Face(end-3,end-6, end-2));
            //ret.faces.add(new Face(end-1, end-3, end-2));
            //ret.faces.add(new Face(end-3,end-1, end-5));
            //ret.faces.add(new Face(end-4,end-1,end-2));
        }
        return ret;
    }

    private static Mesh divideCylinder(List<Vertex> verts, List<Face> fcs) {
        Mesh ret = new Mesh();
        for (int i = 0; i < fcs.size(); i += 2) {
            Face fst = fcs.get(i);
            Face sec = fcs.get(i + 1);
            Vertex v0 = verts.get(fst.vertices[0]);
            Vertex v1 = verts.get(fst.vertices[1]);
            Vertex v2 = verts.get(fst.vertices[2]);
            Vertex v3 = verts.get(sec.vertices[2]);

            Vertex v_l = new Vertex(v1.x, (v1.y + v3.y) / 2f, (v1.z + v3.z) / 2f, 0f, 0f, 0f);
            Vertex v_r = new Vertex(v0.x, (v0.y + v2.y) / 2f, (v0.z + v2.z) / 2f, 0f, 0f, 0f);
            float normInv = 1f / (float) sqrt(v_l.y * v_l.y + v_l.z * v_l.z);
            v_l.y *= normInv;
            v_l.z *= normInv;
            v_r.y *= normInv;
            v_r.z *= normInv;
            v_l.ny = v_r.ny = v_l.y;
            v_l.nz = v_r.nz = v_l.z;

            ret.addVertex(v0);
            ret.addVertex(v1);
            ret.addVertex(v2);
            ret.addVertex(v3);
            ret.addVertex(v_l);
            ret.addVertex(v_r);
            int end = ret.getVertices().size();

            ret.addFace(new Face(end - 6, end - 5, end - 1));
            ret.addFace(new Face(end - 1, end - 5, end - 2));
            ret.addFace(new Face(end - 1, end - 2, end - 4));
            ret.addFace(new Face(end - 4, end - 2, end - 3));

            //ret.faces.add(new Face(end-5,end-6,end-1));
            //ret.faces.add(new Face(end-5,end-1,end-2));
            //ret.faces.add(new Face(end-2,end-1,end-4));
            //ret.faces.add(new Face(end-2,end-4,end-3));
        }
        return ret;
    }
}
