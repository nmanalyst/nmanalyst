package cz.caver.controller.algorithm.surface;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 *
 */
public class SphereSet {

    protected Sphere[] spheres;
    //jak maly uhel znamena, ze atomy lezi v rovine
    private float angleTolerance;
    //sonda
    protected Sphere probe;
    //!!!!!!! odstranit
    protected Sphere debugSphere;
    //stred "molekuly", hranice, vnejsi atom
    private float[] setCenter;
    private float[] minCorner;
    private float[] maxCorner;
    private Sphere outmostSphere;
    //startovni hrana, trojuhelnik
    //protected SphereEdge startEdge;
    protected SphereTriangle startTriangle;
    //seznam trojuhelniku a hran
    protected LinkedList<SphereTriangle> sphereTriangles;
    protected LinkedList<SphereEdge> sphereEdges;
    //sousede atomu
    private Map<Sphere, List<Sphere>> neighbors;
    //volne hrany - dotykajici se sonda nemuze kolidovat s jinymi atomy
    //taky RS-free edges
    protected Set<SphereEdge> freeEdges;
    //atomy volnych hran
    //TODO: je mozne odstranit
    private Set<Sphere> freeEdgesSpheres;
    //mapa volnych hran
    Map<Sphere, Set<Sphere>> freeMap;
    //komponenty neobsahujici volne hrany
    private List<Set<Sphere>> components;
    //mapa polygonu - ke kazde kouli mnozina kouli ve polygonech,
    //ve kterych lezi dana koule lezi
    private Map<Sphere, Set<Sphere>> polygonMap;
    //vnejsi hrany polygonu a vnitrni trojuhelniky k nim - dulezite pro napojeni povrchu
    private Map<SphereEdge, SphereTriangle> polygonEdges;
    //povrchove atomy
    private Set<Sphere> surfaceSpheres;
    //povrchove atomy, u kterych jeste neprobehl pruzkum okoli
    private Set<Sphere> spheresToCheck;
    private Set<Sphere> spheresToCheckFreeEdges;
    //mapa trojuhelniku k atomum
    protected Map<Sphere, List<SphereTriangle>> triangleMap;

//protected SphereTriangle debt;
    public SphereSet(Sphere[] spheres, Sphere probe, float angleTolerance) {
        this.probe = probe;
        this.spheres = spheres;
        this.angleTolerance = angleTolerance;
    }

    public void buildSurface(boolean refine, boolean useOcTree) {
        findSetCenterAndCorners();
        buildNeighborsMap(useOcTree);

        freeEdges = new HashSet<SphereEdge>();
        freeEdgesSpheres = new HashSet<Sphere>();
        freeMap = new HashMap<Sphere, Set<Sphere>>();
        //findFreeEdges();
        //TODO: zrusit, vytahnout sestaveni volnych hran
        //buildComponents();
        /*System.out.print("Free Edges: ");
        System.out.println(freeEdges.size());
        System.out.print("Components: ");
        System.out.println(components.size());*/
        /*findSetCenter();
        findOutmostSphere();
        startSurface();*/

        sphereTriangles = new LinkedList<SphereTriangle>();
        sphereEdges = new LinkedList<SphereEdge>();
        polygonMap = new HashMap<Sphere, Set<Sphere>>();
        polygonEdges = new HashMap<SphereEdge, SphereTriangle>();

        surfaceSpheres = new HashSet<Sphere>();
        spheresToCheck = new HashSet<Sphere>();
        spheresToCheckFreeEdges = new HashSet<Sphere>();
        triangleMap = new HashMap<Sphere, List<SphereTriangle>>();
        for (Sphere s : spheres) {
            triangleMap.put(s, new LinkedList<SphereTriangle>());
        }

        /*for (Set<Sphere> component: components) {
        SphereTriangle start = findStartTriangle(component);
        addSurfaceFromStartTriangle(start);
        }*/

        //TODO: vyresit lepe?
        Set<Sphere> component = new HashSet<Sphere>();
        component.addAll(Arrays.asList(spheres));

        SphereTriangle start = null;
        //pokud selze (volna hrana...), pokousi se s atomem nepocitat
        while (start == null && !component.isEmpty()) {
            start = findStartTriangle(component);
        }
        while (start != null) {
            //TODO: pridat kontrolu free edges jenom pro povrchove atomy?
            surfaceSpheres.add(start.vertices[0]);
            surfaceSpheres.add(start.vertices[1]);
            surfaceSpheres.add(start.vertices[2]);
            spheresToCheck.add(start.vertices[0]);
            spheresToCheck.add(start.vertices[1]);
            spheresToCheck.add(start.vertices[2]);
            spheresToCheckFreeEdges.add(start.vertices[0]);
            spheresToCheckFreeEdges.add(start.vertices[1]);
            spheresToCheckFreeEdges.add(start.vertices[2]);
            addSurfaceFromStartTriangle(start);
            findFreeEdgesOnSpheresToCheck();
            start = findNextStartTriangle();
            //debt = start;
            //start = null;
        }

        if (refine) {
            refineSurface();
        }
        //completeFreeEdges();
    }

    /*   public void buildPatches(float resolution) {
    if (resolution<=0.0f) return;
    for (SphereTriangle t:sphereTriangles) {
    t.makePatch(resolution);
    }
    for (SphereEdge e:sphereEdges) {
    e.makePatch(resolution);
    }
    }*/
    private void buildNeighborsMap(boolean useOcTree) {
        neighbors = new HashMap<Sphere, List<Sphere>>();

        if (useOcTree) {
            List<Sphere> slist = Arrays.asList(spheres);
            SphereOctree root = new SphereOctree(3, 200, slist, minCorner, maxCorner, probe);
            for (Sphere s : spheres) {
                Set<Sphere> set = new HashSet<Sphere>();
                root.addNeighborsToSet(s, probe, set);
                neighbors.put(s, new LinkedList<Sphere>(set));
            }
        } else {
            for (Sphere s : spheres) {
                List<Sphere> list = new LinkedList<Sphere>();
                for (Sphere t : spheres) {
                    if (t.equals(s)) {
                        continue;
                    }
                    float testDist = s.getr() + t.getr() + probe.getd();
                    testDist *= testDist;
                    if (t.getCenterSquaredDistance(s) <= testDist) {
                        list.add(t);
                    }
                }
                neighbors.put(s, list);
            }
        }
    }

