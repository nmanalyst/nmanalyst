package cz.caver.renderer.tunnel.visualization;

import com.caversoft.core.math.Interpolation;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.controller.algorithm.tunnelVisualisation.TunnelMapping;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 *
 * @author Matúš
 */
public class TunnelSpheresInterpolation {

    private TunnelSpheresInterpolation() {
    }
// <editor-fold defaultstate="collapsed" desc="Code for the testing data">
//    private static List<List<Vector4f>> keyFrames = new ArrayList<List<Vector4f>>();
//    
//    private static void init() {
//        for (int i = 0; i < 400; i++) {
//            keyFrames.add(DynamicTunnelLoader.loadCenterlineTestFrame(i));
//        }
//    }
//    
//    private static List<Vector4f> linearInterpolateFrames(List<Vector4f> smaller, List<Vector4f> bigger, float t) {
//        List<Vector4f> result = new ArrayList<Vector4f>(bigger.size());
//        float smallerIndex = 0;
//        float smallerInc = smaller.size()/(float)bigger.size();
//        for (int i = 0; i < bigger.size(); i++) {
//            Vector4f sphere1 = new Vector4f(smaller.get(Math.round(smallerIndex)));
//            Vector4f sphere2 = new Vector4f(bigger.get(i));
//            sphere1.scale(1-t);
//            sphere2.scale(t);
//            sphere1.add(sphere2);
//            result.add(sphere1);
//            smallerIndex += smallerInc;
//        }
//        return result;
//    }
//    
//    /**
//     * @deprecated
//     */
//    @Deprecated
//    public static List<Vector4f> getFrame(float frame) {
//        if (keyFrames.isEmpty()) {
//            init();
//        }
//        int n = keyFrames.size();
//        if (frame == (int)frame) {
//            return keyFrames.get((int)frame%n);
//        }
//        List<Vector4f>[] frames = new List[4];
//        int maxSize = 0;
//        for (int i = 0; i < 4; i++) {
//            frames[i] = keyFrames.get((n+(int)frame+i-1)%n);
//            if (frames[i].size() > maxSize) {
//                maxSize = frames[i].size();
//            }
//        }
//        float t = frame - (int)frame;
//        
////        if (frames[1].size() < frames[2].size()) {
////            return linearInterpolateFrames(frames[1], frames[2], t);
////        } else {
////            return linearInterpolateFrames(frames[2], frames[1], 1-t);
////        }
//        
//        float[] indices = {0,0,0,0};
//        float[] increments = new float[4];
//        for (int i = 0; i < 4; i++) {
//            increments[i] = frames[i].size()/(float)maxSize;
//        }
//        List<Vector4f> result = new ArrayList<Vector4f>(maxSize);
//        for (int i = 0; i < maxSize; i++) {
//            Vector4f[] spheres = new Vector4f[4];
//            for (int j = 0; j < 4; j++) {
//                spheres[j] = frames[j].get(Math.round(indices[j]));
//            }
//            result.add(Interpolation.hermitInterpolate(spheres[1], spheres[2], spheres[0], spheres[3], t));
//            for (int j = 0; j < 4; j++) {
//                indices[j] += increments[j];
//            }
//        }
//        return result;
//    }
// </editor-fold>
    private static final float JUMP_DIST_TRESHOLD = 5;
    private static final float EPSILON = 0.0001f;
    
    public static List<List<Vector4f>> calculateInterpolation(Tunnel tunnel) {
        List<List<Vector4f>> tunnelSpheres = new ArrayList<>();
        //Structure structure = structureController.getStructure(tunnel.getStructure().getName());
        Structure structure = tunnel.getStructure();
        if (structure == null) {
            return null;
        }
        if (structure.isDynamic()) {
            int keyframe = structure.getNearestSnaphotId();
            float t = 0;
            
            //TODO: Uncomment 2 lines below and remove 2 lines above to enable interpolation again
            if(RenderingOptionsPanelController.getInterpolateDynamicsTunnel()) {
                keyframe = (int)structure.getCurrentFrame();
                t = structure.getCurrentFrame() - keyframe;
            }
            
            keyframe = Math.min(structure.getSnapshotCount() - 1, keyframe);
            List<TunnelSnapshot> s1 = tunnel.getTunnelsInSnapshot(keyframe);
            List<TunnelSnapshot> s2 = tunnel.getTunnelsInSnapshot((keyframe + 1) % structure.getSnapshotCount());
            if (s1.isEmpty() && s2.isEmpty()) {
                return null;
            }
            for (int i = s1.size(); i < s2.size(); i++) {
                s1.add(createEmptySnapshot());
            }
            for (int i = s2.size(); i < s1.size(); i++) {
                s2.add(createEmptySnapshot());
            }
            for (int i = 0; i < s1.size(); i++) {
                tunnelSpheres.addAll(linearInterpolateSpheres(s1.get(i), s2.get(i), structure, t));
            }
        } else {
            for (TunnelSnapshot snp : tunnel.getTunnelsInSnapshot(0)) {
                tunnelSpheres.add(snp.getSpheres());
            }
        }
        return tunnelSpheres;
    }

    private static TunnelSnapshot createEmptySnapshot() {
        TunnelSnapshot ts = new TunnelSnapshot(0);
//        Vector4f sphere = new Vector4f(referenceSnapshot.getSphere(0));
//        sphere.w = 0;
        Vector4f sphere = new Vector4f(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, 0);
        ts.addSphere(sphere);
        return ts;
    }

