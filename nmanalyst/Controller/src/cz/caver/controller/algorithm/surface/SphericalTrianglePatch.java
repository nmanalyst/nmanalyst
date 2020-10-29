package cz.caver.controller.algorithm.surface;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
//import javax.media.opengl.GL2;

/**
 *
 */
public class SphericalTrianglePatch extends AbstractTrianglePatch {
    //pro povrch koule

    private SphericalPatch patch;
    private Sphere sphere;
    private Set<Integer> sValidVerts;
    private float[] sVerts;
    //dovnitr/ven
    private boolean inner;
    //je povrch pouze "dira"?
    private boolean circular;
    private List<Set<Integer>> circularNeighbors;
    private float[] circularPlane;
    private Set<Integer> circularInvalids;
    //hranicni body sousednich platu
    private List<float[]> externalPoints;
    private List<List<Integer>> externalBorders;
    //sousedni platy
    private List<TrianglePatch> neighborPatches;
    private List<SphereEdge> neighborEdges;
    //roviny rezu
    private List<float[]> planes;
    //pro prirazeni hranic ostatnim informacim
    private List<List<Integer>> borderList;
    //informace potrebne pro sestaveni kontury
    //seznamy vnejsich hranic
    private List<List<Integer>> contourIndices;
    private List<List<TrianglePatch>> contourPatches;
    //pro preklad indexu
    private Map<Integer, Integer> indexMap;
    //hranicni body ze sousednich platu
    private List<List<float[]>> neighVerts;
    //hranicni vrcholy
    private Set<Integer> borderVerts;

    //nastavi parametry pro povrch koule - defining spheres mohou byt 3 nebo 1
    public void setSphericalPatch(SphericalPatch patch, Sphere sphere, boolean inner, Sphere[] definingSpheres) {
        circular = false;

        this.patch = patch;
        this.sphere = sphere;
        this.inner = inner;
        this.definingSpheres = definingSpheres;

        sVerts = patch.getVertsCopy();
        sValidVerts = new HashSet<Integer>();

        for (int i = 0; i < sVerts.length; i += 3) {
            sVerts[i] = sVerts[i] * sphere.getr() + sphere.getx();
            sVerts[i + 1] = sVerts[i + 1] * sphere.getr() + sphere.gety();
            sVerts[i + 2] = sVerts[i + 2] * sphere.getr() + sphere.getz();
            sValidVerts.add(i / 3);
        }

        initNonVertInfo();
    }

    //v povrchu budou pouze body na oblouku podle sondy a jine sondy - "dira" v povrchu
    //predpoklad - obe sondy maji stejny polomer, protinaji se
    public void setCircularPatch(Sphere probe, Sphere otherProbe, float resolution) {
        circular = true;
        this.sphere = probe;

        float[] probesCenter = SurfaceLibrary.uncheckedAddVectors(probe.getPositionArray(), otherProbe.getPositionArray());
        SurfaceLibrary.uncheckedScaleVectorModify(probesCenter, 0.5f);
        float normal[] = SurfaceLibrary.uncheckedGetVector(probesCenter, probe);
        SurfaceLibrary.uncheckedNormalizeModify(normal);

        //vytvori bazi pro generovani kruznice
        float base0[] = null;
        if (Math.abs(normal[0]) < Math.abs(normal[1])) {
            base0 = new float[]{1, 0, 0};
        } else {
            base0 = new float[]{0, 1, 0};
        }
        float[] point = SurfaceLibrary.uncheckedAddVectors(probesCenter, base0);
        float d = SurfaceLibrary.uncheckedGetPlaneD(normal, probesCenter);
        circularPlane = new float[]{normal[0], normal[1], normal[2], d};
        float newd = SurfaceLibrary.uncheckedGetPlaneD(normal, point);
        point = SurfaceLibrary.uncheckedShift(point, normal, d - newd);
        base0 = SurfaceLibrary.uncheckedGetVector(probesCenter, point);
        SurfaceLibrary.uncheckedNormalizeModify(base0);
        float[] base1 = SurfaceLibrary.uncheckedNormalize(SurfaceLibrary.uncheckedCrossProduct(base0, normal));

        //polomer kruznice
        float circleR = SurfaceLibrary.uncheckedGetDistance(probe.getPositionArray(), probesCenter);
        circleR = probe.getr() * probe.getr() - circleR * circleR;
        circleR = (float) Math.sqrt(circleR);

        //naplni vrcholy
        int steps = (int) Math.ceil(2 * Math.PI * circleR / resolution);
        float step = (float) (2 * Math.PI / steps);
        sVerts = new float[steps * 3];
        sValidVerts = new HashSet<Integer>();
        circularNeighbors = new LinkedList<Set<Integer>>();
        borderVerts = new HashSet<Integer>();
        for (int i = 0; i < steps; i++) {
            double angle = step * i;
            float[] pos = SurfaceLibrary.uncheckedScaleVector(base0, (float) Math.cos(angle) * circleR);
            pos = SurfaceLibrary.uncheckedAddVectors(pos,
                    SurfaceLibrary.uncheckedScaleVector(base1, (float) Math.sin(angle) * circleR));
            pos = SurfaceLibrary.uncheckedAddVectors(pos, probesCenter);
            sVerts[3 * i] = pos[0];
            sVerts[3 * i + 1] = pos[1];
            sVerts[3 * i + 2] = pos[2];
            sValidVerts.add(i);
            borderVerts.add(i);
            Set<Integer> n = new HashSet<Integer>();
            n.add((i + steps - 1) % steps);
            n.add((i + steps + 1) % steps);
            n.add(steps);
            circularNeighbors.add(n);
        }

        circularInvalids = new HashSet<Integer>();

        initNonVertInfo();
    }

    private void initNonVertInfo() {
        borders = new HashSet<List<Integer>>();
        externalPoints = new ArrayList<float[]>();
        neighborPatches = new ArrayList<TrianglePatch>();
        neighborEdges = new ArrayList<SphereEdge>();
        planes = new ArrayList<float[]>();
        borderList = new ArrayList<List<Integer>>();
        externalBorders = new ArrayList<List<Integer>>();
        contourIndices = new ArrayList<List<Integer>>();
        contourPatches = new ArrayList<List<TrianglePatch>>();
        neighVerts = new ArrayList<List<float[]>>();
    }

    private List<Set<Integer>> getNeighbors() {
        return circular ? circularNeighbors : patch.getNeighborList();
    }

    //sestavi mapu sousednosti hranicnich hran
    private Map<Integer, Set<Integer>> getEdgeNeighborMap() {
        Map<Integer, Set<Integer>> result = new HashMap<Integer, Set<Integer>>();
        for (int i = 0; i < neighborEdges.size(); i++) {
            Set<Integer> eset = new HashSet<Integer>();
            SphereEdge e = neighborEdges.get(i);
            for (SphereTriangle t : e.triangles) {
                if (t != null) {
                    for (SphereEdge se : t.edges) {
                        for (int j = 0; j < neighborEdges.size(); j++) {
                            if (neighborEdges.get(j).equals(se)) {
                                eset.add(j);
                            }
                        }
                    }
                }
            }
            result.put(i, eset);
        }
        return result;
    }

