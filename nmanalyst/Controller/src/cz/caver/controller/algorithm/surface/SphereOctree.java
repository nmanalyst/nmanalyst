package cz.caver.controller.algorithm.surface;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/**
 *
 * Class representing the octree.
 */
//pozor - pomocna trida, malo kontrol
public class SphereOctree {
    //pokud je null, deli se dal

    private List<Sphere> spheres;
    private float[] xyz_max;
    private float[] xyz_min;
    private float[] xyz_center;
    private SphereOctree x0y0z0;
    private SphereOctree x0y0z1;
    private SphereOctree x0y1z0;
    private SphereOctree x0y1z1;
    private SphereOctree x1y0z0;
    private SphereOctree x1y0z1;
    private SphereOctree x1y1z0;
    private SphereOctree x1y1z1;

    //pokud level nenulovy a kouli je vice nez sphereCount, pokracuj
    public SphereOctree(int level, int sphereLimit, List<Sphere> spheres, float[] minPos, float[] maxPos, Sphere probe) {
        xyz_min = new float[]{minPos[0], minPos[1], minPos[2]};
        xyz_max = new float[]{maxPos[0], maxPos[1], maxPos[2]};
        xyz_center = SurfaceLibrary.uncheckedAddVectors(minPos, maxPos);
        SurfaceLibrary.uncheckedScaleVectorModify(xyz_center, 0.5f);

        if (level > 0 && spheres.size() >= sphereLimit) {
            //tridi atomy
            List<List<Sphere>> sp = new ArrayList<List<Sphere>>();
            for (int i = 0; i < 8; ++i) {
                sp.add(new LinkedList<Sphere>());
            }
            for (Sphere s : spheres) {
                for (int i = 0; i < 8; ++i) {
                    float dirZ = (i % 2 == 0) ? -1 : 1;
                    float dirY = ((i / 2) % 2 == 0) ? -1 : 1;
                    float dirX = ((i / 4) % 2 == 0) ? -1 : 1;

                    //float testD = s.getr() + probe.getr();
                    float testD = s.getr() + probe.getd();

                    boolean testZ = (-dirZ) * s.getz() + dirZ * xyz_center[2] - testD <= 0;
                    boolean testY = (-dirY) * s.gety() + dirY * xyz_center[1] - testD <= 0;
                    boolean testX = (-dirX) * s.getx() + dirX * xyz_center[0] - testD <= 0;

                    if (testX && testY && testZ) {
                        sp.get(i).add(s);
                    }
                }
            }

            //rekurzivne zpracuje "deti"
            x0y0z0 = new SphereOctree(level - 1, sphereLimit, sp.get(0), minPos, xyz_center, probe);

            x0y0z1 = new SphereOctree(level - 1, sphereLimit, sp.get(1),
                    new float[]{minPos[0], minPos[1], xyz_center[2]},
                    new float[]{xyz_center[0], xyz_center[1], maxPos[2]}, probe);

            x0y1z0 = new SphereOctree(level - 1, sphereLimit, sp.get(2),
                    new float[]{minPos[0], xyz_center[1], minPos[2]},
                    new float[]{xyz_center[0], maxPos[1], xyz_center[2]}, probe);

            x0y1z1 = new SphereOctree(level - 1, sphereLimit, sp.get(3),
                    new float[]{minPos[0], xyz_center[1], xyz_center[2]},
                    new float[]{xyz_center[0], maxPos[1], maxPos[2]}, probe);

            x1y0z0 = new SphereOctree(level - 1, sphereLimit, sp.get(4),
                    new float[]{xyz_center[0], minPos[1], minPos[2]},
                    new float[]{maxPos[0], xyz_center[1], xyz_center[2]}, probe);

            x1y0z1 = new SphereOctree(level - 1, sphereLimit, sp.get(5),
                    new float[]{xyz_center[0], minPos[1], xyz_center[2]},
                    new float[]{maxPos[0], xyz_center[1], maxPos[2]}, probe);

            x1y1z0 = new SphereOctree(level - 1, sphereLimit, sp.get(6),
                    new float[]{xyz_center[0], xyz_center[1], minPos[2]},
                    new float[]{maxPos[0], maxPos[1], xyz_center[2]}, probe);

            x1y1z1 = new SphereOctree(level - 1, sphereLimit, sp.get(7), xyz_center, maxPos, probe);
        } else {
            this.spheres = spheres;
        }
    }

