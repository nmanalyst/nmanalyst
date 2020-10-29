package cz.caver.controller.algorithm.surface;

import com.caversoft.structure.primary.Atom;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
//import javax.media.opengl.GL2;
//import cz.caver.surface.structures.RenderableSphere;

/**
 *
 */
public class RenderableSphereSet extends SphereSet/* implements Renderable*/ {

/*private SphericalPatch testSP = new SphericalPatch(10);
private SphericalPatch testSPatom = new SphericalPatch(4);
private float edgeRes = 0.7f;*/

    private int vbo, nbo, ibo;
    private int totalVertSize = 0;
    private int totalIndSize = 0;

    //private RenderableSphere[] renderableSpheres;
    private boolean drawDebugInfo = false;
    private boolean drawPatches = false;
    private boolean drawReducedSurface = false;

    //private RenderableSphere renderableDebugSphere;
    private Sphere renderableDebugSphere;

    //zobrazitelne sondy v trojuhelnicich
    //private RenderableSphere triangleProbes[];
    private Sphere triangleProbes[];

    //platy a "svy" mezi nimi
    private List<TrianglePatch> patches;
    private List<List<Integer>> borderConnections;

    //mapy pro "preklad" na platy
    private Map<SphereEdge, ToroidalTrianglePatch> ePatchMap;
    private Map<Sphere, SphericalTrianglePatch> sPatchMap;
    private Map<SphereTriangle, SphericalTrianglePatch> tPatchMap;

    private FloatBuffer verts;
    private FloatBuffer normals;
    //vzdalenosti od relevantnich atomu
    private FloatBuffer coloringInfo;
    private IntBuffer indices;
    
    //relations between atoms and vertices
    private Atom[] patchAtoms;
    private int[] patchVertCounts;

    public Atom[] getPatchAtoms() {
        return patchAtoms;
    }

    public int[] getPatchVertCounts() {
        return patchVertCounts;
    }
    
    //"derave" platy
    //private Map<SphereTriangle, SphereTriangle> circularPatches;

    //hrany prislusejici atomum - pro generovani platu
    Map<Sphere, Set<SphereEdge>> sphereEdgeMap = new HashMap<Sphere, Set<SphereEdge>>();

    public RenderableSphereSet(Sphere[] spheres, Sphere probe, float angleTolerance) {
        super(spheres, probe, angleTolerance);
        //renderableSpheres = spheres;
    }