    public void addExternalBorderPoints(SphereEdge edge, ToroidalTrianglePatch tpatch) {
        addExternalBorderPoints(edge, tpatch, tpatch.getBorders());
    }

    public void addExternalSideBorderPoints(SphereEdge edge, ToroidalTrianglePatch tpatch) {
        addExternalBorderPoints(edge, tpatch, tpatch.getSideBorders());
    }

    public void addExternalSphereBorderPoints(SphereEdge edge, ToroidalTrianglePatch tpatch) {
        addExternalBorderPoints(edge, tpatch, tpatch.getSphereBorders());
    }

    //prida hranicni body sousedniho platu
    private void addExternalBorderPoints(SphereEdge edge, ToroidalTrianglePatch tpatch, Set<List<Integer>> eborders) {
        float[] v1 = null;
        float[] v2 = null;
        List<Float> patchVerts = tpatch.getVerts();
        float norm = -1;
        List<Integer> border = null;
        if (eborders.isEmpty()) {
            return;
        }
        for (List<Integer> b : eborders) {
            if (b.isEmpty()) {
                continue;
            }
            int ind = b.get(0);
            float[] f = new float[]{patchVerts.get(ind * 3), patchVerts.get(ind * 3 + 1),
                patchVerts.get(ind * 3 + 2)};
            ind = b.get(b.size() - 1);
            float[] s = new float[]{patchVerts.get(ind * 3), patchVerts.get(ind * 3 + 1),
                patchVerts.get(ind * 3 + 2)};

            float testNorm = SurfaceLibrary.uncheckedGetSquaredDistance(f, sphere.getPositionArray())
                    + SurfaceLibrary.uncheckedGetSquaredDistance(s, sphere.getPositionArray());

            if (norm < 0 || testNorm < norm) {
                v1 = f;
                v2 = s;
                norm = testNorm;
                border = b;
            }
        }

        externalPoints.add(v1);
        externalPoints.add(v2);

        externalBorders.add(border);

        neighborPatches.add(tpatch);
        neighborEdges.add(edge);
    }

    //odrizne cast koule podle hrany
    public void cutSphericalPatch(SphereEdge edge, Sphere probe) {
        Sphere s = edge.ends[0].equals(sphere) ? edge.ends[1] : edge.ends[0];
        float alpha = SurfaceLibrary.getAlphaFromTriangle(s.getr() + probe.getr(),
                sphere.getCenterDistance(s), sphere.getr() + probe.getr());
        float[] edgeVector = SurfaceLibrary.uncheckedNormalize(s.getVectorFrom(sphere));
        float shift = (float) Math.cos(alpha) * sphere.getr();
        float[] planePoint = SurfaceLibrary.uncheckedShift(sphere.getPositionArray(), edgeVector, shift);
        float[] n = SurfaceLibrary.uncheckedNegate(edgeVector);
        //n=edgeVector;
        float d = -SurfaceLibrary.uncheckedDotProduct(n, planePoint);
        float[] plane = new float[]{n[0], n[1], n[2], d};

        cutSphericalPatchByPlane(edge, plane);

        /*Set<Integer> tempValidVerts = new HashSet<Integer>();
        
        for (int i=0; i<sVerts.length; i+=3) {
        float e = sVerts[i]*plane[0]+sVerts[i+1]*plane[1]+sVerts[i+2]*plane[2]+plane[3];
        if (e<0.0f) {
        sValidVerts.remove(i/3);
        } else {
        tempValidVerts.add(i/3);
        }
        }
        
        //predpripravi hranice
        Set<Integer> tempBorderVerts = new HashSet<Integer>();
        List<Set<Integer>> neighbors = patch.getNeighborList();
        //hranicni vrcholy Z HLEDISKA JEDNOHO REZU
        for (Integer ind: tempValidVerts) {
        if (!tempValidVerts.containsAll(neighbors.get(ind))) {
        tempBorderVerts.add(ind);
        }
        }
        
        //sestavi hranici jako posloupnost
        List<Integer> bl = new LinkedList<Integer>();
        Integer vert = null;
        if (!tempBorderVerts.isEmpty()) {
        vert = tempBorderVerts.iterator().next();
        }
        while (vert!=null) {
        bl.add(vert);
        tempBorderVerts.remove(vert);
        Integer tv = vert;
        vert = null;
        for (Integer ind: tempBorderVerts)
        if (neighbors.get(tv).contains(ind)) {
        vert = ind;
        break;
        }
        }
        
        borders.add(bl);
        borderList.add(bl);
        neighborEdges.add(edge);
        planes.add(plane);*/
    }

    //odrizne cast koule podle roviny
    public void cutSphericalPatchByPlane(SphereEdge edge, float[] plane) {
        Set<Integer> tempValidVerts = new HashSet<Integer>();

//        for (int i=0; i<sVerts.length; i+=3) {
//            float e = sVerts[i]*plane[0]+sVerts[i+1]*plane[1]+sVerts[i+2]*plane[2]+plane[3];
//            if (e<0.0f) {
//               sValidVerts.remove(i/3);
//            } else {
//                tempValidVerts.add(i/3);
//            }
//        }

        List<Integer> toRemove = new LinkedList<Integer>();

        for (int ind : sValidVerts) {
            int i = ind * 3;
            float e = sVerts[i] * plane[0] + sVerts[i + 1] * plane[1] + sVerts[i + 2] * plane[2] + plane[3];
            if (e < 0.0f) {
                toRemove.add(ind);
            } else {
                tempValidVerts.add(i / 3);
            }
        }
        sValidVerts.removeAll(toRemove);

//        //predpripravi hranice
//        Set<Integer> tempBorderVerts = new HashSet<Integer>();
//        List<Set<Integer>> neighbors = getNeighbors();
//        //hranicni vrcholy Z HLEDISKA JEDNOHO REZU
//        for (Integer ind: tempValidVerts) {
//            if (!tempValidVerts.containsAll(neighbors.get(ind))) {
//                tempBorderVerts.add(ind);
//            }
//        }

        //sestavi hranici jako posloupnost
        /*List<Integer> bl = new LinkedList<Integer>();
        Integer vert = null;
        if (!tempBorderVerts.isEmpty()) {
        vert = tempBorderVerts.iterator().next();
        }
        while (vert!=null) {
        bl.add(vert);
        tempBorderVerts.remove(vert);
        Integer tv = vert;
        vert = null;
        for (Integer ind: tempBorderVerts)
        if (neighbors.get(tv).contains(ind)) {
        vert = ind;
        break;
        }
        }*/

        if (edge != null) {
            //borders.add(bl);
            //borderList.add(bl);

            //neighborEdges.add(edge);
            planes.add(plane);
        }
    }

    //orizne podle rovin trojuhelniku - pozor, volat jako prvni
    public void cutByTriangles(Set<SphereTriangle> triangles) {
        Set<Integer> tempValidVerts = new HashSet<Integer>();
        if (triangles.isEmpty()) {
            return;
        }
        for (int i = 0; i < sVerts.length; i += 3) {
            int index = i / 3;
            float[] vert = new float[]{sVerts[i], sVerts[i + 1], sVerts[i + 2]};
            for (SphereTriangle t : triangles) {
                if (SurfaceLibrary.uncheckedDotProduct(vert, t.normal) + t.planeD > 0) {
                    tempValidVerts.add(index);
                    continue;
                }
            }
        }
        sValidVerts = tempValidVerts;
    }