    public void addNeighborsToSet(Sphere s, Sphere probe, Set<Sphere> neighbors) {
        float[] spos = s.getPositionArray();
        //float testD = s.getr() + probe.getr();
        float testD = s.getr();
        if (spos[0] > xyz_max[0] + testD || spos[0] < xyz_min[0] - testD) {
            return;
        }
        if (spos[1] > xyz_max[1] + testD || spos[1] < xyz_min[1] - testD) {
            return;
        }
        if (spos[2] > xyz_max[2] + testD || spos[2] < xyz_min[2] - testD) {
            return;
        }

        if (spheres != null) {
            for (Sphere t : spheres) {
                if (t.equals(s)) {
                    continue;
                }
                float td2 = s.getr() + t.getr() + probe.getd();
                td2 *= td2;
                if (t.getCenterSquaredDistance(s) <= td2) {
                    neighbors.add(t);
                }
            }
        } else {
            x0y0z0.addNeighborsToSet(s, probe, neighbors);
            x0y0z1.addNeighborsToSet(s, probe, neighbors);
            x0y1z0.addNeighborsToSet(s, probe, neighbors);
            x0y1z1.addNeighborsToSet(s, probe, neighbors);
            x1y0z0.addNeighborsToSet(s, probe, neighbors);
            x1y0z1.addNeighborsToSet(s, probe, neighbors);
            x1y1z0.addNeighborsToSet(s, probe, neighbors);
            x1y1z1.addNeighborsToSet(s, probe, neighbors);
        }
    }

    /*public void test_render(GL gl) {
    gl.glBegin(GL.GL_LINES);
    
    gl.glVertex3f(xyz_min[0], xyz_min[1], xyz_min[2]);
    gl.glVertex3f(xyz_max[0], xyz_min[1], xyz_min[2]);
    
    gl.glVertex3f(xyz_min[0], xyz_max[1], xyz_min[2]);
    gl.glVertex3f(xyz_max[0], xyz_max[1], xyz_min[2]);
    
    gl.glVertex3f(xyz_min[0], xyz_min[1], xyz_max[2]);
    gl.glVertex3f(xyz_max[0], xyz_min[1], xyz_max[2]);
    
    gl.glVertex3f(xyz_min[0], xyz_max[1], xyz_max[2]);
    gl.glVertex3f(xyz_max[0], xyz_max[1], xyz_max[2]);
    
    gl.glVertex3f(xyz_min[0], xyz_min[1], xyz_min[2]);
    gl.glVertex3f(xyz_min[0], xyz_max[1], xyz_min[2]);
    
    gl.glVertex3f(xyz_max[0], xyz_min[1], xyz_min[2]);
    gl.glVertex3f(xyz_max[0], xyz_max[1], xyz_min[2]);
    
    gl.glVertex3f(xyz_min[0], xyz_min[1], xyz_max[2]);
    gl.glVertex3f(xyz_min[0], xyz_max[1], xyz_max[2]);
    
    gl.glVertex3f(xyz_max[0], xyz_min[1], xyz_max[2]);
    gl.glVertex3f(xyz_max[0], xyz_max[1], xyz_max[2]);
    
    gl.glVertex3f(xyz_min[0], xyz_min[1], xyz_min[2]);
    gl.glVertex3f(xyz_min[0], xyz_min[1], xyz_max[2]);
    
    gl.glVertex3f(xyz_max[0], xyz_min[1], xyz_min[2]);
    gl.glVertex3f(xyz_max[0], xyz_min[1], xyz_max[2]);
    
    gl.glVertex3f(xyz_min[0], xyz_max[1], xyz_min[2]);
    gl.glVertex3f(xyz_min[0], xyz_max[1], xyz_max[2]);
    
    gl.glVertex3f(xyz_max[0], xyz_max[1], xyz_min[2]);
    gl.glVertex3f(xyz_max[0], xyz_max[1], xyz_max[2]);
    
    gl.glEnd();
    
    if (spheres!=null)return;
    
    x0y0z0.test_render(gl);
    x0y0z1.test_render(gl);
    x0y1z0.test_render(gl);
    x0y1z1.test_render(gl);
    x1y0z0.test_render(gl);
    x1y0z1.test_render(gl);
    x1y1z0.test_render(gl);
    x1y1z1.test_render(gl);
    }*/
}