    public void generatePatches(ResolutionHandler resHandler) {
//        System.out.println(sphereEdges.size() + " (+" + freeEdges.size() + ")");
//        System.out.println(sphereTriangles.size());
        patches = new LinkedList<TrianglePatch>();

        ePatchMap = new HashMap<SphereEdge, ToroidalTrianglePatch>();
        sPatchMap = new HashMap<Sphere, SphericalTrianglePatch>();
        tPatchMap = new HashMap<SphereTriangle, SphericalTrianglePatch>();

        Map<Sphere, List<float[]>> probePlaneMap = generateProbeCutPlanesMapSetCircularPatches();

        float edgeRes = resHandler.getResolution();

        for (SphereEdge e: sphereEdges) {
            ToroidalTrianglePatch p = new ToroidalTrianglePatch();
            List<float[]> cutPlanes = new LinkedList<float[]>();
            if (e.fullTriangles()) {
                List<float[]> pl = probePlaneMap.get(e.triangles[0].probe);
                if (pl!=null) {
                    cutPlanes.addAll(probePlaneMap.get(e.triangles[0].probe));
                }
                pl = probePlaneMap.get(e.triangles[1].probe);
                if (pl!=null) {
                    cutPlanes.addAll(probePlaneMap.get(e.triangles[1].probe));
                }
            }
            p.generateEdgePatch(e, probe, edgeRes, cutPlanes);
            patches.add(p);
            totalVertSize += p.getVertArraySize();
            totalIndSize += p.getIndArraySize();
            ePatchMap.put(e, p);
        }
        List<float[]> emptyPlanes = new LinkedList<float[]>();
        for (SphereEdge e: freeEdges) {
            ToroidalTrianglePatch p = new ToroidalTrianglePatch();
            p.generateEdgePatch(e, probe, edgeRes, emptyPlanes);
            patches.add(p);
            totalVertSize += p.getVertArraySize();
            totalIndSize += p.getIndArraySize();
            ePatchMap.put(e, p);
        }

        //TODO: ruzna rozliseni
        //TODO: nebude se hodit i jinde?
        //TODO: mozna dat do drivejsiho cyklu
        //mapa trojuhelniku k atomum
        Map<Sphere, Set<SphereTriangle>> stMap = new HashMap<Sphere, Set<SphereTriangle>>();

        for (Sphere s: spheres) {
            sphereEdgeMap.put(s, new HashSet<SphereEdge>());
            stMap.put(s, new HashSet<SphereTriangle>());
        }
        for (SphereEdge edge: sphereEdges) {
            sphereEdgeMap.get(edge.ends[0]).add(edge);
            sphereEdgeMap.get(edge.ends[1]).add(edge);
        }
        //TODO: nen lepsi sloucit vsechny hrany?
        for (SphereEdge edge: freeEdges) {
            sphereEdgeMap.get(edge.ends[0]).add(edge);
            sphereEdgeMap.get(edge.ends[1]).add(edge);
        }
        for (SphereTriangle t: sphereTriangles) {
            for (Sphere s: t.vertices) {
                stMap.get(s).add(t);
            }
        }

        for (Map.Entry<Sphere, Set<SphereEdge>> entry: sphereEdgeMap.entrySet()) {
            if (entry.getValue().isEmpty()) {
                continue;
            }

            Sphere thisSphere = entry.getKey();
            SphericalTrianglePatch p = new SphericalTrianglePatch();
            p.setSphericalPatch(resHandler.getSphericalPatch(thisSphere.getr()), thisSphere, false, new Sphere[]{thisSphere});
            p.cutByTriangles(stMap.get(thisSphere));

            //odrizne podle vsech moznych hran
            for (SphereEdge edge: entry.getValue()) {
                p.cutSphericalPatch(edge, probe);
                p.addExternalSphereBorderPoints(edge, ePatchMap.get(edge));
            }

            p.removeDisconnectedComponentsCalculateContours(false);
            //p.makeBorders();
            p.buildSphericalPatch();
            patches.add(p);
            totalVertSize += p.getVertArraySize();
            totalIndSize += p.getIndArraySize();
            sPatchMap.put(thisSphere, p);
        }

        SphericalPatch probeSP = resHandler.getSphericalPatch(probe.getr());

        for (SphereTriangle t: sphereTriangles) {
            //boolean circular = false;
            SphericalTrianglePatch p = new SphericalTrianglePatch();
            //SphereTriangle ct = circularPatches.get(t);
//            if (ct==null) {
//                p.setSphericalPatch(probeSP, t.probe);
//            } else {
//                p.setCircularPatch(t.probe, ct.probe, edgeRes);
//                circular = true;
//            }
            p.setSphericalPatch(probeSP, t.probe, true, t.vertices);

            //usekne ze tri stran
            float[] triangleCenter = SurfaceLibrary.uncheckedCenterOfTriangle(t.vertices[0], t.vertices[1], t.vertices[2]);

            for (SphereEdge edge: t.edges) {
                float[] v1 = edge.ends[0].getVectorFrom(t.probe);
                float[] v2 = edge.ends[1].getVectorFrom(t.probe);

                float[] n = SurfaceLibrary.uncheckedCrossProduct(v1, v2);
                SurfaceLibrary.uncheckedNormalizeModify(n);
                float d = -SurfaceLibrary.uncheckedDotProduct(t.probe.getPositionArray(), n);
                if (SurfaceLibrary.uncheckedDotProduct(n, triangleCenter) + d < 0.0f) {
                    n = SurfaceLibrary.uncheckedNegate(n);
                    d = -d;
                }

                float[] planeT = new float[]{n[0], n[1], n[2], d};

//                if (!circular) {
//                    p.cutSphericalPatchByPlane(edge, planeT);
//                } else {
//                    p.squeezeCircularPatchByPlane(edge, planeT);
//                }
                p.cutSphericalPatchByPlane(edge, planeT);
                p.addExternalSideBorderPoints(edge, ePatchMap.get(edge));
            }

//            if (!circular)for (float[] plane: probePlaneMap.get(t.probe)) {
            for (float[] plane: probePlaneMap.get(t.probe)) {
                p.cutSphericalPatchByPlane(null, plane);
            }

            //if (!circular) {
                p.removeDisconnectedComponentsCalculateContours(true);
                //p.makeBorders();
                p.buildSphericalPatch();
//            } else {
//                p.removeDisconnectedComponentsCalculateContours(true);
//                p.buildCircularSphericalPatch(true);
//            }
            patches.add(p);
            totalVertSize += p.getVertArraySize();
            totalIndSize += p.getIndArraySize();
            tPatchMap.put(t, p);
        }


        //"siti"
        borderConnections = new LinkedList<List<Integer>>();
    }

//    //je potreba naplnit buffery pred spojenim indexu
//    public void connectPatchesGenerateBuffers(GL2 gl) {
//        boolean scont = true, tcont = true;
//        //pro vytvoreni buffer objektu
//        IntBuffer buf = IntBuffer.allocate(3);
//        gl.glGenBuffers(3, buf);
//        vbo = buf.get();
//        nbo = buf.get();
//        ibo = buf.get();
//
//        FloatBuffer verts = FloatBuffer.allocate(totalVertSize);
//        FloatBuffer normals = FloatBuffer.allocate(totalVertSize);
//
//        for (TrianglePatch p: patches) {
//            p.AddToBuffers(verts, normals);
//        }
//
//        if (scont) for (Map.Entry<Sphere, SphericalTrianglePatch> e: sPatchMap.entrySet()) {
//            List<Integer> borderC = e.getValue().fillContours(true);
//            if (borderC != null) {
//                    totalIndSize += borderC.size();
//                    borderConnections.add(borderC);
//                }
//        }
//
//        if (tcont) for (Map.Entry<SphereTriangle, SphericalTrianglePatch> e: tPatchMap.entrySet()) {
//            List<Integer> borderC = e.getValue().fillContours(true);
//            if (borderC != null) {
//                    totalIndSize += borderC.size();
//                    borderConnections.add(borderC);
//                }
//        }
//
//        IntBuffer indices = IntBuffer.allocate(totalIndSize);
//        for (TrianglePatch p: patches) {
//            p.AddToBuffers(indices);
//        }
//
//        for (List<Integer> borderC: borderConnections) {
//            for (Integer ind: borderC) {
//                indices.put(ind);
//            }
//        }
//
//
//        verts.flip();
//        normals.flip();
//        indices.flip();
//
//        gl.glBindBuffer(gl.GL_ARRAY_BUFFER, vbo);
//        gl.glBufferData(gl.GL_ARRAY_BUFFER, totalVertSize*Float.SIZE/8, verts, gl.GL_STATIC_DRAW);
//
//        gl.glBindBuffer(gl.GL_ARRAY_BUFFER, nbo);
//        gl.glBufferData(gl.GL_ARRAY_BUFFER, totalVertSize*Float.SIZE/8, normals, gl.GL_STATIC_DRAW);
//
//        gl.glBindBuffer(gl.GL_ELEMENT_ARRAY_BUFFER, ibo);
//        gl.glBufferData(gl.GL_ELEMENT_ARRAY_BUFFER, totalIndSize*Integer.SIZE/8, indices, gl.GL_STATIC_DRAW);
//    }