    //"zmackne" vrcholy na rovinu - pro diry
    public void squeezeCircularPatchByPlane(SphereEdge edge, float[] plane) {
        for (int ind : sValidVerts) {
            int i = ind * 3;
            float e = sVerts[i] * plane[0] + sVerts[i + 1] * plane[1] + sVerts[i + 2] * plane[2] + plane[3];
            float point[] = new float[]{sVerts[i], sVerts[i + 1], sVerts[i + 2]};
            float d = SurfaceLibrary.uncheckedGetPlaneD(point, plane);
            float diff = plane[3] - d;
            if (diff < 0.0f) {
                point = SurfaceLibrary.uncheckedShift(point, plane, -diff);
                d = SurfaceLibrary.uncheckedGetPlaneD(point, circularPlane);
                point = SurfaceLibrary.uncheckedShift(point, circularPlane, d - circularPlane[3]);

                sVerts[i] = point[0];
                sVerts[i + 1] = point[1];
                sVerts[i + 2] = point[2];

                //circularInvalids.add(ind);
            }
        }

        if (edge != null) {
            neighborEdges.add(edge);
            planes.add(plane);
        }
    }

    //odstrani casti platu, ktere nebudou spojeny se sousedy
    //TODO: mozna bude vhodne sestavit hranice zde
    //TODO: rozdelit metodu
    //parametr - zanechat pouze nejvetsi komponentu?
    //TODO: parametr - nutnost?
    //TODO: procistit!!! - zbytecnosti
    public void removeDisconnectedComponentsCalculateContours(boolean onlyLargestComponent) {
        Set<Set<Integer>> components = new HashSet<Set<Integer>>();
        List<Set<Integer>> neighbors = getNeighbors();

        //sestavi souvisle komponenty vrcholu
        //TODO: mozna nemusi stacit?
        while (!sValidVerts.isEmpty()) {
            Set<Integer> component = new HashSet<Integer>();
            Integer ind = sValidVerts.iterator().next();
            components.add(component);
            List<Integer> queue = new LinkedList<Integer>();
            queue.add(ind);
            while (!queue.isEmpty()) {
                ind = queue.remove(0);
                component.add(ind);
                if (!sValidVerts.remove(ind)) {
                    continue;
                }
                Set<Integer> neighs = neighbors.get(ind);
                for (Integer newInd : neighs) {
                    if (sValidVerts.contains(newInd)) {
                        queue.add(newInd);
                    }
                }
            }
        }

        //TODO: testovat se vsemi, mozna jenom hranice, vice vysledku
        Set<Set<Integer>> validComponents = new HashSet<Set<Integer>>();
//        //pro prirazeni sousedu komponentam;
//        Map<Set<Integer>, List<TrianglePatch>> neighborMap = new HashMap<Set<Integer>, List<TrianglePatch>>();
//        //pro hranicni body sousedu
//        Map<Set<Integer>, List<float[]>> pointMap = new HashMap<Set<Integer>, List<float[]>>();
//        for (Set<Integer> component: components) {
//            neighborMap.put(component, new LinkedList<TrianglePatch>());
//            pointMap.put(component, new LinkedList<float[]>());
//        }
        int largestComponentVertCount = 0;
        for (int i = 0; i < externalPoints.size(); i++) {
            float[] test = externalPoints.get(i);
            //hranice tolerance
            //TODO: nejake lepsi reseni?
            float norm = sphere.getr() * sphere.getr();
            Set<Integer> validComponent = null;
            for (Set<Integer> component : components) {
                for (Integer ind : component) {
                    float[] point = new float[]{sVerts[ind * 3], sVerts[ind * 3 + 1], sVerts[ind * 3 + 2]};
                    float testNorm = SurfaceLibrary.uncheckedGetSquaredDistance(point, test);
                    if (norm < 0 || testNorm < norm) {
                        validComponent = component;
                        norm = testNorm;
                    }
                }
            }
            if (validComponent == null) {
                continue;
            }

            if (onlyLargestComponent && validComponent.size() > largestComponentVertCount) {
                largestComponentVertCount = validComponent.size();
                validComponents.clear();
                validComponents.add(validComponent);
            } else if (!onlyLargestComponent) {
                validComponents.add(validComponent);
            }
//            pointMap.get(validComponent).add(test);
//            if (i%2==0) {
//                neighborMap.get(validComponent).add(neighborPatches.get(i/2));
//            }
        }

        Map<Integer, Set<Integer>> enMap = getEdgeNeighborMap();
        //sestavi "retezy" sousednich hran
        //Set<List<Integer>> edgeChains = new HashSet<List<Integer>>();
        while (!enMap.isEmpty()) {
            Integer ind = enMap.keySet().iterator().next();
            List<Integer> chain = new LinkedList<Integer>();
            while (ind >= 0) {
                chain.add(ind);
                Set<Integer> neighs = enMap.get(ind);
                enMap.remove(ind);
                Integer next = -1;
                for (Integer i : neighs) {
                    if (enMap.containsKey(i)) {
                        next = i;
                        break;
                    }
                }

                ind = next;
            }
            //edgeChains.add(chain);

            //pro osetreni pripadu, kdy konturu tvori jen 1 hrana
            boolean onlyFreeEdge = chain.size() == 1;

            float[] endPoint = null;
            List<float[]> inB = new ArrayList<float[]>();
            List<Integer> inI = new ArrayList<Integer>();
            List<TrianglePatch> inP = new ArrayList<TrianglePatch>();
            float[] veryFirstPoint = null;

            for (Integer tind : chain) {
                TrianglePatch ePatch = neighborPatches.get(tind);
                List<Float> everts = ePatch.getVerts();
                List<float[]> tb = new ArrayList<float[]>();
                List<Integer> cInd = new ArrayList<Integer>();
                List<TrianglePatch> cP = new ArrayList<TrianglePatch>();
                TrianglePatch tpatch = neighborPatches.get(tind);
                for (Integer iv : externalBorders.get(tind)) {
                    tb.add(new float[]{everts.get(iv * 3), everts.get(iv * 3 + 1), everts.get(iv * 3 + 2)});
                    cInd.add(iv);
                    cP.add(tpatch);
                }
                //resi orientaci
                if (endPoint != null) {
                    float[] fst = tb.get(0);
                    float[] lst = tb.get(tb.size() - 1);
                    float d1 = SurfaceLibrary.uncheckedGetSquaredDistance(endPoint, fst);
                    float d2 = SurfaceLibrary.uncheckedGetSquaredDistance(endPoint, lst);
                    //obrati prvni segment
                    if (veryFirstPoint != null && !onlyFreeEdge) {
                        float fd1 = SurfaceLibrary.uncheckedGetSquaredDistance(veryFirstPoint, fst);
                        float fd2 = SurfaceLibrary.uncheckedGetSquaredDistance(veryFirstPoint, lst);
                        if (Math.min(fd1, fd2) < Math.min(d1, d2)) {
                            Collections.reverse(inB);
                            Collections.reverse(inI);
                            if (fd2 < fd1) {
                                Collections.reverse(tb);
                                Collections.reverse(cInd);
                            }
                        } else if (d2 < d1) {
                            Collections.reverse(tb);
                            Collections.reverse(cInd);
                        }
                        veryFirstPoint = null;
                        //obraci ostatni segmenty
                    } else if (d2 < d1) {
                        Collections.reverse(tb);
                        Collections.reverse(cInd);
                    }
                    inB.addAll(tb.subList(1, tb.size()));
                    inI.addAll(cInd.subList(1, cInd.size()));
                    inP.addAll(cP.subList(1, cP.size()));
                } else {
                    veryFirstPoint = tb.get(0);
                    inB.addAll(tb);
                    inI.addAll(cInd);
                    inP.addAll(cP);
                    if (onlyFreeEdge) {
                        inB.add(tb.get(0));
                        inI.add(cInd.get(0));
                        inP.add(cP.get(0));
                    }
                }
                endPoint = tb.get(tb.size() - 1);
            }
            neighVerts.add(inB);
            contourIndices.add(inI);
            contourPatches.add(inP);
        }

        //TODO: rozdelit na komponenty podle hranic!
        sValidVerts.clear();
        //kandidati na hranice
        borderVerts = new HashSet<Integer>();
        for (Set<Integer> component : validComponents) {
            sValidVerts.addAll(component);

            for (Integer ind : component) {
                Set<Integer> neighs = neighbors.get(ind);
                if (!component.containsAll(neighs) || circular) {
                    borderVerts.add(ind);
                }
            }
        }

        //odstrani osamocene hranicni vrcholy
        //TODO: staci?
        Set<Integer> nonBorder = new HashSet<Integer>();
        if (borderVerts.size() > 1) {
            for (Integer i : borderVerts) {
                Set<Integer> neighs = neighbors.get(i);
                boolean nonValid = true;
                for (Integer n : neighs) {
                    if (borderVerts.contains(n)) {
                        nonValid = false;
                        break;
                    }
                }

                if (nonValid) {
                    nonBorder.add(i);
                }
            }
        }
        borderVerts.removeAll(nonBorder);

//        //upravi hranice
//        Set<List<Integer>> newBorders = new HashSet<List<Integer>>();
//        for (int i=0; i<borderList.size(); i++) {
//            List<Integer> border = borderList.get(i);
//            float[] startPoint = externalPoints.get(i*2);
//            float[] endPoint = externalPoints.get(i*2+1);
//            List<Integer> newBorder = new LinkedList<Integer>();
//            int startIndex = -1;
//            int endIndex = -1;
//            float minDistS = -1;
//            float minDistE = -1;
//            //odsekne uz nevalidni casti
//            for (Integer ind: border) {
//                if (sValidVerts.contains(ind)) {
//                    float[] point = new float[]{sVerts[ind*3], sVerts[ind*3+1], sVerts[ind*3+2]};
//                    newBorder.add(ind);
//                    float dist = SurfaceLibrary.uncheckedGetSquaredDistance(point, startPoint);
//                    if (dist<minDistS || minDistS<0) {
//                        startIndex = ind;
//                        minDistS = dist;
//                    }
//                    dist = SurfaceLibrary.uncheckedGetSquaredDistance(point, endPoint);
//                    if (dist<minDistE || minDistE<0) {
//                        endIndex = ind;
//                        minDistE = dist;
//                    }
//                }
//            }
//            //posune vrcholy tak, aby zacinaly v koncovem bode a byly ve spravnem smeru
//            int splitIndexS = newBorder.indexOf(startIndex);
//            int splitIndexE = newBorder.indexOf(endIndex);
//            int StoE = splitIndexS<=splitIndexE?
//                splitIndexE - splitIndexS:
//                newBorder.size() - splitIndexS + splitIndexE;
//            int EtoS = splitIndexE<=splitIndexS?
//                splitIndexS - splitIndexE:
//                newBorder.size() - splitIndexE + splitIndexS;
//            //int splitIndex = newBorder.indexOf(startIndex);
//            int splitIndex = StoE>EtoS? splitIndexS : splitIndexE;
//            if (splitIndex>=0) {
//                List<Integer> finalBorder = newBorder.subList(splitIndex, newBorder.size());
//                finalBorder.addAll(newBorder.subList(0, splitIndex));
//                newBorders.add(finalBorder);
//            } else {
//                newBorders.add(newBorder);
//            }
//        }
//
//        borders = newBorders;
    }