    //TODO: je treba testovat presneji, zda muze vzniknout trojuhelnik - spravne?
    private void findFreeEdges() {
        freeEdges = new HashSet<SphereEdge>();
        for (Sphere s : spheres) {
            List<Sphere> neighs = neighbors.get(s);
            float p_s = probe.getr() + s.getr();

            for (Sphere n : neighs) {
                boolean free = true;

                float dist = s.getCenterDistance(n);
                float pAngle = SurfaceLibrary.getAlphaFromTriangle(
                        probe.getr() + n.getr(), dist, p_s);

                float[] p2Dpos = new float[]{
                    (float) Math.cos(pAngle) * p_s,
                    (float) Math.sin(pAngle) * p_s, 0.0f};
                for (Sphere nn : neighbors.get(n)) {
                    if (neighs.contains(nn)) {

                        //promitne sondu a nn do roviny,
                        //zjisti zda se mohou protnout
                        float nn_s = s.getCenterDistance(nn);
                        float nnAngle =
                                SurfaceLibrary.getAlphaFromTriangle(
                                n.getCenterDistance(nn), dist, nn_s);

                        float[] nn2Dpos = new float[]{
                            (float) Math.cos(nnAngle) * nn_s,
                            (float) Math.sin(nnAngle) * nn_s, 0.0f};

                        float checkDist_sqr =
                                SurfaceLibrary.uncheckedGetSquaredDistance(
                                p2Dpos, nn2Dpos);

                        float p_nn_sqr = probe.getr() + nn.getr();
                        p_nn_sqr *= p_nn_sqr;

                        if (checkDist_sqr < p_nn_sqr) {
                            free = false;
                            break;
                        }
                    }
                    //if (!free)break;
                }
                if (free) {
                    SphereEdge e = new SphereEdge(s, n);
                    e.setFree(true);
                    freeEdges.add(e);
                }
            }
        }
    }

    //pouze na SpheresToCheck
    private void findFreeEdgesOnSpheresToCheck() {
        for (Sphere s : spheresToCheckFreeEdges) {
            List<Sphere> neighs = neighbors.get(s);
            float p_s = probe.getr() + s.getr();

            for (Sphere n : neighs) {
                boolean free = true;

                float dist = s.getCenterDistance(n);
                float pAngle = SurfaceLibrary.getAlphaFromTriangle(
                        probe.getr() + n.getr(), dist, p_s);

                float[] p2Dpos = new float[]{
                    (float) Math.cos(pAngle) * p_s,
                    (float) Math.sin(pAngle) * p_s, 0.0f};
                for (Sphere nn : neighbors.get(n)) {
                    if (neighs.contains(nn)) {

                        //promitne sondu a nn do roviny,
                        //zjisti zda se mohou protnout
                        float nn_s = s.getCenterDistance(nn);
                        float nnAngle =
                                SurfaceLibrary.getAlphaFromTriangle(
                                n.getCenterDistance(nn), dist, nn_s);

                        float[] nn2Dpos = new float[]{
                            (float) Math.cos(nnAngle) * nn_s,
                            (float) Math.sin(nnAngle) * nn_s, 0.0f};

                        float checkDist_sqr =
                                SurfaceLibrary.uncheckedGetSquaredDistance(
                                p2Dpos, nn2Dpos);

                        float p_nn_sqr = probe.getr() + nn.getr();
                        p_nn_sqr *= p_nn_sqr;

                        if (checkDist_sqr < p_nn_sqr) {
                            free = false;
                            break;
                        }
                    }
                    //if (!free)break;
                }
                if (free) {
                    SphereEdge e = new SphereEdge(s, n);
                    e.setFree(true);
                    freeEdges.add(e);

                    freeEdgesSpheres.add(e.ends[0]);
                    freeEdgesSpheres.add(e.ends[1]);

                    if (!freeMap.containsKey(e.ends[0])) {
                        Set<Sphere> temp = new HashSet<Sphere>();
                        temp.add(e.ends[1]);
                        freeMap.put(e.ends[0], temp);
                    } else {
                        freeMap.get(e.ends[0]).add(e.ends[1]);
                    }

                    if (!freeMap.containsKey(e.ends[1])) {
                        Set<Sphere> temp = new HashSet<Sphere>();
                        temp.add(e.ends[0]);
                        freeMap.put(e.ends[1], temp);
                    } else {
                        freeMap.get(e.ends[1]).add(e.ends[0]);
                    }
                }
            }
        }
        spheresToCheckFreeEdges.clear();
    }

    //hleda startovni trojuhelnik dalsi komponenty
    private SphereTriangle findNextStartTriangle() {
        List<Sphere> processedSpheres = new LinkedList<Sphere>();
        for (Sphere s : spheresToCheck) {
            if (freeMap.containsKey(s)) {
                //TODO: muze takhle byt?
                s = freeMap.get(s).iterator().next();
                if (surfaceSpheres.contains(s)) {
                    continue;
                }
            }
            //hleda mozny trojuhelnik
            for (Sphere n1 : neighbors.get(s)) {
                //odmitne, pokud lezi mimo vnitrek povrchu
                //TODO: ok? testuje pouze nejblizsi rovinu
                SphereTriangle minT = null;
                float minD = -1;
                for (SphereTriangle t : triangleMap.get(s)) {
                    float d = t.probe.getCenterSquaredDistance(n1);
                    if (d < minD || minD < 0) {
                        minD = d;
                        minT = t;
                    }
                }

                if (minT != null) {
                    float d = SurfaceLibrary.uncheckedDotProduct(minT.normal, n1.getPositionArray()) + minT.planeD;
                    if (d < 0) {
                        continue;
                    }
                }

                for (Sphere n2 : neighbors.get(s)) {
                    //pouze jednou, pro ruzne n1 n2, n1 a n2 jsou v dosahu, n1 n2 jeste nejsou v povrchu
                    if (n1.equals(n2) || n1.hashCode() > n2.hashCode()
                            || surfaceSpheres.contains(n1) || surfaceSpheres.contains(n2)) {
                        continue;
                    }
                    float checkDist1 = n1.getCenterSquaredDistance(n2);
                    float checkDist2 = n1.getr() + n2.getr() + probe.getd();
                    checkDist2 *= checkDist2;
                    if (checkDist1 > checkDist2) {
                        continue;
                    }

                    //najde polohy 2 sond, testuje, zda neprotinaji ostatni atomy
                    Sphere probes[] = SurfaceLibrary.uncheckedGetContactSpheres(s, n1, n2, probe.getr());
                    for (Sphere p : probes) {
                        boolean passed = true;
                        for (Sphere test : neighbors.get(s)) {
                            if (test.equals(n1) || test.equals(n2)) {
                                continue;
                            }
                            checkDist1 = p.getCenterSquaredDistance(test);
                            checkDist2 = p.getr() + test.getr();
                            checkDist2 *= checkDist2;
                            if (checkDist1 <= checkDist2) {
                                passed = false;
                                break;
                            }
                        }

                        if (passed) {
                            SphereEdge a = new SphereEdge(s, n1);
                            SphereEdge b = new SphereEdge(n1, n2);
                            SphereEdge c = new SphereEdge(n2, s);

                            SphereTriangle result = new SphereTriangle(a, b, c, p);

                            spheresToCheck.removeAll(processedSpheres);
                            return result;
                        }
                    }
                }
            }
            processedSpheres.add(s);
        }
        //trojuhelnik nenalezen
        spheresToCheck.removeAll(processedSpheres);
        return null;
    }