    //je potreba naplnit buffery pred spojenim indexu
    public void connectPatchesGenerateMesh() {
        boolean scont = true, tcont = true;
        //pro vytvoreni buffer objektu
        IntBuffer buf = IntBuffer.allocate(3);
        
        vbo = buf.get();
        nbo = buf.get();
        ibo = buf.get();

        verts = FloatBuffer.allocate(totalVertSize);
        normals = FloatBuffer.allocate(totalVertSize);
        coloringInfo = FloatBuffer.allocate(totalVertSize);
        
        patchAtoms = new Atom[patches.size() * 3];
        patchVertCounts = new int[patches.size()];

        int index = 0;
        for (TrianglePatch p: patches) {
            p.AddToBuffers(verts, normals);
            p.AddToColoringBuffers(coloringInfo);
            patchAtoms[index * 3] = p.getDefiningSpheres()[0].getBoundAtom();
            patchAtoms[index * 3 + 1] = p.getDefiningSpheres().length>1?
                    p.getDefiningSpheres()[1].getBoundAtom():null;
            patchAtoms[index * 3 + 2] = p.getDefiningSpheres().length>2?
                    p.getDefiningSpheres()[2].getBoundAtom():null;
            patchVertCounts[index] += p.getVertArraySize()/3;
            ++index;
        }

        if (scont) for (Map.Entry<Sphere, SphericalTrianglePatch> e: sPatchMap.entrySet()) {
            List<Integer> borderC = e.getValue().fillContours(true);
            if (borderC != null) {
                    totalIndSize += borderC.size();
                    borderConnections.add(borderC);
                }
        }

        if (tcont) for (Map.Entry<SphereTriangle, SphericalTrianglePatch> e: tPatchMap.entrySet()) {
            List<Integer> borderC = e.getValue().fillContours(true);
            if (borderC != null) {
                    totalIndSize += borderC.size();
                    borderConnections.add(borderC);
                }
        }

        indices = IntBuffer.allocate(totalIndSize);
        for (TrianglePatch p: patches) {
            p.AddToBuffers(indices);
        }

        for (List<Integer> borderC: borderConnections) {
            for (Integer ind: borderC) {
                indices.put(ind);
            }
        }

        verts.flip();
        normals.flip();
        indices.flip();
        coloringInfo.flip();

//        System.out.println(totalVertSize);
//        System.out.println(totalIndSize);
    }