    public List<Integer> fillContoursOld(boolean applyNonHoleTolerance) {
        //jak daleko se musi od sebe vyskytnout 2 "sousedni" vrcholy, aby bylo nutne pouzit fillContourHole
        //TODO: zpetne odstranit nevyuzite kousky platu?
        float nonHoleTolerance = sphere.getr();
        nonHoleTolerance *= nonHoleTolerance / 2;
        //nonHoleTolerance = 8;
        //List<Integer> result = new LinkedList<Integer>();

        //sestavi mapu souradnic hranicnich bodu
        Map<Integer, float[]> bpMap = new HashMap<Integer, float[]>();
        for (Integer ind : borderVerts) {
            bpMap.put(ind, new float[]{sVerts[ind * 3], sVerts[ind * 3 + 1], sVerts[ind * 3 + 2]});
        }

        List<Set<Integer>> neighbors = patch.getNeighborList();

        int bOffset = vertOffset / 3;

        List<Integer> result = new LinkedList<Integer>();
        for (int i = 0; i < contourIndices.size(); i++) {
            List<Integer> semiResult = new LinkedList<Integer>();
            List<Integer> cInd = contourIndices.get(i);
            //TODO: cacheovani patch
            List<TrianglePatch> cP = contourPatches.get(i);
            List<float[]> points = neighVerts.get(i);
            int ci = 0;
            if (points.isEmpty()) {
                continue;
            }
            //najde prvni hranicni vrchol
            float[] point = points.get(0);
            float minDist = -1;
            int bi = -1;
            for (Integer ind : borderVerts) {
                float[] bPoint = bpMap.get(ind);
                float dist = SurfaceLibrary.uncheckedGetSquaredDistance(bPoint, point);
                if (dist < minDist || minDist < 0) {
                    minDist = dist;
                    bi = ind;
                }
            }

            //"siti"
            int limit = cInd.size() * 5;
            Set<Integer> visited = new HashSet<Integer>();
            TrianglePatch oldTp = null;
            int firstB = bi;

            //osetri pripady, kdy neexistuji vnitrni vrcholy pro zaplnovani
            if (bi < 0) {
                result.addAll(fillContourHole(cP, cInd, points));
                //result.clear();

//                int firsti = cP.get(0).getVertsOffset()/3 + cInd.get(0);
//                int old = cP.get(1).getVertsOffset()/3 + cInd.get(1);
//                for (ci = 2; ci<cP.size(); ci++) {
//                    int cOffset = cP.get(ci).getVertsOffset()/3;
//                    int vi = cOffset + cInd.get(ci);
//                    result.add(firsti);
//                    result.add(vi);
//                    result.add(old);
//                    old = vi;
//                }
                //result = null;
                //return result;
                continue;
            }

            //zpracovava dokud jsou dalsi body v konture a dokud nenarazi na uz navstiveny vrchol
            while (ci < cInd.size() - 1) {
                if (limit-- < 0) {
                    break;
                }
                visited.add(bi);
                point = points.get(ci);
                int nextci = (ci < cInd.size() - 1) ? ci + 1 : ci;
                float[] nextCPoint = points.get(nextci);
                minDist = -1;
                int nextbi = bi;
                Set<Integer> neighs = neighbors.get(bi);
                for (Integer ind : neighs) {
                    //for (Integer ind: borderVerts) {
                    if (!borderVerts.contains(ind) || visited.contains(ind)) {
                        continue;
                    }
                    float[] bPoint = bpMap.get(ind);
                    float dist = SurfaceLibrary.uncheckedGetSquaredDistance(bPoint, nextCPoint);
                    if (dist < minDist || minDist < 0) {
                        minDist = dist;
                        nextbi = ind;
                    }
                }
                if (applyNonHoleTolerance && minDist > nonHoleTolerance) {
                    semiResult = fillContourHole(cP, cInd, points);
                    bi = firstB;
                    break;
                }

                int rbi = indexMap.get(bi);
                int nextrbi = indexMap.get(nextbi);
                /*rbi = indexMap.values().iterator().next();
                nextrbi=rbi;*/

                float distX1 = SurfaceLibrary.uncheckedGetSquaredDistance(point, bpMap.get(nextbi));
                float distX2 = SurfaceLibrary.uncheckedGetSquaredDistance(nextCPoint, bpMap.get(bi));

                TrianglePatch tp = cP.get(nextci);
                //zmena
                //TODO: muze byt oldTp null?
                if (!tp.equals(oldTp)) {
                    visited.clear();
                }
                int nextcOffset = tp.getVertsOffset() / 3;
                int cOffset = cP.get(ci).getVertsOffset() / 3;

                float[] bPoint = bpMap.get(bi);
                float[] nextBPoint = bpMap.get(bi);

                if (distX1 < distX2 && bi != nextbi) {
                    boolean flip = getTriangleOrientation(point, bPoint, nextBPoint);
                    semiResult.add(cOffset + cInd.get(ci));
                    if (flip) {
                        semiResult.add(bOffset + rbi);
                        semiResult.add(bOffset + nextrbi);
                    } else {
                        semiResult.add(bOffset + nextrbi);
                        semiResult.add(bOffset + rbi);
                    }
                    bi = nextbi;
                } else {
                    boolean flip = getTriangleOrientation(point, nextCPoint, bPoint);
                    semiResult.add(cOffset + cInd.get(ci));
                    if (flip) {
                        semiResult.add(nextcOffset + cInd.get(nextci));
                        semiResult.add(bOffset + rbi);
                    } else {
                        semiResult.add(bOffset + rbi);
                        semiResult.add(nextcOffset + cInd.get(nextci));
                    }
                    ci = nextci;
                }

                oldTp = tp;
            }
            if (limit < 0) {
                semiResult.clear();
                return null;
            }
            //dotahne do konce
            //TODO: pouze pokud chybi 0-1 vrchol, ma smysl zkouset i vic?
            if (bi != firstB) {
                Set<Integer> candidates = new HashSet<Integer>();
                Set<Integer> nb1 = neighbors.get(firstB);
                Set<Integer> nb2 = neighbors.get(bi);

                int cOffset = cP.get(ci).getVertsOffset() / 3;
                int fincInd = cInd.get(ci);

                int rbi = indexMap.get(bi);
                int rfirstB = indexMap.get(firstB);

                if (nb1.contains(bi)) {
                    semiResult.add(cOffset + fincInd);
                    semiResult.add(bOffset + rbi);
                    semiResult.add(bOffset + rfirstB);
                } else {
                    for (Integer ind : nb1) {
                        if (borderVerts.contains(ind) && nb2.contains(ind)) {
                            candidates.add(ind);
                        }
                    }
                    Integer selected = -1;
                    float dist = -1;
                    //vybere spravny vrchol
                    for (Integer ind : candidates) {
                        float[] bPoint = bpMap.get(ind);
                        float test = SurfaceLibrary.uncheckedGetSquaredDistance(bPoint, point);
                        if (test < dist || dist < 0) {
                            dist = test;
                            selected = ind;
                        }
                    }
                    //dotvori trojuhelniky
                    if (selected > -1) {
                        int rselected = indexMap.get(selected);

                        semiResult.add(cOffset + fincInd);
                        semiResult.add(bOffset + rbi);
                        semiResult.add(bOffset + rselected);

                        semiResult.add(cOffset + fincInd);
                        semiResult.add(bOffset + rselected);
                        semiResult.add(bOffset + rfirstB);
                    }
                }
            }
            result.addAll(semiResult);
        }

        return result;
    }