    //sestavi RS komponenty
    private void buildComponents() {
        //v pendingSpheres jsou nezpracovane atomy
        //ve freeEdgesSpheres atomy nalezici volnym hranam
        //v nonFreeSpheres nezpracovane atomy nenalezici volnym hranam
        //freeMap je zapis volnych hran ve vhodne podobe pro algoritmus
        Set<Sphere> pendingSpheres = new HashSet<Sphere>(Arrays.asList(spheres));
        freeEdgesSpheres = new HashSet<Sphere>();
        freeMap = new HashMap<Sphere, Set<Sphere>>();
        for (SphereEdge e : freeEdges) {
            freeEdgesSpheres.add(e.ends[0]);
            freeEdgesSpheres.add(e.ends[1]);

            if (!freeMap.containsKey(e.ends[0])) {
                Set<Sphere> temp = new HashSet<Sphere>();
                temp.add(e.ends[1]);
                freeMap.put(e.ends[0], temp);
            } else {
                freeMap.get(e.ends[0]).add(e.ends[1]);
            }

            if (!freeMap.containsKey(e.ends[1])) {
                Set<Sphere> temp = new HashSet<Sphere>();
                temp.add(e.ends[0]);
                freeMap.put(e.ends[1], temp);
            } else {
                freeMap.get(e.ends[1]).add(e.ends[0]);
            }
        }
        Set<Sphere> nonFreeSpheres = new HashSet<Sphere>(pendingSpheres);
        nonFreeSpheres.removeAll(freeEdgesSpheres);

        //postupne prohledavani do hloubky omezeno volnymi hranami
        components = new LinkedList<Set<Sphere>>();
        while (!nonFreeSpheres.isEmpty()) {
            Set<Sphere> component = new HashSet<Sphere>();

            /*Sphere s = pendingSpheres.iterator().next();
            while (freeMap.containsKey(s)) {
            pendingSpheres.remove(s);
            s = pendingSpheres.iterator().next();
            }*/
            Sphere s = nonFreeSpheres.iterator().next();

            /*pendingSpheres.remove(s);
            nonFreeSpheres.remove(s);*/
            component.add(s);

            LinkedList<Sphere> queue = new LinkedList<Sphere>();
            while (s != null) {
                component.add(s);
                pendingSpheres.remove(s);
                nonFreeSpheres.remove(s);

                //zamezeni pruchodu pres volnou hranu
                if (freeMap.containsKey(s)) {
                    //TODO: bylo spatne - v neighbors mohou byt i jine prechody, ted ok?
                    break;
//                    LinkedList<Sphere> neighs =
//                            new LinkedList<Sphere>(neighbors.get(s));
//                    neighs.removeAll(freeMap.get(s));
//                    queue.addAll(neighs);
                } else {
                    queue.addAll(neighbors.get(s));
                }

                Sphere t = null;
                while (t == null && !queue.isEmpty()) {
                    t = queue.removeFirst();
                    if (!pendingSpheres.contains(t)) {
                        t = null;
                    }
                }

                s = t;
            }

            components.add(component);
        }
    }

    private void findSetCenterAndCorners() {
        setCenter = new float[]{0.0f, 0.0f, 0.0f};
        if (spheres.length == 0) {
            return;
        }
        minCorner = new float[]{spheres[0].getx(), spheres[0].gety(), spheres[0].getz()};
        maxCorner = new float[]{spheres[0].getx(), spheres[0].gety(), spheres[0].getz()};
        for (Sphere sphere : spheres) {
            setCenter[0] += sphere.getx();
            setCenter[1] += sphere.gety();
            setCenter[2] += sphere.getz();

            if (sphere.getx() + sphere.getr() > maxCorner[0]) {
                maxCorner[0] = sphere.getx() + sphere.getr();
            }
            if (sphere.gety() + sphere.getr() > maxCorner[1]) {
                maxCorner[1] = sphere.gety() + sphere.getr();
            }
            if (sphere.getz() + sphere.getr() > maxCorner[2]) {
                maxCorner[2] = sphere.getz() + sphere.getr();
            }

            if (sphere.getx() - sphere.getr() < minCorner[0]) {
                minCorner[0] = sphere.getx() - sphere.getr();
            }
            if (sphere.gety() - sphere.getr() < minCorner[1]) {
                minCorner[1] = sphere.gety() - sphere.getr();
            }
            if (sphere.getz() - sphere.getr() < minCorner[2]) {
                minCorner[2] = sphere.getz() - sphere.getr();
            }
        }

        setCenter[0] /= spheres.length;
        setCenter[1] /= spheres.length;
        setCenter[2] /= spheres.length;
    }

    /*private float[] findComponentCenter(Set<Sphere> component) {
    float[] componentCenter = new float[]{0.0f ,0.0f, 0.0f};
    for (Sphere sphere : component) {
    componentCenter[0] += sphere.getx();
    componentCenter[1] += sphere.gety();
    componentCenter[2] += sphere.getz();
    }
    
    componentCenter[0]/=componentCenter.length;
    componentCenter[1]/=componentCenter.length;
    componentCenter[2]/=componentCenter.length;
    
    return componentCenter;
    }*/
    private void findOutmostSphere() {
        float distsqr, newdist;
        Sphere center = new Sphere(setCenter[0], setCenter[1], setCenter[2], 0);

        if (spheres != null && spheres.length > 0 && spheres[0] != null) {
            distsqr = 0.0f;
            outmostSphere = null;
        } else {
            return;
        }

        for (Sphere sphere : spheres) {
            if (freeEdgesSpheres.contains(sphere)) {
                continue;
            }
            newdist = sphere.getCenterSquaredDistance(center);
            if (newdist > distsqr) {
                distsqr = newdist;
                outmostSphere = sphere;
            }
        }
    }

    //blbe reseni s componentCenter v parametru - pozustatek stareho kodu
    private Sphere findComponentOutmostSphere(Set<Sphere> component, float[] componentCenter) {
        float distsqr, newdist;
        Sphere center = new Sphere(componentCenter[0], componentCenter[1],
                componentCenter[2], 0);
        Sphere componentOutmostSphere;

        if (!component.isEmpty()) {
            Sphere s = component.iterator().next();
            distsqr = s.getCenterDistance(center) + s.getr();
            //distsqr = s.getz()+s.getr();
            if (!freeEdgesSpheres.contains(s)) {
                componentOutmostSphere = s;
            } else {
                componentOutmostSphere = null;
            }
        } else {
            return null;
        }

        for (Sphere sphere : component) {
            if (freeEdgesSpheres.contains(sphere)) {
                continue;
            }
            newdist = sphere.getCenterDistance(center) + sphere.getr();
            //newdist = sphere.getz()+sphere.getr();
            if (componentOutmostSphere == null || newdist > distsqr) {
                distsqr = newdist;
                componentOutmostSphere = sphere;
            }
        }

        return componentOutmostSphere;
    }