    private static Vector4f gateToSphere(Gate g, List<Atom> atoms) {
        Vector3f center = new Vector3f();
        for (int i = 0; i < 3; i++) {
            Atom a = atoms.get(g.getVertex(i));
            center.add(a.getPosition());
        }
        center.scale(1 / 3f);
        float r = 0;
        for (int i = 0; i < 3; i++) {
            Atom a = atoms.get(g.getVertex(i));
            Vector3f pos = new Vector3f(a.getPosition());
            pos.sub(center);
            r += pos.length() - Chemistry.getElementVDWRadius(a);
        }
        r /= 3f;
        return new Vector4f(center.x, center.y, center.z, r);
    }

    public static List<List<Vector4f>> linearInterpolateSpheres(TunnelSnapshot t1, TunnelSnapshot t2, Structure struct, float t) {
        List<int[]> map = TunnelMapping.generateLinearMap(t1, t2, struct);
        List<Vector4f> result1 = new ArrayList<>();
        List<Vector4f> result2 = new ArrayList<>();
        List<List<Vector4f>> resultSet = new ArrayList<>();
//        int jumpIndex = -1;
//        for (int i = 0; i < map.size(); i++) {
//            int[] entry = map.get(i);
//            Vector4f sphere1 = new Vector4f(t1.getSphere(entry[0]));
//            Vector4f sphere2 = t2.getSphere(entry[1]);
//            sphere1.sub(sphere2);
//            if (sphere1.length() > JUMP_DIST_TRESHOLD) {
//                jumpIndex = i;
//            }
//        }
//        if (jumpIndex >= 0 && t != 0.5) {
//            TunnelSnapshot jumpTunnel = t<0.5 ? t1 : t2;
//            int localJumpIndex = map.get(jumpIndex)[t<0.5 ? 0 : 1];
//            float jumpFrame = (1-Math.abs(0.5f-t)*2)*(localJumpIndex+1);
//            int currI = (int)jumpFrame;
//            float jumpT = jumpFrame-currI;
//            if (currI == jumpTunnel.getSphereCount()-1) {
//                Vector4f sphere = new Vector4f(jumpTunnel.getSphere(currI));
//                sphere.w *= 1-jumpT;
//                result.add(sphere);
//                return result;
//            }
//            Vector4f currSphere = new Vector4f(jumpTunnel.getSphere(currI));
//            Vector4f nextSphere = jumpTunnel.getSphere(currI+1);
//            currSphere.interpolate(nextSphere, jumpT);
//            result.add(currSphere);
//            for (int i = currI+1; i < jumpTunnel.getSphereCount(); i++) {
//                result.add(new Vector4f(jumpTunnel.getSphere(i)));
//            }
//        }
//        for (int i = jumpIndex+1; i < map.size(); i++) {
        boolean jumpUccoured = false;
        boolean smoothDissapear = Lookup.getDefault().lookup(SettingsController.class).isDissapearingTunnelsAnimated();
        float[] scales1 = new float[map.size()];
        float[] scales2 = new float[map.size()];
        Arrays.fill(scales1, 1);
        Arrays.fill(scales2, 1);
        for (int i = 0; i < map.size(); i++) {
            int[] entry = map.get(i);
            Vector4f sphere1 = new Vector4f(t1.getSphere(entry[0]));
            Vector4f sphere2 = new Vector4f(t2.getSphere(entry[1]));
            Vector4f distVect = new Vector4f(sphere1);
            distVect.sub(sphere2);
            if (distVect.length() > JUMP_DIST_TRESHOLD) {
                if (smoothDissapear) {
                    if (!Float.isInfinite(sphere1.x) && 1 - t > EPSILON) {
                        result1.add(sphere1);
                        jumpUccoured = true;
                        adjustScales(result1, scales1, 1 - t);
                    }
                    if (!Float.isInfinite(sphere2.x) && t > EPSILON) {
                        result2.add(sphere2);
                        jumpUccoured = true;
                        adjustScales(result2, scales2, t);
                    }
                } else {
                    if (t <= 0.5 && !Float.isInfinite(sphere1.x)) {
                        result1.add(sphere1);
                    } else if (t > 0.5 && !Float.isInfinite(sphere2.x)) {
                        result1.add(sphere2);
                    }
                }
            } else {
                sphere1.interpolate(sphere2, t);
                result1.add(sphere1);
                result2.add(new Vector4f(sphere1));
            }
        }
        resultSet.add(result1);
        if (!smoothDissapear) {
            return resultSet;
        }
        for (int i = 0; i < result1.size(); i++) {
            result1.get(i).w *= scales1[i];
        }
        if (jumpUccoured) {
            resultSet.add(result2);
            for (int i = 0; i < result2.size(); i++) {
                result2.get(i).w *= scales2[i];
            }
        }
        return resultSet;
    }

    public static List<Vector4f> cubicInterpolateGates(List<Gate>[] gates, List<Atom> atoms, float t) {
        List<int[]> map = TunnelMapping.generateCubicMap(gates);
        List<Vector4f> result = new ArrayList<>();
        for (int[] entry : map) {
            Vector4f spheres[] = new Vector4f[4];
            for (int i = 0; i < 4; i++) {
                spheres[i] = gateToSphere(gates[i].get(entry[i]), atoms);
            }
            result.add(Interpolation.hermitInterpolate(spheres[1], spheres[2], spheres[0], spheres[3], t));
        }
        return result;
    }

    private static void adjustScales(List<Vector4f> resultList, float[] scalesArray, float t) {
        for (int j = -5; j <= 5; j++) {
            int i = resultList.size() - 1 + j;
            if (i >= 0 && i < scalesArray.length) {
                scalesArray[i] = (float) Math.min(Math.pow(t, (6 - Math.abs(j)) / 4f), scalesArray[i]);
            }
        }
    }
}