    //zasije "diru" - spoji pouze vnejsi hranicni vrcholy, pomocna metoda
    private List<Integer> fillContourHole(List<TrianglePatch> cP, List<Integer> cInd, List<float[]> points) {
        List<Integer> result = new LinkedList<Integer>();
        if (cP.size() < 2) {
            return result;
        }

        //zasiva diru "napreskacku" z prvniho vrcholu
        int first = 0;
        int second = cP.size() - 1;

        int fIndex = cP.get(first).getVertsOffset() / 3 + cInd.get(first);
        int sIndex = cP.get(second).getVertsOffset() / 3 + cInd.get(second);

        while (second - first > 1) {
            float[] pf = points.get(first);
            float[] ps = points.get(second);
            float[] npf = points.get(first + 1);
            float[] nps = points.get(second - 1);
            float x1Dist = SurfaceLibrary.uncheckedGetSquaredDistance(ps, npf);
            float x2Dist = SurfaceLibrary.uncheckedGetSquaredDistance(pf, nps);

            if (x1Dist < x2Dist) {
                first++;
                int newIndex = cP.get(first).getVertsOffset() / 3 + cInd.get(first);
                boolean flip = getTriangleOrientation(pf, ps, npf);
                result.add(fIndex);
                if (flip) {
                    result.add(sIndex);
                    result.add(newIndex);
                } else {
                    result.add(newIndex);
                    result.add(sIndex);
                }
                fIndex = newIndex;
            } else {
                second--;
                int newIndex = cP.get(second).getVertsOffset() / 3 + cInd.get(second);
                boolean flip = getTriangleOrientation(pf, ps, nps);
                result.add(fIndex);
                if (flip) {
                    result.add(sIndex);
                    result.add(newIndex);
                } else {
                    result.add(newIndex);
                    result.add(sIndex);
                }
                sIndex = newIndex;
            }
        }
        return result;
    }