    //najde startovni hranu a trojuhelnik
    //TODO: zmenit!
    private void startSurface() {
        if (spheres == null || spheres.length < 3) {
            return;
        }

        //najde kouli, u ktere usecka mezi sondou a outmostsphere
        //bude svirat nejmensi uhel se smerem od stredu spheresetu

        Sphere secondSphere = null;
        float[] outVector =
                outmostSphere.getVectorFrom(setCenter[0], setCenter[1],
                setCenter[2]);

        float length = SurfaceLibrary.uncheckedNormalizeModify(outVector);

        float bestDotProduct = -2.0f;

        for (Sphere sphere : spheres) {

            float sqrDist = sphere.getCenterSquaredDistance(outmostSphere);
            float sqrMaxDist =
                    probe.getd() + sphere.getr() + outmostSphere.getr();
            sqrMaxDist *= sqrMaxDist;

            if (sphere != outmostSphere && sqrDist <= sqrMaxDist) {
                //vzdalenost stredu sondy od usecky mezi koulemi
                // - polomer torusu
                float r;

                float r1sqr = sphere.getr() + probe.getr();
                r1sqr *= r1sqr;
                float r2sqr = outmostSphere.getr() + probe.getr();
                r2sqr *= r2sqr;

                if (sqrDist == sqrMaxDist) {
                    r = 0.0f;
                } else {
                    //z pythagorovy vety
                    float q = -r1sqr + r2sqr + sqrDist;
                    q *= q;
                    r = (float) Math.sqrt(r2sqr - q / (4 * sqrDist));
                }

                //vektor mezi koulemi
                float[] spheresVector = sphere.getVectorFrom(outmostSphere);
                float distance = SurfaceLibrary.uncheckedNormalizeModify(spheresVector);

                //spheresVector + planeD - rovina kolma na vektor mezi koulemi,
                //sonda lezi na ni, planePoint - rovina nim prochazi
                float planePoint[];
                float planeD;

                float pointShift = (float) Math.sqrt(r2sqr - r * r);
                planePoint = SurfaceLibrary.uncheckedShift(outmostSphere.getx(),
                        outmostSphere.gety(), outmostSphere.getz(),
                        spheresVector, pointShift);

                planeD = SurfaceLibrary.uncheckedGetPlaneD(
                        spheresVector, planePoint);

                //zjisti promitnuty vektor ze stredu spheresetu - nejvhodnejsi
                //pro umisteni sondy
                float[] projCenter;
                projCenter = SurfaceLibrary.uncheckedShift(setCenter[0],
                        setCenter[1], setCenter[2], spheresVector, -planeD
                        + SurfaceLibrary.uncheckedGetPlaneD(
                        setCenter, spheresVector));

                float projVector[] =
                        SurfaceLibrary.uncheckedGetVector(projCenter, planePoint);
                float projLength =
                        SurfaceLibrary.uncheckedNormalizeModify(projVector);

                float[] probeCenter = SurfaceLibrary.uncheckedShift(planePoint[0],
                        planePoint[1], planePoint[2], projVector, r);

                float dotProduct;

                /*
                if (projLength == 0.0f) {
                
                }*/

                float[] finalVector =
                        SurfaceLibrary.uncheckedGetVector(
                        outmostSphere, probeCenter);
                SurfaceLibrary.uncheckedNormalizeModify(finalVector);

                dotProduct = outVector[0] * finalVector[0]
                        + outVector[1] * finalVector[1] + outVector[2] * finalVector[2];
                if (dotProduct > bestDotProduct) {
                    bestDotProduct = dotProduct;
                    secondSphere = sphere;

                    debugSphere = new Sphere(
                            probeCenter[0],
                            probeCenter[1],
                            probeCenter[2],
                            probe.getr());

                    probe = new Sphere(
                            probeCenter[0],
                            probeCenter[1],
                            probeCenter[2],
                            probe.getr());
                }
            }
        }

        if (secondSphere == null) {
            return;
        }

        SphereEdge startEdge = new SphereEdge(outmostSphere, secondSphere);

        ClosestSphereResult result = findClosestSphere(startEdge, probe, null);
        Sphere third = result.closest;
        //debugSphere = result.probe;
        probe = result.probe;
        //debugSphere = third;

        SphereEdge b = new SphereEdge(secondSphere, third);
        SphereEdge c = new SphereEdge(third, outmostSphere);

        startTriangle = new SphereTriangle(startEdge, b, c, result.probe);

        //debugSphere = findClosestSphere(c, probe, secondSphere).probe;
        //debugSphere = findClosestSphere(b, probe, outmostSphere).probe;
        //debugSphere = findClosestSphere(startEdge, probe, third).probe;
    }

    //zaverecne doladeni povrchu - odstraneni trojuhelniku s dirou, dira bude vytvorena degenerovanymi hranami
    //TODO: i trojuhelniky nejen se stejnymi vrcholy?
    private void refineSurface() {
        Set<Integer> trianglesToRemove = new HashSet<Integer>();

        int it1 = 0;
        float checkDist = probe.getd() * probe.getd();
        for (SphereTriangle t1 : sphereTriangles) {
            int it2 = 0;
            for (SphereTriangle t2 : sphereTriangles) {
                if (it2 == it1) {
                    break;
                }
//                //zjisti, zda nahradit trojuhelnik pouze jeho hranami
//                boolean cut = t1.same2Vertices(t2) &&
//                        t1.probe.getCenterSquaredDistance(t2.probe)<checkDist && !t1.equals(t2);
//                boolean sameV = t1.sameVertices(t2);
//                if (!sameV && t1.isNeighbor(t2)) {
//                    //zjisti, zda stred protnuti sond je za obema trojuhelniky
//                    //TODO: staci? atomy ruznych velikosti?
//                    float[] midPos =
//                            SurfaceLibrary.uncheckedAddVectors(t1.probe.getPositionArray(), t2.probe.getPositionArray());
//                    midPos = SurfaceLibrary.uncheckedScaleVector(midPos, 0.5f);
//
//                    cut = (SurfaceLibrary.uncheckedDotProduct(midPos, t1.normal) + t1.planeD)<0;
//                    cut = cut && ((SurfaceLibrary.uncheckedDotProduct(midPos, t2.normal) + t2.planeD)<0);
//                } else if (!sameV) {
//                    cut = false;
//                }
                boolean cut = t1.sameVertices(t2)
                        && t1.probe.getCenterSquaredDistance(t2.probe) < checkDist && !t1.equals(t2);
                //if (t1.sameVertices(t2) && t1.probe.getCenterSquaredDistance(t2.probe)<checkDist && !t1.equals(t2)) {
                //nahradi trojuhelniky hranami
                if (cut) {
                    for (SphereEdge e1 : t1.edges) {
                        for (SphereEdge e2 : t2.edges) {
                            if (e1.sameEnds(e2)) {
                                SphereTriangle other1 = e1.otherTriangle(t1);
                                e1.replaceTriangle(t1, e2.otherTriangle(t2));
                                e2.replaceTriangle(t2, other1);
                                if (e1.hasTriangle(t2)) {
                                    e1.setFree(true);
                                }
                                if (e2.hasTriangle(t1)) {
                                    e2.setFree(true);
                                }
                            }
                        }
                    }
                    trianglesToRemove.add(it1);
                    trianglesToRemove.add(it2);
                }
                ++it2;
            }
            ++it1;
        }

        //uklidi odstranene
        LinkedList<SphereTriangle> newTriangleList = new LinkedList<SphereTriangle>();
        LinkedList<SphereEdge> newEdgeList = new LinkedList<SphereEdge>();
        int it = 0;
        for (SphereTriangle t : sphereTriangles) {
            if (!trianglesToRemove.contains(it)) {
                newTriangleList.add(t);
            }
            ++it;
        }
        sphereTriangles = newTriangleList;

        //vyresi hrany
        for (SphereEdge e : sphereEdges) {
            if (e.isFree()) {
                //TODO: do setu? zrejme zbytecne
                if (!freeEdges.contains(e)) {
                    freeEdges.add(e);
                }
            } else {
                newEdgeList.add(e);
            }
        }
        sphereEdges = newEdgeList;
    }

