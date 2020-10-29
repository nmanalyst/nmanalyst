package cz.caver.controller.algorithm.surface;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
//import javax.media.opengl.GL2;

/**
 * Class generating the toroidal plate.
 */
public class ToroidalTrianglePatch extends AbstractTrianglePatch {

    private boolean degenerated;
    private Set<List<Integer>> sideBorders;
    private Set<List<Integer>> sphereBorders;

    //vygeneruje podle hrany, cutPlanes - dalsi roviny, za ktere plat nesmi
    public void generateEdgePatch(SphereEdge e, Sphere probe, float resolution, List<float[]> cutPlanes) {
        float[] edgeVector = e.ends[1].getVectorFrom(e.ends[0]);
        float edgeLength = SurfaceLibrary.uncheckedNormalizeModify(edgeVector);
        float[] edgeStart = e.ends[0].getPositionArray();
        
        definingSpheres = e.ends;

        //dalsi hrany trojuhelnika edge - sonda
        float a_probe = e.ends[1].getr() + probe.getr();
        float b_probe = e.ends[0].getr() + probe.getr();

        float alpha = SurfaceLibrary.getAlphaFromTriangle(a_probe, b_probe, edgeLength);
        //vzdalenost sondy od hrany
        float probe_dist = (float) (Math.sin(alpha)) * b_probe;
        //vzdalenost zacatek - promitnuti sondy na hranu
        float end0_to_probe = (float) Math.sqrt(
                b_probe * b_probe - probe_dist * probe_dist);
        //sonda je pred pocatkem
        if (alpha > ((float) Math.PI / 2)) {
            end0_to_probe = -end0_to_probe;
        }

        //stred rotace sondy
        float[] probeRotCenter = SurfaceLibrary.uncheckedShift(
                e.ends[0].getPositionArray(), edgeVector, end0_to_probe);

        //zda je hrana degenerovana + vzdalenost vrcholu vyslednych kuzelu
        degenerated = probe_dist < probe.getr();
        float deg1 = 0.0f;
        float deg2 = 0.0f;
        if (degenerated) {
            float delta = (float) Math.sqrt(
                    probe.getr() * probe.getr() - probe_dist * probe_dist);
            deg1 = end0_to_probe - delta;
            deg2 = end0_to_probe + delta;
        }

        //pocet kroku na usecce
        float arcAngle = SurfaceLibrary.getAlphaFromTriangle(edgeLength, a_probe, b_probe);
        float realEdgeLength = probe.getr() * arcAngle;
        int steps = (int) Math.ceil(realEdgeLength / resolution);
        float step = edgeLength / steps;

        //osetreni pro nevhodne velky krok u degenerovanych hran
        if (step >= deg1) {
            degenerated = false;
        }

        //TODO: vhodnejsi zrejme arraylist nebo pole
        verts = new ArrayList<Float>();
        indices = new ArrayList<Integer>();
        normals = new ArrayList<Float>();
        coloringInfo = new ArrayList<Float>();

        //zvoli nejaky linearne nezavisly vektor
        //vyrobi z nej vektor baze pro rotaci, druhy vektorovym soucinem
        float temp[] = {1, 0, 0};
        if (Math.abs(edgeVector[0]) > Math.abs(edgeVector[1])) {
            temp[0] = 0;
            temp[1] = 1;
        }
        float tempD = SurfaceLibrary.uncheckedGetPlaneD(edgeVector, temp);
        temp = SurfaceLibrary.uncheckedShift(temp, edgeVector, tempD);
        float base0[] = SurfaceLibrary.uncheckedNormalize(temp);
        float base1[] = SurfaceLibrary.uncheckedCrossProduct(base0, edgeVector);
        SurfaceLibrary.uncheckedNormalizeModify(base1);

        //zjisti hranice pro hranu, ktera neni volna
        boolean free = (e.triangles[1] == null);
        float startAngle = 0.0f, endAngle = 2 * (float) Math.PI;

        if (!free) {
//            //zda hrana je mezi "tim samym" trojuhelnikem
//            Set<Sphere> triSpheres = new HashSet<Sphere>();
//            triSpheres.addAll(Arrays.asList(e.triangles[0].vertices));
//            triSpheres.addAll(Arrays.asList(e.triangles[1].vertices));
//            boolean twoSidedTriangle = triSpheres.size()==3;

            float[] t0Vector =
                    SurfaceLibrary.uncheckedGetVector(probeRotCenter,
                    e.triangles[0].probe);
            SurfaceLibrary.uncheckedNormalizeModify(t0Vector);
            float[] t1Vector =
                    SurfaceLibrary.uncheckedGetVector(probeRotCenter,
                    e.triangles[1].probe);
            SurfaceLibrary.uncheckedNormalizeModify(t1Vector);
            float t0b0dot = SurfaceLibrary.uncheckedDotProduct(base0, t0Vector);
            float t1b0dot = SurfaceLibrary.uncheckedDotProduct(base0, t1Vector);
            float t0b1dot = SurfaceLibrary.uncheckedDotProduct(base1, t0Vector);
            float t1b1dot = SurfaceLibrary.uncheckedDotProduct(base1, t1Vector);

            startAngle = (float) Math.acos(t0b0dot);
            if (t0b1dot < 0) {
                startAngle = 2.0f * (float) Math.PI - startAngle;
            }

            endAngle = (float) Math.acos(t1b0dot);
            if (t1b1dot < 0) {
                endAngle = 2.0f * (float) Math.PI - endAngle;
            }

            //zjisti orientaci hrany - porovna orientovanou vzdalenost uhlu mezi sondami a mezi tretimi atomy trojuhelnika
            float rotplaneD = SurfaceLibrary.uncheckedGetPlaneD(edgeVector, probeRotCenter);
            //zda je to oboustranny trojuhelnik
            boolean twoSidedTriangle = false;
            float[] testAngles = new float[2];
            Sphere oldThird = null;
            for (int i = 0; i < 2; i++) {
                Sphere third = null;
                for (Sphere s : e.triangles[i].vertices) {
                    if (!s.equals(e.ends[0]) && !s.equals(e.ends[1])) {
                        third = s;
                        break;
                    }
                }
                if (i == 1 && oldThird.equals(third)) {
                    twoSidedTriangle = true;
                }
                oldThird = third;
                float[] tPos = third.getPositionArray();
                float thirdD = SurfaceLibrary.uncheckedGetPlaneD(edgeVector, third.getPositionArray());
                tPos = SurfaceLibrary.uncheckedShift(tPos, edgeVector, thirdD - rotplaneD);

                float[] tsVector = SurfaceLibrary.uncheckedGetVector(probeRotCenter, tPos);
                SurfaceLibrary.uncheckedNormalizeModify(tsVector);
                //if (SurfaceLibrary.uncheckedDotProduct(crossVector, t0Vector)<0)
                //SurfaceLibrary.uncheckedNegateModify(crossVector);
                float cb0dot = SurfaceLibrary.uncheckedDotProduct(base0, tsVector);
                float cb1dot = SurfaceLibrary.uncheckedDotProduct(base1, tsVector);
                testAngles[i] = (float) Math.acos(cb0dot);
                if (cb1dot < 0) {
                    testAngles[i] = 2.0f * (float) Math.PI - testAngles[i];
                }
            }
            float oriRange = SurfaceLibrary.angleOriDistRadians(startAngle, endAngle);
            boolean flip = SurfaceLibrary.angleOriDistRadians(testAngles[0], testAngles[1])
                    < oriRange;
            //jiny test kvuli stejnym uhlum testAngles a numericke nestabilite
            if (twoSidedTriangle) {
                flip = SurfaceLibrary.angleOriDistRadians(startAngle, testAngles[0]) < oriRange;
            }

            if (flip) {
                float t = startAngle;
                startAngle = endAngle;
                endAngle = t;
            }

        }

        float angleStep = 0;
        int angleSteps = 0;
        //TODO: degenerated a free
        //segment pro degenerovanou hranu - pro urceni, kdy pridat body hranice
        int degSegment = 0;
        //urcuje, od ktereho segmentu degenerovane hrany
        //zacina normalni indexovani
        int nexti = -1;
        //index druheho vrcholu v degenerovane hrane
        int cone2index = 0;

        borders = new HashSet<List<Integer>>();
        sideBorders = new HashSet<List<Integer>>();
        sphereBorders = new HashSet<List<Integer>>();

        List<Integer> border = null;
        List<Integer> sideBorder1 = new LinkedList<Integer>();
        List<Integer> sideBorder2 = new LinkedList<Integer>();

        //pro promitnuti vrcholu degenerovane hrany
        Sphere degenerSphere = null;
        List<float[]> degenerPlanes = new LinkedList<float[]>();
        if (degenerated && e.fullTriangles()) {
            float[] p1 = e.triangles[0].probe.getPositionArray();
            float[] p2 = e.triangles[1].probe.getPositionArray();
            float[] dsCenter = SurfaceLibrary.uncheckedLerp(p1, p2, 0.5f);
            float probeiDist = SurfaceLibrary.uncheckedGetDistance(p1, p2) / 2;
            float dr = (float) Math.sqrt(probe.getr() * probe.getr() - probeiDist * probeiDist);
            degenerSphere = new Sphere(dsCenter, dr);

            degenerPlanes = cutPlanes;
        }

        for (int i = 0; i <= steps; i++) {
            //vzdalenost kruznice od zacatku hrany
            float sliceDist = i * step;
            //if (degenerated && sliceDist>deg1 && sliceDist<deg2)continue;
            float[] point = null;
            float[] normal = null;
            
            float d1 = (float)i / steps;
            float d2 = 1f - d1;

            //je treba v mezikroku promitnout na sondu

            int newArcIndex = verts.size() / 3;
            int oldArcIndex = newArcIndex - angleSteps - 1;

            //osetri degenerovanou cast hrany
            if (degenerated && sliceDist > deg1 && degSegment < 2) {
                //pro osetreni normal volnych hran
                int freeNormalType = 0;
                if (degSegment == 0) {
                    degSegment++;
                    point = SurfaceLibrary.uncheckedShift(
                            edgeStart, edgeVector, deg1);

                    //indexy pro kuzel
                    if (!free) {
                        for (int a = 0; a < angleSteps; a++) {
                            indices.add(oldArcIndex + a);
                            indices.add(newArcIndex);
                            indices.add(oldArcIndex + a + 1);
                        }
                    } else {
                        for (int a = 0; a < angleSteps; a++) {

                            indices.add(oldArcIndex + a);
                            indices.add(newArcIndex + a);
                            indices.add(oldArcIndex + a + 1);
                        }
                        indices.add(newArcIndex);
                        indices.add(oldArcIndex);
                        indices.add(oldArcIndex + angleSteps);
                    }

                    freeNormalType = 1;
                } else if (sliceDist > deg2) {
                    degSegment++;
                    point = SurfaceLibrary.uncheckedShift(
                            edgeStart, edgeVector, deg2);

                    nexti = i;
                    cone2index = (verts.size() / 3);

                    //indexy pro kuzel
                    if (i != steps) {
                        if (!free) {
                            for (int a = 0; a < angleSteps; a++) {
                                indices.add(cone2index);
                                indices.add(cone2index + a + 1);
                                indices.add(cone2index + a + 2);
                            }
                        } else {
                            for (int a = 0; a < angleSteps; a++) {
                                indices.add(cone2index + a);
                                indices.add(cone2index + angleSteps + a);
                                indices.add(cone2index + angleSteps + a + 1);
                            }
                            indices.add(cone2index);
                            indices.add(cone2index + 2 * angleSteps);
                            indices.add(cone2index + angleSteps);
                        }
                    }

                    freeNormalType = 2;
                } else {
                    //TODO: spravne?
                    //point = center;
                    point = SurfaceLibrary.uncheckedShift(
                            edgeStart, edgeVector, sliceDist);
                    if (degenerSphere != null) {
                        point = SurfaceLibrary.uncheckedProject(point, degenerSphere);

                        //hranice, za ktere hrana nemuze "vybehnout"
                        for (float[] plane : degenerPlanes) {
                            float dist = SurfaceLibrary.uncheckedDotProduct(plane, point) + plane[3];
                            if (dist < 0.0f) {
                                point = SurfaceLibrary.uncheckedAddVectors(point,
                                        SurfaceLibrary.uncheckedScaleVector(plane, -dist));
                            }
                        }
                    }
                }
                int sideBorderIndex = verts.size() / 3;
                        
                verts.add(point[0]);
                verts.add(point[1]);
                verts.add(point[2]);
                
                coloringInfo.add(d2);
                coloringInfo.add(d1);
                coloringInfo.add(0f);

                //pro volne hrany vice normal ve vrcholu kuzelu
                if (free && freeNormalType != 0) {
                    for (int ifr = 1; ifr < angleSteps; ifr++) {
                        verts.add(point[0]);
                        verts.add(point[1]);
                        verts.add(point[2]);
                        
                        coloringInfo.add(d2);
                        coloringInfo.add(d1);
                        coloringInfo.add(0f);
                    }
                }

                sideBorder1.add(sideBorderIndex);
                sideBorder2.add(sideBorderIndex);

                if (!free && degenerSphere != null) {
                    /*normal = SurfaceLibrary.uncheckedGetVector(
                    point, midProbePos);*/
                    normal = SurfaceLibrary.uncheckedGetVector(point, degenerSphere);
                    SurfaceLibrary.uncheckedNormalizeModify(normal);
                }

                if (!free) {
                    normals.add(normal[0]);
                    normals.add(normal[1]);
                    normals.add(normal[2]);
                } else if (freeNormalType != 0 && angleSteps > 0) {
                    for (int ifr = 0; ifr < angleSteps; ifr++) {
                        float angle = startAngle + (ifr + 0.5f) * angleStep;
                        float shift[] = SurfaceLibrary.uncheckedAddVectors(
                                SurfaceLibrary.uncheckedScaleVector(base0, (float) Math.cos(angle)),
                                SurfaceLibrary.uncheckedScaleVector(base1, (float) Math.sin(angle)));

                        float[] pcent = SurfaceLibrary.uncheckedShift(
                                probeRotCenter, shift, probe_dist);
                        normal = SurfaceLibrary.uncheckedGetVector(point, pcent);

                        normals.add(normal[0]);
                        normals.add(normal[1]);
                        normals.add(normal[2]);
                    }
                } else {
                    normals.add(0.0f);
                    normals.add(0.0f);
                    normals.add(0.0f);
                }

                continue;
            }
            float r_x = end0_to_probe - sliceDist;
            float c = (float) Math.sqrt(probe_dist * probe_dist + r_x * r_x);
            sliceDist = end0_to_probe - r_x * probe.getr() / c;

            float[] center = SurfaceLibrary.uncheckedShift(
                    edgeStart, edgeVector, sliceDist);

            //v r polomer kruznice podle sondy
            r_x = end0_to_probe - sliceDist;
            float r = (float) Math.sqrt(probe.getr() * probe.getr() - r_x * r_x);
            r = probe_dist - r;
            //urceni parametru pro oblouk v prvnim kroce
            if (i == 0) {
                //float angleRange = Math.abs(endAngle-startAngle);
                //TODO: oridist?
                float angleRange = SurfaceLibrary.angleOriDistRadians(
                        startAngle, endAngle);
                if (free) {
                    angleRange = endAngle;
                }
                float arcLength = angleRange * r;

                angleSteps = (int) Math.ceil(arcLength / resolution);
                if (angleSteps < 1) {
                    angleSteps = 1;
                }
                angleStep = angleRange / angleSteps;

//                //orientace - nepouzivat oridistradians kvuli pripadum uhel = pi
//                if (SurfaceLibrary.angleDistRadians(
//                        startAngle+angleStep, endAngle) > angleRange) {
//                    angleStep = -angleStep;
//                }

                //u volne hrany uzavrene kruznice
                //TODO: pro extremni pripady
                if (free) {
                    angleSteps--;
                }
            }

            boolean makeBorder = i == 0 || i == steps;
            int baseBorder = verts.size() / 3;
            if (makeBorder) {
                border = new LinkedList<Integer>();
            }

            //vrcholy
            for (int a = 0; a <= angleSteps; a++) {
                if (a == 0) {
                    sideBorder1.add(baseBorder);
                }
                if (a == angleSteps) {
                    sideBorder2.add(baseBorder + a);
                }
                float angle = startAngle + a * angleStep;
                float shift[] = SurfaceLibrary.uncheckedAddVectors(
                        SurfaceLibrary.uncheckedScaleVector(base0, (float) Math.cos(angle)),
                        SurfaceLibrary.uncheckedScaleVector(base1, (float) Math.sin(angle)));
                point = SurfaceLibrary.uncheckedShift(
                        center, shift, r);
                verts.add(point[0]);
                verts.add(point[1]);
                verts.add(point[2]);
                       
                coloringInfo.add(d2);
                coloringInfo.add(d1);
                coloringInfo.add(0f);

                if (makeBorder) {
                    border.add(baseBorder + a);
                }

                float[] pcent = SurfaceLibrary.uncheckedShift(
                        probeRotCenter, shift, probe_dist);
                normal = SurfaceLibrary.uncheckedGetVector(point, pcent);
                SurfaceLibrary.uncheckedNormalizeModify(normal);

                normals.add(normal[0]);
                normals.add(normal[1]);
                normals.add(normal[2]);
            }
            //indexy
            //TODO: pro free hrany spravne?
            if (i > 0 && i != nexti + 1) {
                for (int a = 0; a < angleSteps; a++) {
                    indices.add(oldArcIndex + a);
                    indices.add(newArcIndex + a);
                    indices.add(newArcIndex + a + 1);

                    indices.add(oldArcIndex + a);
                    indices.add(newArcIndex + a + 1);
                    indices.add(oldArcIndex + a + 1);
                }
                if (free) {
                    indices.add(oldArcIndex + angleSteps);
                    indices.add(newArcIndex + angleSteps);
                    indices.add(newArcIndex);

                    indices.add(oldArcIndex + angleSteps);
                    indices.add(newArcIndex);
                    indices.add(oldArcIndex);

                    //border.add(baseBorder);
                }
            }

            if (makeBorder) {
                borders.add(border);
                sphereBorders.add(border);
            }
        }
        if (!free) {
            sideBorders.add(sideBorder1);
            sideBorders.add(sideBorder2);
            borders.add(sideBorder1);
            borders.add(sideBorder2);
        }
    }

    public Set<List<Integer>> getSideBorders() {
        return sideBorders;
    }

    public Set<List<Integer>> getSphereBorders() {
        return sphereBorders;
    }
//    @Override
//    public void debugShow(GL2 gl) {
//        //if (!degenerated) return;
//        gl.glDisable(GL2.GL_LIGHTING);
//        gl.glColor3f(1, 0, 0);
//        for (List<Integer> border: borders) {
//            gl.glBegin(GL2.GL_LINE_STRIP);
//            for (Integer i: border) {
//                gl.glVertex3f(verts.get(i*3), verts.get(i*3+1), verts.get(i*3+2));
//            }
//            gl.glEnd();
//        }
//        gl.glEnable(GL2.GL_LIGHTING);
//    }
}