    public void makeBorders() {
        //TODO: neresi pripady, kdy je hranice rozdelena na vice casti
        //TODO: spatne, doresit
        Set<List<Integer>> finalBorders = new HashSet<List<Integer>>();
        for (List<Integer> b : borders) {
            //2x projde hranici, zacne vytvaret novou hranici od prvni "hrany" invalid-valid
            List<Integer> newBorder = new LinkedList<Integer>();
            boolean oldValid = true;
            boolean hasStarted = false;
            boolean hasInvalids = false;
            boolean finished = false;

            for (int n = 0; n < 2; n++) {
                if (!finished) {
                    for (Integer ind : b) {
                        boolean valid = sValidVerts.contains(ind);
                        if (!valid) {
                            hasInvalids = true;
                        } else if (!oldValid) {
                            hasStarted = true;
                        }

                        if (hasStarted && valid) {
                            newBorder.add(ind);
                        }
                        if (hasStarted && !valid) {
                            //TODO: zabezpeceni proti odriznuti koncoveho bodu - spravne? muze delat problemy? (diry)...
                            //mozna bude lepsi tu diru "zalepit" - nevede tam hrana, ale stejne to bude degenerovany trojuhelnik
                            if (newBorder.size() > 1) {
                                finished = true;
                                break;
                            } else {
                                newBorder.clear();
                                hasStarted = false;
                            }
                        }

                        oldValid = valid;
                    }
                }
            }

            finalBorders.add(hasInvalids ? newBorder : b);
        }

        borders = finalBorders;
    }

    //parametr - normaly dovnitr/ven
    public void buildSphericalPatch() {
        verts = new ArrayList<Float>();
        indices = new ArrayList<Integer>();
        normals = new ArrayList<Float>();
        coloringInfo = new ArrayList<Float>();

        //pro preklad indexu
        indexMap = new HashMap<Integer, Integer>();

        //vrcholy a normaly
        int index = 0;
        float[] patchVerts = patch.getVertsCopy();
        float sign = inner ? -1 : 1;
        
        //pro barycentricke souradnice - nenormalizovana normala + d roviny a delka normaly^2
        float[] a = null, b = null, c = null, ab = null, bc = null, ca = null;
        float[] pn = null;
        float nls = 1f;
        if(definingSpheres.length == 3)
        {
            //posun od stredu atomu
            float[] sc = sphere.getPositionArray();
            float ratio = sphere.r / (definingSpheres[0].r + sphere.r);
            a = SurfaceLibrary.uncheckedLerp(sc, definingSpheres[0].getPositionArray(), ratio);
            ratio = sphere.r / (definingSpheres[1].r + sphere.r);
            b = SurfaceLibrary.uncheckedLerp(sc, definingSpheres[1].getPositionArray(), ratio);
            ratio = sphere.r / (definingSpheres[2].r + sphere.r);
            c = SurfaceLibrary.uncheckedLerp(sc, definingSpheres[2].getPositionArray(), ratio);
            
            ab = SurfaceLibrary.uncheckedSubtractVectors(b, a); 
            float[] ac = SurfaceLibrary.uncheckedSubtractVectors(c, a);
            
            float[] t = SurfaceLibrary.uncheckedCrossProduct(ab, ac);
            pn = SurfaceLibrary.uncheckedGetPlane(t, a);
            nls = SurfaceLibrary.uncheckedSquaredLength(t);
            
            bc = SurfaceLibrary.uncheckedSubtractVectors(c, b);
            ca = SurfaceLibrary.uncheckedNegate(ac);
        }
        
        for (Integer ind : sValidVerts) {
            indexMap.put(ind, index++);
            verts.add(sVerts[ind * 3]);
            verts.add(sVerts[ind * 3 + 1]);
            verts.add(sVerts[ind * 3 + 2]);
            
            normals.add(patchVerts[ind * 3] * sign);
            normals.add(patchVerts[ind * 3 + 1] * sign);
            normals.add(patchVerts[ind * 3 + 2] * sign);
            
            if(definingSpheres.length == 1)
            {
                coloringInfo.add(1f);
                coloringInfo.add(0f);
                coloringInfo.add(0f);
            } else if(definingSpheres.length == 3) {
                //barycentricke souradnice prumetu vrcholu do roviny trojuhelnika
                float[] point = new float[] {sVerts[ind * 3], sVerts[ind * 3 + 1], sVerts[ind * 3 + 2]};
                float dd = SurfaceLibrary.uncheckedGetPlaneD(pn, point) - pn[3];
                float[] ppoint = SurfaceLibrary.uncheckedShift(point, pn, -dd);
                
                float[] bp = SurfaceLibrary.uncheckedSubtractVectors(ppoint, b);
                float[] cp = SurfaceLibrary.uncheckedSubtractVectors(ppoint, c);
                float[] ap = SurfaceLibrary.uncheckedSubtractVectors(ppoint, a);
                
                float[] na = SurfaceLibrary.uncheckedCrossProduct(bc, bp);
                float[] nb = SurfaceLibrary.uncheckedCrossProduct(ca, cp);
                float[] nc = SurfaceLibrary.uncheckedCrossProduct(ab, ap);
                
                float bar0 = SurfaceLibrary.uncheckedDotProduct(na, pn)/nls;
                float bar1 = SurfaceLibrary.uncheckedDotProduct(nb, pn)/nls;
                float bar2 = SurfaceLibrary.uncheckedDotProduct(nc, pn)/nls;
                
                float l = bar0 + bar1 + bar2;
                bar0/=l;
                bar1/=l;
                bar2/=l;
                
                coloringInfo.add(bar0);
                coloringInfo.add(bar1);
                coloringInfo.add(bar2);
            }
        }
        //faces
        int[] patchFaces = patch.getFacesCopy();
        int firstIndex = inner ? 2 : 1;
        int secondIndex = 3 - firstIndex;
        for (int i = 0; i < patchFaces.length; i += 3) {
            if (sValidVerts.contains(patchFaces[i]) && sValidVerts.contains(patchFaces[i + 1]) && sValidVerts.contains(patchFaces[i + 2])) {
                indices.add(indexMap.get(patchFaces[i]));
                indices.add(indexMap.get(patchFaces[i + firstIndex]));
                indices.add(indexMap.get(patchFaces[i + secondIndex]));
            }
        }
        //hranice
        //TODO: nelze insite?
        Set<List<Integer>> newBorders = new HashSet<List<Integer>>();
        for (List<Integer> border : borders) {
            List<Integer> newBorder = new LinkedList<Integer>();
            for (Integer ind : border) {
                newBorder.add(indexMap.get(ind));
            }
            newBorders.add(newBorder);
        }
        borders = newBorders;

        //aktualizace borderVerts
        /*Set<Integer> newBV = new HashSet<Integer>();
        for (Integer ind: borderVerts) {
        newBV.add(indexMap.get(ind));
        }
        borderVerts = newBV;*/
    }