    //POZOR! pri selhani odebere atom z komponenty
    private SphereTriangle findStartTriangle(Set<Sphere> component) {
        if (component == null || component.size() < 3) {
            return null;
        }

        //najde kouli, u ktere usecka mezi sondou a outmostsphere
        //bude svirat nejmensi uhel se smerem od stredu spheresetu

        //findSetCenter();
        float[] componentCenter = setCenter;//findComponentCenter(component);
        Sphere componentOutmostSphere =
                findComponentOutmostSphere(component, componentCenter);

        Sphere secondSphere = null;
        float[] outVector =
                componentOutmostSphere.getVectorFrom(componentCenter[0], componentCenter[1],
                componentCenter[2]);

        float length = SurfaceLibrary.uncheckedNormalizeModify(outVector);

        float bestDotProduct = -2.0f;

        for (Sphere sphere : neighbors.get(componentOutmostSphere)) {

            float sqrDist = sphere.getCenterSquaredDistance(componentOutmostSphere);
            float sqrMaxDist =
                    probe.getd() + sphere.getr() + componentOutmostSphere.getr();
            sqrMaxDist *= sqrMaxDist;

            if (sphere != componentOutmostSphere) {// && sqrDist <= sqrMaxDist) {
                //vzdalenost stredu sondy od usecky mezi koulemi
                // - polomer torusu
                float r;

                float r1sqr = sphere.getr() + probe.getr();
                r1sqr *= r1sqr;
                float r2sqr = componentOutmostSphere.getr() + probe.getr();
                r2sqr *= r2sqr;

                if (sqrDist == sqrMaxDist) {
                    r = 0.0f;
                } else {
                    //z pythagorovy vety
                    float q = -r1sqr + r2sqr + sqrDist;
                    q *= q;
                    r = (float) Math.sqrt(r2sqr - q / (4 * sqrDist));
                }

                //vektor mezi koulemi
                float[] spheresVector = sphere.getVectorFrom(componentOutmostSphere);
                float distance = SurfaceLibrary.uncheckedNormalizeModify(spheresVector);

                //spheresVector + planeD - rovina kolma na vektor mezi koulemi,
                //sonda lezi na ni, planePoint - rovina nim prochazi
                float planePoint[];
                float planeD;

                float pointShift = (float) Math.sqrt(r2sqr - r * r);
                planePoint = SurfaceLibrary.uncheckedShift(componentOutmostSphere.getx(),
                        componentOutmostSphere.gety(), componentOutmostSphere.getz(),
                        spheresVector, pointShift);

                planeD = SurfaceLibrary.uncheckedGetPlaneD(
                        spheresVector, planePoint);

                //zjisti promitnuty vektor ze stredu spheresetu - nejvhodnejsi
                //pro umisteni sondy
                float[] projCenter;
                projCenter = SurfaceLibrary.uncheckedShift(componentCenter[0],
                        componentCenter[1], componentCenter[2], spheresVector, -planeD
                        + SurfaceLibrary.uncheckedGetPlaneD(
                        componentCenter, spheresVector));

                float projVector[] =
                        SurfaceLibrary.uncheckedGetVector(projCenter, planePoint);
                float projLength =
                        SurfaceLibrary.uncheckedNormalizeModify(projVector);

                float[] probeCenter = SurfaceLibrary.uncheckedShift(planePoint[0],
                        planePoint[1], planePoint[2], projVector, r);

                float dotProduct;

                /*
                if (projLength == 0.0f) {
                
                }*/

                float[] finalVector =
                        SurfaceLibrary.uncheckedGetVector(
                        componentOutmostSphere, probeCenter);
                SurfaceLibrary.uncheckedNormalizeModify(finalVector);

                dotProduct = outVector[0] * finalVector[0]
                        + outVector[1] * finalVector[1] + outVector[2] * finalVector[2];
                if (dotProduct > bestDotProduct) {
                    bestDotProduct = dotProduct;
                    secondSphere = sphere;

                    debugSphere = new Sphere(
                            probeCenter[0],
                            probeCenter[1],
                            probeCenter[2],
                            probe.getr());

                    probe = new Sphere(
                            probeCenter[0],
                            probeCenter[1],
                            probeCenter[2],
                            probe.getr());
                }
            }
        }

        if (secondSphere == null) {
            return null;
        }

        SphereEdge startEdge = new SphereEdge(componentOutmostSphere, secondSphere);

        ClosestSphereResult result = findClosestSphere(startEdge, probe, null);
        Sphere third = result.closest;
        if (third == null) {
            component.remove(componentOutmostSphere);
            return null;
        }
        //debugSphere = result.probe;
        probe = result.probe;
        //debugSphere = third;

        SphereEdge b = new SphereEdge(secondSphere, third);
        SphereEdge c = new SphereEdge(third, componentOutmostSphere);

        //startTriangle = new SphereTriangle(startEdge, b, c, result.probe);
        return new SphereTriangle(startEdge, b, c, result.probe);
    }

