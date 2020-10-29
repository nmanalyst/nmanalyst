package cz.caver.gui.devel;

import com.caversoft.structure.Structure;
import com.caversoft.structure.tertiary.AtomPositions;
import cz.caver.caver2.math.Distance;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.vecmath.Vector3f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PseudoDynamicsGenerator {

    /**
     * Generates dynamics from a single snapshot. Works only with
     * FastAtomPositions!!!.
     *
     * @param structure
     * @param snapshots
     */
    public static void create(Structure structure, int snapshotsCount, float jitterMax) {

        AtomPositions ap = structure.getAtomPositions();

        List<Vector3f> positions = new ArrayList<>(ap.getSnapshot(0));
        List<Vector3f> diffs = new ArrayList<>();

        // 0.5 => values [-0.25, 0.25]
        // 1   => values [-0.5, 0.5]
        // 2   => values [-1, 1]
        float jitterMin = 0.3f;
        //float jitterMax = 0.8f;

        float jitterRange = jitterMax - jitterMin;

        List<File> files = new ArrayList<>(structure.getSources());

        
        
        Random rand = new Random();
        for (int s = 1; s <= snapshotsCount; s++) {
            files.add(new File(files.get(0).getAbsolutePath() + s));

            Vector3f center = ap.getCenter(0);
            float max = getMaxDist(ap.getSnapshot(0), center);

            List<Vector3f> currSnap = new ArrayList<>();
            for (int i = 0; i < positions.size(); i++) {
                Vector3f p = positions.get(i);

                float x = (rand.nextFloat() - 0.5f) * jitterRange * distRatio(p, center, max);
                float y = (rand.nextFloat() - 0.5f) * jitterRange * distRatio(p, center, max);
                float z = (rand.nextFloat() - 0.5f) * jitterRange * distRatio(p, center, max);

                currSnap.add(new Vector3f(p.x + x, p.y + y, p.z + z));
            }

            ap.addSnapshot(currSnap);
        }

        structure.setSources(files);
    }

    private static float getMaxDist(List<Vector3f> pos, Vector3f center) {
        float max = 0;
        for (int i = 0; i < pos.size(); i++) {
            float dist = Distance.dist(pos.get(i), center);

            if (dist > max) {
                max = dist;
            }
        }
        
        return max;
    }

    private static float distRatio(Vector3f point, Vector3f center, float max) {
        float dist = Distance.dist(point, center);
        
        return dist / max;
    }
}