    public FloatBuffer getVerts() {
        return verts;
    }

    public FloatBuffer getNormals() {
        return normals;
    }
    
    public FloatBuffer getColoringInfo() {
        return coloringInfo;
    }

    public IntBuffer getIndices() {
        return indices;
    }

    public int getVertBufferSize() {
        return totalVertSize;
    }

    public int getIndexBufferSize() {
        return totalIndSize;
    }

    //sestavi mapu dalsich orezavacich rovin pro ruzne polohy sondy, normalizovane vektory
    private Map<Sphere, List<float[]>> generateProbeCutPlanesMapSetCircularPatches() {
        float tCheckDist = probe.getd()*probe.getd();
        Map<Sphere, List<float[]>> probePlaneMap = new HashMap<Sphere, List<float[]>>();
        //circularPatches = new HashMap<SphereTriangle, SphereTriangle>();
        for (SphereTriangle t1: sphereTriangles) {

            Sphere probe1 = t1.probe;
            float[] p1 = t1.probe.getPositionArray();
            List<float[]> planeList = new LinkedList<float[]>();
            probePlaneMap.put(probe1, planeList);

            for (SphereTriangle t2: sphereTriangles) {
                Sphere probe2 = t2.probe;

                if (probe1.equals(probe2)) {
                    continue;
                }

                float tdist = probe2.getCenterSquaredDistance(probe1);
                if (tdist<tCheckDist) {
                    float[] p2 = t2.probe.getPositionArray();

                    //sestavi rovinu orezu - obsahuje bod presne mezi sondami, normalovym vektorem je rozdil mezi sondami
                    float[] midPos = SurfaceLibrary.uncheckedLerp(p1, p2, 0.5f);
                    float[] mn = SurfaceLibrary.uncheckedSubtractVectors(p1, p2);
                    SurfaceLibrary.uncheckedNormalizeModify(mn);
                    float md = SurfaceLibrary.uncheckedGetPlaneD(midPos, mn);

                    float[] mplane = new float[] {mn[0], mn[1], mn[2], md};

                    planeList.add(mplane);

                    //TODO: nejen takove trojuhelniky
                    if (t1.sameVertices(t2)) {
                        //circularPatches.put(t1, t2);
                    }
                }
            }
        }

        return probePlaneMap;
    }

    public void setDebugInfo(boolean drawDebugInfo) {
        this.drawDebugInfo = drawDebugInfo;
    }

    public void showPatches(boolean drawPatches) {
        this.drawPatches = drawPatches;
    }

    public void showReducedSurface(boolean drawReducedSurface) {
        this.drawReducedSurface = drawReducedSurface;
    }