    //spocita vsechny SphereTriangles, SphereEdges, startovni trojuhelnik musi
    //uz byt spocitan
    //TODO: pripady, kdy hrana muze byt v povrchu vicekrat?
    //TODO: duplikace?
    //TODO: co kdyz start neni trojuhelnik?
    private void addSurfaceFromStartTriangle(SphereTriangle start) {
        if (start == null) {
            return;
        }

        //struktury pro trojuhelniky cekajici na zpracovani a zpracovane hrany
        LinkedList<SphereTriangle> pendingTriangles =
                new LinkedList<SphereTriangle>();

        pendingTriangles.add(start);

        //Set<SphereEdge> processedEdges = new HashSet<SphereEdge>();
        LinkedList<SphereEdge> processedEdges = new LinkedList<SphereEdge>();

        //vytvori seznamy pro lepsi pristup k trojuhelnikum a hranam
        /*sphereTriangles = new LinkedList<SphereTriangle>();
        sphereEdges = new LinkedList<SphereEdge>();*/

        int depth = spheres.length * spheres.length;
        //depth=1500;

        //zpracovava povrch
        while (!pendingTriangles.isEmpty() && (depth > 0)) {
            depth--;
            SphereTriangle processedT = pendingTriangles.removeFirst();
            triangleMap.get(processedT.vertices[0]).add(processedT);
            triangleMap.get(processedT.vertices[1]).add(processedT);
            triangleMap.get(processedT.vertices[2]).add(processedT);

            sphereTriangles.add(processedT);

            for (int i = 0; i < 3; i++) {
                SphereEdge processedEdge = processedT.edges[i];
                processedEdge.addTriangle(processedT);
                //otestuje, zda hrana uz byla zpracovana, resi "stejne" hrany
                //s ruznymi trojuhelniky
                int index = processedEdges.indexOf(processedEdge);
                boolean process = true;
                if (index > -1) {
                    SphereEdge e = processedEdges.get(index);
//                    if (e.hasTriangle(start)) {
//                        //process=false;
////                        processedT.edges[i]=e;
//                    }
                    process = false;
                    processedT.edges[i] = e;
                    processedEdge = e;
                    processedEdge.addTriangle(processedT);
                }
                //if (!processedEdges.contains(processedEdge)) {
                if (process) {
                    ClosestSphereResult result;
                    result = findClosestSphere(processedEdge, processedT.probe,
                            processedT.vertices[(i + 2) % 3]);
                    processedEdge.setDegenerated(result.isDegenerated);

                    //2 pripady - skoro vzdy trojuhelnik, obcas viceuhelnik
                    if (result.isTriangle && result.closest != null) {

                        SphereEdge a = new SphereEdge(processedEdge.ends[1],
                                result.closest);
                        SphereEdge b = new SphereEdge(result.closest,
                                processedEdge.ends[0]);

                        a = handleDuplEdge(a, processedEdges, null);
                        b = handleDuplEdge(b, processedEdges, null);

                        SphereTriangle newTriangle = new SphereTriangle(
                                processedEdge, a, b, result.probe);

                        newTriangle = handleDuplTriangle(
                                newTriangle, pendingTriangles);

                        a.addTriangle(newTriangle);
                        b.addTriangle(newTriangle);

                        //processedEdge.addTriangle(processedT);
                        processedEdge.addTriangle(newTriangle);

                        if (!surfaceSpheres.contains(result.closest)) {
                            surfaceSpheres.add(result.closest);
                            spheresToCheck.add(result.closest);
                            spheresToCheckFreeEdges.add(result.closest);
                        }
                    } else if (result.closest != null) {
                        SphereTriangle t = handleTriangleFan(result, processedEdge,
                                pendingTriangles, processedEdges);
                        //processedEdge.addTriangle(processedT);
                        processedEdge.addTriangle(t);

                        for (Sphere s : surfaceSpheres) {
                            if (!surfaceSpheres.contains(s)) {
                                surfaceSpheres.add(s);
                                spheresToCheck.add(s);
                                spheresToCheckFreeEdges.add(s);
                            }
                        }
                    }

                    processedEdges.add(processedEdge);
                    sphereEdges.add(processedEdge);
                }
            }
        }
    }

    //vybere trojuhelnik z pendingtraignles, popr. spheretriangles
    private SphereTriangle handleDuplTriangle(SphereTriangle newTriangle,
            List<SphereTriangle> pendingTriangles) {
        //zamezeni duplikatum
        //TODO: ok?
        int ind = pendingTriangles.indexOf(newTriangle);
        if (ind != -1) {
            newTriangle = pendingTriangles.get(ind);
        } else {
            ind = sphereTriangles.indexOf(newTriangle);
            if (ind != -1) {
                newTriangle = sphereTriangles.get(ind);
            } else {
                pendingTriangles.add(newTriangle);
            }
        }
        return newTriangle;
    }

    //vysledek nalezeni dalsiho trojuhelnika - nejblizsi koule a
    //sonda v trojuhelniku, zda je puvodni hrana degenerovana
    protected class ClosestSphereResult {

        public Sphere closest;
        public Sphere probe;
        public boolean isDegenerated;
        //2 atributy pro pripady, kdy vysledkem neni trojuhelnik
        public boolean isTriangle;
        public List<Sphere> allResults = null;

        public ClosestSphereResult(Sphere closest, Sphere probe,
                boolean isDegenerated, boolean isTriangle) {
            this.closest = closest;
            this.probe = probe;
            this.isDegenerated = isDegenerated;
            this.isTriangle = isTriangle;
        }

        public void setAllResults(List<Sphere> allResults) {
            this.allResults = allResults;
        }
    }