    //parametr - normaly dovnitr/ven
//    public void buildCircularSphericalPatch(boolean inner) {
//        //TODO: vhodnejsi zrejme arraylist nebo pole
//        verts = new ArrayList<Float>();
//        indices = new ArrayList<Integer>();
//        normals = new ArrayList<Float>();
//
//        //pro preklad indexu
//        indexMap = new HashMap<Integer, Integer>();
//
//        //vrcholy a normaly
//        int index = 0;
//        float sign = inner ? -1 : 1;
//        for (Integer ind : sValidVerts) {
//            indexMap.put(ind, index++);
//            verts.add(sVerts[ind * 3]);
//            verts.add(sVerts[ind * 3 + 1]);
//            verts.add(sVerts[ind * 3 + 2]);
//
//            float normal[] = new float[]{sVerts[ind * 3], sVerts[ind * 3 + 1], sVerts[ind * 3 + 2]};
//            normal = SurfaceLibrary.uncheckedGetVector(sphere, normal);
//            SurfaceLibrary.uncheckedNormalizeModify(normal);
//
//            normals.add(normal[0]);
//            normals.add(normal[1]);
//            normals.add(normal[2]);
//        }
////        //faces
////        int[] patchFaces = patch.getFacesCopy();
////        int firstIndex = inner?2:1;
////        int secondIndex = 3-firstIndex;
////        for (int i=0;i<patchFaces.length;i+=3) {
////            if (sValidVerts.contains(patchFaces[i]) && sValidVerts.contains(patchFaces[i+1]) && sValidVerts.contains(patchFaces[i+2])) {
////                indices.add(indexMap.get(patchFaces[i]));
////                indices.add(indexMap.get(patchFaces[i+firstIndex]));
////                indices.add(indexMap.get(patchFaces[i+secondIndex]));
////            }
////        }
//        //hranice
//        //TODO: nelze insite?
//        Set<List<Integer>> newBorders = new HashSet<List<Integer>>();
//        for (List<Integer> border : borders) {
//            List<Integer> newBorder = new LinkedList<Integer>();
//            for (Integer ind : border) {
//                newBorder.add(indexMap.get(ind));
//            }
//            newBorders.add(newBorder);
//        }
//        borders = newBorders;
//
//        //aktualizace borderVerts
//        /*Set<Integer> newBV = new HashSet<Integer>();
//        for (Integer ind: borderVerts) {
//        newBV.add(indexMap.get(ind));
//        }
//        borderVerts = newBV;*/
//    }

//    @Override
//    public void debugShow(GL2 gl) {
//        //if (gl!=null)return;
//        //gl.glEnable(GL.GL_CULL_FACE);
//        gl.glDisable(GL2.GL_LIGHTING);
//        gl.glColor3f(0, 0, 1);
//        gl.glBegin(GL2.GL_POINTS);
//        for (Integer i : sValidVerts) {
//            gl.glVertex3fv(sVerts, i*3);
//        }
//        gl.glEnd();
//        /*gl.glColor3f(1, 0, 0);
//        gl.glBegin(GL.GL_LINE_STRIP);
//        for (List<float[]> b: neighVerts)
//        for (float[] v: b){
//            gl.glVertex3fv(v, 0);
//            gl.glColor3f(1, 1, 1);
//        }
//        gl.glEnd();*/
//        gl.glEnable(GL2.GL_LIGHTING);
//        //super.debugShow(gl);
//    }
    public List<Integer> fillContours(boolean applyNonHoleTolerance) {
        //jak daleko se musi od sebe vyskytnout 2 "sousedni" vrcholy, aby bylo nutne pouzit fillContourHole
        //TODO: zpetne odstranit nevyuzite kousky platu?
        //float nonHoleTolerance = sphere.getr();
        applyNonHoleTolerance = applyNonHoleTolerance && !circular;
        float nonHoleTolerance = circular ? 0 : patch.getResolution() * 3;
        //List<Integer> result = new LinkedList<Integer>();

        //sestavi mapu souradnic hranicnich bodu
        Map<Integer, float[]> bpMap = new HashMap<Integer, float[]>();
        for (Integer ind : borderVerts) {
            bpMap.put(ind, new float[]{sVerts[ind * 3], sVerts[ind * 3 + 1], sVerts[ind * 3 + 2]});
        }

        List<Set<Integer>> neighbors = getNeighbors();

        int bOffset = vertOffset / 3;

        List<Integer> result = new LinkedList<Integer>();
        for (int i = 0; i < contourIndices.size(); i++) {
            List<Integer> semiResult = new LinkedList<Integer>();
            List<Integer> cInd = contourIndices.get(i);
            //TODO: cacheovani patch
            List<TrianglePatch> cP = contourPatches.get(i);
            List<float[]> points = neighVerts.get(i);
            int ci = 0;
            if (points.isEmpty()) {
                continue;
            }
            //najde prvni hranicni vrchol
            float[] point = points.get(0);
            float minDist = -1;
            int bi = -1;
            for (Integer ind : borderVerts) {
                float[] bPoint = bpMap.get(ind);
                float dist = SurfaceLibrary.uncheckedGetSquaredDistance(bPoint, point);
                if (dist < minDist || minDist < 0) {
                    minDist = dist;
                    bi = ind;
                }
            }

            //"siti"
            int limit = cInd.size() * 5;
            Set<Integer> visited = new HashSet<Integer>();
            TrianglePatch oldTp = null;
            int firstB = bi;

            //osetri pripady, kdy neexistuji vnitrni vrcholy pro zaplnovani
            if (bi < 0) {
                result.addAll(fillContourHole(cP, cInd, points));
                //result.clear();

//                int firsti = cP.get(0).getVertsOffset()/3 + cInd.get(0);
//                int old = cP.get(1).getVertsOffset()/3 + cInd.get(1);
//                for (ci = 2; ci<cP.size(); ci++) {
//                    int cOffset = cP.get(ci).getVertsOffset()/3;
//                    int vi = cOffset + cInd.get(ci);
//                    result.add(firsti);
//                    result.add(vi);
//                    result.add(old);
//                    old = vi;
//                }
                //result = null;
                //return result;
                continue;
            }

            //kolik vntrnich vrcholu bylo zpracovano, zda je mozne diru zasit pomoci fillContourHole
            int processedBorderVerts = 1;
            boolean cutPotential = false;
            //zpracovava dokud jsou dalsi body v konture a dokud nenarazi na uz navstiveny vrchol
            while (ci < cInd.size() - 1) {
                if (limit-- < 0) {
                    break;
                }
                visited.add(bi);
                point = points.get(ci);
                int nextci = (ci < cInd.size() - 1) ? ci + 1 : ci;
                float[] nextCPoint = points.get(nextci);
                minDist = -1;
                int nextbi = bi;

                TrianglePatch tp = cP.get(nextci);
                int nextcOffset = tp.getVertsOffset() / 3;
                int cOffset = cP.get(ci).getVertsOffset() / 3;

                Set<Integer> neighs = neighbors.get(bi);
                //for (Integer ind: neighs) {
                for (Integer ind : borderVerts) {
//                    if (!borderVerts.contains(ind) || visited.contains(ind)) {
//                        continue;
//                    }
                    float[] bPoint = bpMap.get(ind);
                    float dist = SurfaceLibrary.uncheckedGetSquaredDistance(bPoint, nextCPoint);
                    if (dist < minDist || minDist < 0) {
                        minDist = dist;
                        nextbi = ind;
                    }
                }
                //zasije rozdil mezi bi a nextbi
                if (!neighs.contains(nextbi)) {
                    Deque<Integer> borderPath = findBorderPath(bi, nextbi, neighbors, neighs, 0);

                    //doplnuje podle nalezene cesty
                    if (borderPath != null) {
                        while (borderPath.size() > 1) {
                            int bi1 = borderPath.removeFirst();
                            int bi2 = borderPath.peekFirst();
                            int rbi1 = indexMap.get(bi1);
                            int rbi2 = indexMap.get(bi2);
                            if (!circular || (!circularInvalids.contains(bi1) && !circularInvalids.contains(bi2))) {
                                boolean flip = getTriangleOrientation(point, bpMap.get(bi1), bpMap.get(bi2));
                                semiResult.add(cOffset + cInd.get(ci));
                                if (flip) {
                                    semiResult.add(bOffset + rbi1);
                                    semiResult.add(bOffset + rbi2);
                                } else {
                                    semiResult.add(bOffset + rbi2);
                                    semiResult.add(bOffset + rbi1);
                                }
                            }
                        }
                    }
                }
                if (applyNonHoleTolerance && minDist > nonHoleTolerance) {
//                    semiResult = fillContourHole(cP, cInd, points);
//                    bi = firstB;
//                    break;
                    cutPotential = true;
                }

                int rbi = indexMap.get(bi);
                int nextrbi = indexMap.get(nextbi);
                /*rbi = indexMap.values().iterator().next();
                nextrbi=rbi;*/

                float distX1 = SurfaceLibrary.uncheckedGetSquaredDistance(point, bpMap.get(nextbi));
                float distX2 = SurfaceLibrary.uncheckedGetSquaredDistance(nextCPoint, bpMap.get(bi));

                //zmena
                //TODO: muze byt oldTp null?
//                if (!tp.equals(oldTp)) {
//                    visited.clear();
//                }

                oldTp = tp;

                float[] bPoint = bpMap.get(bi);
                float[] nextBPoint = bpMap.get(nextbi);

                if (distX1 < distX2 && bi != nextbi) {
                    if (!circular || (!circularInvalids.contains(bi) && !circularInvalids.contains(nextbi))) {
                        boolean flip = getTriangleOrientation(point, bPoint, nextBPoint);
                        semiResult.add(cOffset + cInd.get(ci));
                        if (flip) {
                            semiResult.add(bOffset + rbi);
                            semiResult.add(bOffset + nextrbi);
                        } else {
                            semiResult.add(bOffset + nextrbi);
                            semiResult.add(bOffset + rbi);
                        }
                    }
                    bi = nextbi;
                    processedBorderVerts++;
                } else {
                    if (!circular || (!circularInvalids.contains(bi))) {
                        boolean flip = getTriangleOrientation(point, nextCPoint, bPoint);
                        semiResult.add(cOffset + cInd.get(ci));
                        if (flip) {
                            semiResult.add(nextcOffset + cInd.get(nextci));
                            semiResult.add(bOffset + rbi);
                        } else {
                            semiResult.add(bOffset + rbi);
                            semiResult.add(nextcOffset + cInd.get(nextci));
                        }
                    }
                    ci = nextci;
                }
            }
            if (limit < 0) {
                semiResult.clear();
                return null;
            }

            //pouze pokud malo vnitrnich vrcholu
            if (cutPotential && processedBorderVerts < 3) {
                semiResult = fillContourHole(cP, cInd, points);
                bi = firstB;
            }

            //dotahne do konce
            if (bi != firstB) {
                Set<Integer> neighs = neighbors.get(bi);
                Deque<Integer> borderPath = findBorderPath(bi, firstB, neighbors, neighs, 0);
                int cOffset = cP.get(ci).getVertsOffset() / 3;

                //doplnuje podle nalezene cesty
                if (borderPath != null) {
                    while (borderPath.size() > 1) {
                        int bi1 = borderPath.removeFirst();
                        int bi2 = borderPath.peekFirst();
                        int rbi1 = indexMap.get(bi1);
                        int rbi2 = indexMap.get(bi2);
                        if (!circular || (!circularInvalids.contains(bi1) && !circularInvalids.contains(bi2))) {
                            boolean flip = getTriangleOrientation(point, bpMap.get(bi1), bpMap.get(bi2));
                            semiResult.add(cOffset + cInd.get(ci));
                            if (flip) {
                                semiResult.add(bOffset + rbi1);
                                semiResult.add(bOffset + rbi2);
                            } else {
                                semiResult.add(bOffset + rbi2);
                                semiResult.add(bOffset + rbi1);
                            }
                        }
                    }
                }
            }
            result.addAll(semiResult);
        }

        return result;
    }