    public void createDebugSpheres() {
        if (debugSphere!=null) {
            //renderableDebugSphere = new RenderableSphere(debugSphere);
            renderableDebugSphere = new Sphere(debugSphere);
        }

        //triangleProbes = new RenderableSphere[sphereTriangles.size()];
        triangleProbes = new Sphere[sphereTriangles.size()];
        int i=0;
        for (SphereTriangle triangle: sphereTriangles) {
            //triangleProbes[i] = new RenderableSphere(triangle.probe);
            triangleProbes[i] = new Sphere(triangle.probe);
            i++;
        }
    }

//    @Override
//    public void render(GL2 gl) {
//        gl.glColor3f(1,1,1);
//        //testSP.deb_show(gl);
//        
//        gl.glEnable(GL2.GL_COLOR_MATERIAL);
//        /*if (drawPatches) {
//            gl.glColor3f(0,1,0);
//        }
//        else {*/
//            gl.glColor3f(0.7f,0.7f,0.7f);
//        //}
//
////        if (!drawPatches || (!drawPatches && drawReducedSurface)) {
////            RenderableSphere.EnableBuffers(gl);
////            for (RenderableSphere sphere : renderableSpheres) {
////                sphere.DrawBuffer(gl);
////            }
////            RenderableSphere.DisableBuffers(gl);
////        }
//
//        if (drawReducedSurface) {
//            //gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL.GL_LINE);
//            //gl.glDisable(GL.GL_LIGHTING);
//            gl.glBegin(GL2.GL_TRIANGLES);
//            gl.glColor3f(0,0.5f,1);
//            for (SphereTriangle t: sphereTriangles) {
//                gl.glNormal3fv(t.normal, 0);
//                gl.glVertex3fv(t.vertices[0].getPositionArray(), 0);
//                gl.glVertex3fv(t.vertices[1].getPositionArray(), 0);
//                gl.glVertex3fv(t.vertices[2].getPositionArray(), 0);
//            }
//            gl.glEnd();
//
//            gl.glDisable(GL2.GL_LIGHTING);
//            gl.glBegin(GL2.GL_LINES);
//            for (SphereEdge e: freeEdges) {
//                gl.glVertex3fv(e.ends[0].getPositionArray(), 0);
//                gl.glVertex3fv(e.ends[1].getPositionArray(), 0);
//            }
//            gl.glEnd();
//            gl.glEnable(GL2.GL_LIGHTING);
//            gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_FILL);
//        }
//
//
//        if (drawPatches) {
//            //gl.glDisable(GL.GL_LIGHTING);
//            //gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL.GL_LINE);
//
////            gl.glBegin(GL.GL_TRIANGLES);
////            for (TrianglePatch p: patches) {
////                p.immediateShow(gl);
////            }
////            gl.glEnd();
//
//            //gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL.GL_LINE);
//
//            //gl.glColor3f(0,1,0);
//            gl.glColor3f(1,0.8431f,0);
//            gl.glDisable(GL2.GL_CULL_FACE);
//            //gl.glEnable(GL.GL_CULL_FACE);
//
//            gl.glEnableClientState(gl.GL_VERTEX_ARRAY);
//            gl.glEnableClientState(gl.GL_NORMAL_ARRAY);
//
//            gl.glBindBuffer(gl.GL_ARRAY_BUFFER, vbo);
//            gl.glVertexPointer(3, gl.GL_FLOAT, 0, 0);
//            gl.glBindBuffer(gl.GL_ARRAY_BUFFER, nbo);
//            gl.glNormalPointer(gl.GL_FLOAT, 0, 0);
//
//            gl.glBindBuffer(gl.GL_ELEMENT_ARRAY_BUFFER, ibo);
//            gl.glDrawElements(gl.GL_TRIANGLES, totalIndSize, gl.GL_UNSIGNED_INT, 0);
//
//            gl.glDisableClientState(gl.GL_NORMAL_ARRAY);
//            gl.glDisableClientState(gl.GL_VERTEX_ARRAY);
//
//            for (TrianglePatch p: patches) {
//                //p.debugShow(gl);
//            }
//        }
//
//
//
//        if (drawDebugInfo) {
//            /*gl.glDisable(GL.GL_LIGHTING);
//            gl.glBegin(GL.GL_LINES);
//
//            gl.glColor3f(1,0,0);
//            gl.glVertex3f(setCenter[0], setCenter[1], setCenter[2]);
//            gl.glVertex3f(outmostSphere.getx(),
//                    outmostSphere.gety(),
//                    outmostSphere.getz());
//
//            if (startEdge != null)
//            {
//                gl.glColor3f(0,1,0);
//                gl.glVertex3f(startEdge.ends[0].getx(),
//                        startEdge.ends[0].gety(),
//                        startEdge.ends[0].getz());
//                gl.glVertex3f(startEdge.ends[1].getx(),
//                        startEdge.ends[1].gety(),
//                        startEdge.ends[1].getz());
//            }
//
//            gl.glEnd();
//
//            gl.glEnable(gl.GL_LIGHTING);*/
//
//            if (renderableDebugSphere != null) {
//                gl.glColor3f(1,1,1);
//                renderableDebugSphere.render(gl);
//            }
//
//            gl.glColor3f(1,0,0);
//            if (triangleProbes != null)
//            for (RenderableSphere probeS: triangleProbes) {
//                probeS.render(gl);
//            }
//        }
//    }

    //vycisti jiz nepotrebne informace o platech
    //TODO: uz pri generovani platu?
    public void nullPatchesInfo() {
        patches = null;
        borderConnections = null;
        ePatchMap = null;
        sPatchMap = null;
        tPatchMap = null;
        sphereEdgeMap = null;
    }
}