    //najde nejblizsi kouli pro edge a sondu probeSphere
    //zadat ignorovanou kouli (pro trojuhelnik) - pro orientaci
    //TODO: oboustranny trojuhelnik, osamocene hrany
    private ClosestSphereResult findClosestSphere(SphereEdge edge, Sphere probeSphere, Sphere thirdSphere) {

        float[] edgeVector = edge.ends[1].getVectorFrom(edge.ends[0]);
        //jine artefakty... spatne se meni orientace?
        //float[] edgeVector = edge.ends[0].getVectorFrom(edge.ends[1]);

        //najde stred rotace sondy, abc - trojuhelnik tvoreny edge a sondou

        //pozor - normalizuje edgevektor
        float a = SurfaceLibrary.uncheckedNormalizeModify(edgeVector);
        float b = edge.ends[1].getr() + probeSphere.getr();
        float c = edge.ends[0].getr() + probeSphere.getr();

        float beta = SurfaceLibrary.getAlphaFromTriangle(b, a, c);

        //vyska trojuhelnika - polomer rotace sondy
        float probeRotRadius = c * (float) Math.sin(beta);

        //vzdalenost roviny rotace sondy od prvni koule hrany
        float a1 = (float) Math.sqrt(
                (double) (c * c - probeRotRadius * probeRotRadius));

        //sonda je pred pocatkem
        if (beta > ((float) Math.PI / 2)) {
            a1 = -a1;
        }

        //stred rotace sondy
        float[] probeRotCenter = SurfaceLibrary.uncheckedShift(
                edge.ends[0].getPositionArray(), edgeVector, a1);
        //edge.ends[1].getPositionArray(), edgeVector, a1);

        //rovina rotace
        float rotPlaneD =
                SurfaceLibrary.uncheckedGetPlaneD(edgeVector, probeRotCenter);

        //jednotkovy vektor od stredu rotace k sonde
        float[] probeVector = SurfaceLibrary.uncheckedGetVector(
                probeRotCenter, probeSphere);
        SurfaceLibrary.uncheckedNormalizeModify(probeVector);

        //2. vektor baze pro umisteni sondy
        float[] upVector =
                SurfaceLibrary.uncheckedCrossProduct(probeVector, edgeVector);
        SurfaceLibrary.uncheckedNormalizeModify(upVector);

        //je treba otacet uhel pro porovnani kvuli orientaci?
        boolean invert = false;

        if (thirdSphere != null) {
            //otoci podle roviny trojuhelnika edge - thirdSphere
            float testD1 = SurfaceLibrary.uncheckedGetPlaneD(upVector,
                    probeRotCenter);
            float testD2 = SurfaceLibrary.uncheckedGetPlaneD(upVector,
                    thirdSphere.getPositionArray());

            if (testD1 > testD2) {
                invert = true;
            }
        }

        //konecny vysledek
        float finalAlpha = 3.0f * (float) Math.PI;
        //pro porovnani
        float finalDecideAlpha = 3.0f * (float) Math.PI;
        Sphere result = null;
        Sphere resultProbe = null;

        int verts = 0;
        float vDist = 0;
        //atomy ve stejne rovine
        List<Sphere> vertsOnPlane = new LinkedList<Sphere>();

        //for (Sphere sphere : spheres) {
        for (Sphere sphere : neighbors.get(edge.ends[0])) {
            if (sphere.equals(edge.ends[0]) || sphere.equals(edge.ends[1])) {//|| sphere ==
                //thirdSphere ) {
                continue;
            }

            //preskoc, pokud jsi v polygonu
            /*if (polygonMap.containsKey(sphere)) {
            if (polygonMap.get(sphere).contains(edge.ends[0]) &&
            polygonMap.get(sphere).contains(edge.ends[1]) &&
            polygonMap.get(sphere).contains(thirdSphere))
            continue;
            }*/

            //vzdalenost stredu kouli v doteku sondy a koule
            float contactDistance = sphere.getr() + probeSphere.getr();

            //rychle odmitnuti
            if (contactDistance + probeRotRadius
                    < SurfaceLibrary.uncheckedGetDistance(
                    probeRotCenter, sphere.getPositionArray())) {
                continue;
            }

            //orientovana vzdalenost koule od roviny rotace
            float spherePlaneODist = SurfaceLibrary.uncheckedGetPlaneD(
                    edgeVector, sphere.getPositionArray()) - rotPlaneD;

            //stred koule promitnuty na rovinu rotace
            float[] projectedSphereCenter = SurfaceLibrary.uncheckedShift(
                    sphere.getPositionArray(), edgeVector, spherePlaneODist);

            //vektor promitnuta koule - stred rotace
            float[] projCentVector = SurfaceLibrary.uncheckedGetVector(
                    probeRotCenter, projectedSphereCenter);

            //vzdalenost promitnute koule od stredu rotace + normalizace vektoru
            float projSphereDist = SurfaceLibrary.uncheckedNormalizeModify(
                    projCentVector);

            //rychle odmitnuti
            if (contactDistance < Math.abs(spherePlaneODist)) {
                continue;
            }

            //vzdalenost, v jake musi byt sonda od promitnute koule
            float rDelta = (float) Math.sqrt(contactDistance * contactDistance
                    - spherePlaneODist * spherePlaneODist);

            //sonda bude v pruseciku kruznic - 1. stred ve stredu rotace kolem
            //hrany, 2. stred v promituntem stredu koule, odpovidajici polomery

            //rychle odmitnuti
            //if (rDelta + probeRotRadius < projSphereDist) continue;
            if (!SurfaceLibrary.isTriangle(rDelta, probeRotRadius,
                    projSphereDist)) {
                continue;
            }

            //uhel s orientaci
            float alphaBase = (float) Math.acos(
                    SurfaceLibrary.uncheckedDotProductClamped(probeVector,
                    projCentVector));

            if (SurfaceLibrary.uncheckedDotProduct(projCentVector,
                    upVector) < 0.0f) {
                alphaBase = 2.0f * (float) Math.PI - alphaBase;
            }

            //uhel pro rozhodovani
            float decideAngleBase = alphaBase;
            if (invert) {
                decideAngleBase = 2.0f * (float) Math.PI - alphaBase;
            }

            //uhel odklonu od usecky stred rotace - promitnuty stred koule
            float alphaDelta = SurfaceLibrary.getAlphaFromTriangle(rDelta,
                    probeRotRadius, projSphereDist);

            //vybere spravne ze 2 reseni - problem s prechodem pres 0
            float alpha, decideAngle;
            if (SurfaceLibrary.angleOriDistRadians(
                    0.0f, decideAngleBase + alphaDelta)
                    < SurfaceLibrary.angleOriDistRadians(
                    0.0f, decideAngleBase - alphaDelta)) {
                //TODO: spravna vetev?

                alpha = alphaBase + (invert ? -alphaDelta : alphaDelta);
                decideAngle = //decideAngleBase + alphaDelta;
                        SurfaceLibrary.angleOriDistRadians(
                        decideAngleBase + alphaDelta, 0.0f);
            } else {
                alpha = alphaBase + (invert ? alphaDelta : -alphaDelta);
                decideAngle = //decideAngleBase - alphaDelta;
                        SurfaceLibrary.angleOriDistRadians(
                        0.0f, decideAngleBase - alphaDelta);
            }

            //TODO: spravne? nejspis ano
            //specialni pripad pro "oboustranny" trojuhelnik
            if (sphere.equals(thirdSphere)) {
                //decideAngle=alphaBase+(invert?alphaDelta:-alphaDelta);
                //alpha = alphaBase+(invert?alphaDelta:-alphaDelta);
                decideAngle = 2 * (float) Math.PI - 2 * alphaDelta;
                alpha = invert ? -decideAngle : decideAngle;
            }

            float dist = SurfaceLibrary.uncheckedSquaredLength(
                    SurfaceLibrary.uncheckedGetVector(sphere, probeRotCenter));

            //aktualizace vysledku
            /*if ((result == null) || (decideAngle < finalDecideAlpha)) {
            result = sphere;
            finalDecideAlpha = decideAngle;
            finalAlpha = alpha;
            }*/

            if ((result == null)) {
                result = sphere;
                finalDecideAlpha = decideAngle;
                finalAlpha = alpha;
                vDist = dist;
                verts = 1;
                vertsOnPlane.clear();
                vertsOnPlane.add(result);
            } //pokud lezi ve stejne rovine
            //else if (Math.abs(decideAngle - finalDecideAlpha)<angleTolerance) {
            else if (SurfaceLibrary.angleDistRadians(decideAngle, finalDecideAlpha) < angleTolerance) {
                verts++;
                if (dist > vDist) {
                    vDist = dist;
                    result = sphere;
                }
                vertsOnPlane.add(sphere);
            } else if (decideAngle < finalDecideAlpha) {
                result = sphere;
                finalDecideAlpha = decideAngle;
                finalAlpha = alpha;
                vDist = dist;
                verts = 1;
                vertsOnPlane.clear();
                vertsOnPlane.add(result);
            }
        }

        //TODO: orientace?
        float[] newProbeShift = SurfaceLibrary.uncheckedAddVectors(
                SurfaceLibrary.uncheckedScaleVector(probeVector,
                (float) Math.cos(finalAlpha)),
                SurfaceLibrary.uncheckedScaleVector(upVector,
                (float) Math.sin(finalAlpha)));

        float[] newProbeCenter = SurfaceLibrary.uncheckedShift(
                probeRotCenter, newProbeShift, probeRotRadius);

        resultProbe = new Sphere(newProbeCenter, probeSphere.getr());
        boolean degenerated = probeRotRadius < probeSphere.getr();

        ClosestSphereResult retResult = null;
        if (verts < 2) {
            retResult = new ClosestSphereResult(result, resultProbe, degenerated, true);
        } else {
            retResult = new ClosestSphereResult(result, resultProbe, degenerated, false);
            retResult.setAllResults(vertsOnPlane);
        }

        return retResult;
    }