    //vrati orientaci trojuhelnika podle dane koule
    private boolean getTriangleOrientation(float[] a, float[] b, float[] c) {
        float[] v1 = SurfaceLibrary.uncheckedGetVector(a, b);
        float[] v2 = SurfaceLibrary.uncheckedGetVector(a, c);
        float[] v3 = SurfaceLibrary.uncheckedGetVector(b, c);
        if (SurfaceLibrary.uncheckedSquaredLength(v3) > SurfaceLibrary.uncheckedSquaredLength(v2)) {
            v2 = SurfaceLibrary.uncheckedNegate(v1);
            v1 = v3;
        }
        float[] vn = SurfaceLibrary.uncheckedGetVector(sphere, a);
        float[] vc = SurfaceLibrary.uncheckedCrossProduct(v1, v2);
        return !inner ^ (SurfaceLibrary.uncheckedDotProduct(vn, vc) < 0);
    }

    //pomocna metoda pro nalezeni cesty mezi 2 hranicnimi vrcholy, maxLevel - maximalni delka cesty, 0 = neomezeno
    @SuppressWarnings("unchecked")
    private Deque<Integer> findBorderPath(int bi, int nextbi, List<Set<Integer>> neighbors, Set<Integer> bineighs, int maxLevel) {
        //fronta cest
        Deque<Deque<Integer>> queue = new LinkedList<Deque<Integer>>();
        Set<Integer> alreadyOnPath = new HashSet<Integer>();
        alreadyOnPath.add(bi);
        //prvotni naplneni prohledavane fronty
        for (Integer bind : bineighs) {
            if (borderVerts.contains(bind)) {
                Deque<Integer> path = new LinkedList<Integer>();
                path.add(bind);
                alreadyOnPath.add(bind);
                queue.add(path);
            }
        }
        //prohledavani do sirky
        Deque<Integer> borderPath = null;
        while (!queue.isEmpty()) {
            Deque<Integer> path = queue.removeFirst();
            if (maxLevel > 0 && path.size() > maxLevel) {
                return new LinkedList<Integer>();
            }
            int lastPathIndex = path.getLast();
            alreadyOnPath.add(lastPathIndex);
            Set<Integer> nextNeighs = neighbors.get(lastPathIndex);
            if (nextNeighs.contains(nextbi)) {
                borderPath = path;
                borderPath.addFirst(bi);
                borderPath.addLast(nextbi);
                break;
            } else {
                for (Integer bind : nextNeighs) {
                    if (borderVerts.contains(bind) && !alreadyOnPath.contains(bind)) {
                        Deque<Integer> nextPath = new LinkedList<Integer>(path);
                        nextPath.add(bind);
                        queue.add(nextPath);
                    }
                }
            }
        }
        return borderPath;
    }
}