    //zjisti, zda polygon uz neexistuje
    private boolean isPolygonAlreadyCreated(List<Sphere> resultVerts,
            SphereEdge edge) {
        Set<Sphere> verts = new HashSet<Sphere>();
        verts.addAll(resultVerts);
        verts.add(edge.ends[0]);
        verts.add(edge.ends[1]);

        //kontrola podle mnozin
        for (Sphere s : verts) {
            Set<Sphere> polySet = polygonMap.get(s);
            if (polySet == null) {
                return false;
            }

            if (!polySet.containsAll(verts)) {
                return false;
            }
        }

        return true;
    }

    //rozdeli closestSphereResult jiny nez trojuhelnik na trojuhelniky
    //vrati prislusny vnitrni trojuhelnik, pokud polygon uz existuje
    //cela zalezitost ma vsechny znaky nechutneho hacku, yay!
    //TODO: resit duplikaty
    private SphereTriangle handleTriangleFan(ClosestSphereResult result, SphereEdge edge,
            List<SphereTriangle> pendingTriangles, List<SphereEdge> processedEdges) {

        if (result.isTriangle) {
            return null;
        }
        if (isPolygonAlreadyCreated(result.allResults, edge)) {
            return polygonEdges.get(edge);
        }

        //mapa, ktera seradi vrcholy polygonu
        //TODO: vyresit orientaci, nemaji se uhly pocitat od stredu?
        Map<Float, Sphere> vertMap = new TreeMap<Float, Sphere>();

        //stred polygonu
        float[] center = new float[]{edge.ends[0].getx() + edge.ends[1].getx(),
            edge.ends[0].gety() + edge.ends[1].gety(),
            edge.ends[0].getz() + edge.ends[1].getz()};

        for (Sphere s : result.allResults) {
            center[0] += s.getx();
            center[1] += s.gety();
            center[2] += s.getz();
        }

        center[0] /= result.allResults.size() + 2;
        center[1] /= result.allResults.size() + 2;
        center[2] /= result.allResults.size() + 2;

        //vektor vuci kteremu budou pocitany uhly, podle kterych budou serazeny koule
        float[] baseVector = SurfaceLibrary.uncheckedNormalize(
                SurfaceLibrary.uncheckedGetVector(center, edge.ends[0]));

        vertMap.put(0.0f, edge.ends[0]);

        float[] secondVector = SurfaceLibrary.uncheckedNormalize(
                SurfaceLibrary.uncheckedGetVector(center, edge.ends[1]));

        float[] normal = SurfaceLibrary.uncheckedNormalize(
                SurfaceLibrary.uncheckedCrossProduct(baseVector, secondVector));
        float[] sideVector = SurfaceLibrary.uncheckedNormalize(
                SurfaceLibrary.uncheckedCrossProduct(baseVector, normal));

        float angle = (float) Math.acos(
                SurfaceLibrary.uncheckedDotProductClamped(baseVector, secondVector));
        //uhel pro urceni orientace z dot product
        float oriAngleCos =
                SurfaceLibrary.uncheckedDotProduct(sideVector, secondVector);

        if (oriAngleCos < 0.0f) {
            angle = (float) (2.0 * Math.PI - angle);
        }
        vertMap.put(angle, edge.ends[1]);

        //sestaveni mapy
        for (Sphere s : result.allResults) {

            float[] v = SurfaceLibrary.uncheckedNormalize(
                    SurfaceLibrary.uncheckedGetVector(center, s));

            angle = (float) Math.acos(
                    SurfaceLibrary.uncheckedDotProductClamped(baseVector, v));
            oriAngleCos = SurfaceLibrary.uncheckedDotProduct(sideVector, v);

            if (oriAngleCos < 0.0f) {
                angle = (float) (2.0 * Math.PI - angle);
            }

            vertMap.put(angle, s);
        }

        //generovani hran a trojuhelniku z mapy
        //do processedEdges by se mely dostat vsechny vnitrni hrany
        Sphere old = null;
        Sphere first = null;
        SphereEdge oldEdge = null;
        SphereTriangle oldTriangle = null;
        Collection<Sphere> verts = vertMap.values();
        int index = 0;
        for (Sphere s : verts) {
            if (index == 0) {
                first = s;
            } else if (index == 1) {
                oldEdge =
                        handleDuplEdge(new SphereEdge(first, s), processedEdges, edge);
            } else {
                SphereEdge e =
                        handleDuplEdge(new SphereEdge(first, s), processedEdges, edge);
                SphereEdge side =
                        handleDuplEdge(new SphereEdge(s, old), processedEdges, edge);
                SphereTriangle t = new SphereTriangle(e, side, oldEdge, result.probe);
                t = handleDuplTriangle(t, pendingTriangles);

                if (oldEdge.equals(edge) || side.equals(edge) || e.equals(edge)) {
                    edge.addTriangle(t);
                }

                polygonEdges.put(side, t);
                if (index == verts.size() - 1) {
                    polygonEdges.put(e, t);
                }

                if (index > 2) {
                    oldEdge.addTriangle(t);
                    oldEdge.addTriangle(oldTriangle);
                    processedEdges.add(oldEdge);
                    sphereEdges.add(oldEdge);
                } else {
                    polygonEdges.put(oldEdge, t);
                }

                oldEdge = e;
                oldTriangle = t;
            }
            old = s;
            index++;
        }

        //upravi mapu polygonu
        for (Sphere s : vertMap.values()) {
            if (polygonMap.containsKey(s)) {
                polygonMap.get(s).addAll(verts);
            } else {
                //musi byt hluboka kopie
                Set<Sphere> sset = new HashSet<Sphere>();
                sset.addAll(verts);
                polygonMap.put(s, sset);
            }
        }

        return null;
    }

    //zamezi duplikaci hrany - vybira z listu + zadane hrany
    private SphereEdge handleDuplEdge(
            SphereEdge edge, List<SphereEdge> processedEdges, SphereEdge processedEdge) {
        SphereEdge e = edge;
        int index = processedEdges.indexOf(edge);
        if (index > -1) {
            e = processedEdges.get(index);
        }
        if (edge.equals(processedEdge)) {
            e = processedEdge;
        }
        return e;
    }

    //zahodi jiz nepotrebne pomocne informace
    public void nullAnalyticalBuildInfo() {
        components = null;
        polygonMap = null;
        neighbors = null;
        freeEdgesSpheres = null;
        polygonEdges = null;
    }
}
