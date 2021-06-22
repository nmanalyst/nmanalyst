package cz.caver.renderer.batch;

import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.secondary.SecondaryStructureElement;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import com.jogamp.opengl.GL;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import cz.visitlab.core.math.MathUtils;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Representation of one batch for Cartoon rendering (secondary structure).
 */
public class CartoonBatch extends AbstractBatch {

    private FloatBuffer positionsBuffer;
    private FloatBuffer yDirBuffer;
    private int facetsCount;
    private Vector3f alphaCPositions[] = null;
    private Vector3f alphaCColors[] = null;
    private Vector3f yDirections[] = null;
    private final List<Integer> breaks = new ArrayList<>();
    /**
     * Color addition of the highlighted atoms.
     */
    private float highlightedColorAdd;

    /**
     * Creates one batch for rendering Cartoon (secondary structures).
     *
     * @param batchCapacity
     * @param highlightColor
     */
    public CartoonBatch(int batchCapacity, float highlightColor) {
        super(batchCapacity);
        positionsBuffer = FloatBuffer.allocate(batchCapacity * 4 * 3); // 4 body, 3 suradnice
        yDirBuffer = FloatBuffer.allocate(batchCapacity * 4 * 3);
        colors = FloatBuffer.allocate(batchCapacity * 4 * 3);
        highlightedColorAdd = highlightColor;
        super.clearBatch();
    }

    public void setFacetsCount(int facetsCount) {
        this.facetsCount = facetsCount;
    }

    /**
     * Updates atom positions. Required only in animated molecules. In static
     * ones atom positions does not change and they are initialized in
     * preprocess
     *
     * @param mol
     * @param atomPositions
     */
    public void updateAtomPositions(Chain mol, List<Vector3f> atomPositions) {
        List<Atom> cAlphaAtoms = mol.getAlphaCarbons();
        for (int i = 0; i < alphaCPositions.length; i++) {
            Vector3f pos = atomPositions.get(cAlphaAtoms.get(i).getId());
            if (alphaCPositions[i] == null) {
                // tato situacia moze nastat koli optimalizacii strandov
                // preto ju treba patricne osetrit
                alphaCPositions[i - 1] = average(alphaCPositions[i - 1], pos);
            } else {
                alphaCPositions[i] = pos;
            }
        }
    }

    /**
     * Reads the path of alpha carbon atoms from given molecule and calculates y
     * and z directions for the segments that will be aligned to the path in
     * future. Also modifies the segments where STRAND is displayed, in order to
     * display it seamlessly.
     *
     * @param chain Chain from which the path is extracted
     * @param atomPositions atom positions
     */
    public void preprocess(Chain chain, List<Vector3f> atomPositions) {
        List<Atom> cAlphaAtoms = chain.getAlphaCarbons();
        if (cAlphaAtoms.isEmpty()) {
            return;
        }

        alphaCPositions = new Vector3f[cAlphaAtoms.size()];

        // detection of discontinuities
        breaks.clear();
        Residue prevRes = cAlphaAtoms.get(0).getResidue();
        for (int i = 1; i < alphaCPositions.length; i++) {
            Residue currRes = cAlphaAtoms.get(i).getResidue();
            if (!prevRes.isFollowedBy(currRes)) {
                breaks.add(i);
            }
            prevRes = currRes;
        }
        breaks.add(cAlphaAtoms.size());

        for (int i = 0; i < alphaCPositions.length; i++) {
            alphaCPositions[i] = atomPositions.get(cAlphaAtoms.get(i).getId());
        }
        int currSnapshot = chain.getStructure().getNearestSnaphotId();// % mol.getStructure().getSnapshotCount();

        // modifying of the STRAND segments
        List<SecondaryStructureElement> elements = chain.getSecondaryStructure(currSnapshot).getSecondaryStructureElements();
        for (int e = elements.size() - 1; e >= 0; e--) {
            SecondaryStructureElement elem = elements.get(e);
            if (elem.getTypeFamily() == SecondaryStructureTypeFamily.STRAND) {
                int i = elem.getStartIndex();
                while (true) {
                    boolean endReached = false;

                    // fetch 4 adjacent atoms and store them in to 'seq' array
                    // spaces between atoms (nulls) are skipped
                    int seq[] = new int[4];
                    for (int j = 0; j < 4; j++) {
                        while (alphaCPositions[i] == null) {
                            i++;
                            if (i >= alphaCPositions.length || i > elem.getEndIndex() + 2 || breaks.contains(i - 1)) {
                                endReached = true;
                                break;
                            }
                        }
                        seq[j] = i;
                        i++;
                        if (i >= alphaCPositions.length || i > elem.getEndIndex() + 2 || breaks.contains(i - 1)) {
                            endReached = true;
                            break;
                        }
                    }
                    if (endReached) {
                        break;
                    }

                    // v1 and v2 are directions of first and last in the segment
                    Vector3f v1 = new Vector3f(alphaCPositions[seq[1]]);
                    v1.sub(alphaCPositions[seq[0]]);
                    Vector3f v2 = new Vector3f(alphaCPositions[seq[3]]);
                    v2.sub(alphaCPositions[seq[2]]);
                    v1.normalize();
                    v2.normalize();
                    double phi = Math.acos(v1.dot(v2));
                    // if v1 and v2 are nearly parallel (below 90 degrees)
                    // it is ok. If they are nearly oposing (over 90 degrees)
                    // it is not ok and segment have to be modified.
                    if (phi > MathUtils.HALF_PI) {
                        alphaCPositions[seq[1]] = average(alphaCPositions[seq[1]], alphaCPositions[seq[2]]);
                        alphaCPositions[seq[2]] = null;
                    }
                    // move i (next seqence start) to second atom in current sequence
                    i = seq[1];
                }
                // prevent arrows from being removed by moving nulls at end somewhere else
                for (int pos = elem.getEndIndex() + 1; pos >= elem.getEndIndex(); pos--) {
                    if (pos < alphaCPositions.length && pos >= 0) {
                        i = pos - 1;
                        while (alphaCPositions[pos] == null) {
                            if (i < 0) {
                                break;
                            }
                            alphaCPositions[pos] = alphaCPositions[i];
                            alphaCPositions[i] = null;
                            i--;
                        }
                    }
                }
            }
        }

        yDirections = new Vector3f[cAlphaAtoms.size()];
        // calculation of y and z directions
        int begin = 0;
        for (Integer brk : breaks) {
            begin = getNearestIndex(begin, 1);
            int end = getNearestIndex(brk - 1, -1);

            if (begin >= end
                    || getNearestIndex(begin + 1, 1) == end) {
                yDirections[begin] = new Vector3f(0, 1, 0);
                yDirections[end] = new Vector3f(0, 1, 0);
                continue;
            }

            for (int i = begin + 1; i < end; i++) {
                if (alphaCPositions[i] == null) {
                    continue;
                }
                int prev = getNearestIndex(i - 1, -1);
                int next = getNearestIndex(i + 1, 1);

                //y-ovy smer je smer kolmy na obe usecky urcujuce zlom
                Vector3f v1 = new Vector3f(alphaCPositions[i]);
                v1.sub(alphaCPositions[prev]);
                Vector3f v2 = new Vector3f(alphaCPositions[i]);
                v2.sub(alphaCPositions[next]);

                yDirections[i] = new Vector3f();
                yDirections[i].cross(v1, v2);
                yDirections[i].normalize();
            }

            yDirections[begin] = yDirections[begin + 1];
            yDirections[end] = yDirections[end - 1];
            if (yDirections[end] == null) {
                // Prevents NullPointerException when there is no y-direction for alpha carbon
                // TODO validate whole algorithm, PyMOL vis differs!
                alphaCPositions[end] = null;
            }

            // stare osetrenie skrutenin
            /*for (int i = begin + 1; i < end; i++) {
             if (alphaCPositions[i] == null) {
             continue;
             }
             int prev = getNearestIndex(i - 1, -1);
             int next = getNearestIndex(i + 1, 1);
             if (prev < 0 || next < 0) {
             continue;
             }
             double phi1 = Math.acos(yDirections[i].dot(yDirections[prev]));
             double phi2 = Math.acos(yDirections[i].dot(yDirections[next]));
             if ((phi1 > MathUtils.HALF_PI)
             && (phi2 > MathUtils.HALF_PI)) {
             yDirections[i].negate();
             }
             }*/

            begin = brk;
        }

        // osetrenie skrutenin pre strandy
        for (SecondaryStructureElement elem : chain.getSecondaryStructure(currSnapshot).getSecondaryStructureElements()) {
            if (elem.getTypeFamily() == SecondaryStructureTypeFamily.STRAND) {
                boolean flip = false;
                for (int i = elem.getStartIndex(); i <= elem.getEndIndex(); i++) {
                    if (alphaCPositions[i] != null) {
                        if (flip) {
                            yDirections[i].negate();
                        }
                        flip = !flip;
                    }
                }
            }
        }

        // correction of twisted helix ends (stara verzia)
        /*for (SecondaryStructureElement elem : mol.getSecondaryStructure().getSecondaryStructureElements()) {
         if (elem.getTypeFamily() == SecondaryStructureFamilyType.HELIX) {
         int start = elem.getStartIndex();
         int end = getNearestIndex(elem.getEndIndex()+2,1);
         if (alphaCPositions[start] != null) {
         int next = getNearestIndex(start+1, 1);
         if (next < end) {
         int nextNext = getNearestIndex(next+1, 1);
         yDirections[start] = new Vector3f(yDirections[next]);
         yDirections[start].scale(3);
         yDirections[start].sub(yDirections[nextNext]);
         yDirections[start].normalize();
         }
         }

         if (alphaCPositions[end] != null) {
         int prev = getNearestIndex(end-1, -1);
         if (prev > start) {
         int prevPrev = getNearestIndex(prev-1, -1);
         yDirections[end] = new Vector3f(yDirections[prev]);
         yDirections[end].scale(3);
         yDirections[end].sub(yDirections[prevPrev]);
         yDirections[end].normalize();
         }
         }
         }
         }*/
    }

    /**
     * Generates matrix which will be used in the shader for proper positioning
     * and transforming the segments. The matrix will be stored into
     * matrixBuffer.
     *
     * @param fst first point of the segment
     * @param snd second point of the segment
     * @param yDir y-direction of the segment
     * @param zDir z-direction of the segment
     */
    private void pushDataToBuffers(Vector3f position, Vector3f yDir, Vector3f color) {
        positionsBuffer.put(position.x);
        positionsBuffer.put(position.y);
        positionsBuffer.put(position.z);
        if (yDir != null) {
            yDirBuffer.put(yDir.x);
            yDirBuffer.put(yDir.y);
            yDirBuffer.put(yDir.z);
        }
        if (color != null) {
            colors.put(color.x);
            colors.put(color.y);
            colors.put(color.z);
        }
    }

    /**
     * Calculates ceter of a line segmnent given by two points
     */
    private Vector3f average(Vector3f p1, Vector3f p2) {
        if (p1 == null || p2 == null) {
            return null;
        }
        Vector3f center = new Vector3f(p1);
        center.add(p2);
        center.scale(0.5f);
        return center;
    }

    /**
     * Returns alpha carbon at i-th position. If there is a space (null) at that
     * position, it searches for other atom. The search direction is given by
     * 'direction' parameter.
     *
     * @param i Index of alpha carbon
     * @param direction Search direction: if it is positive, it will be search
     * forwards if it is negative, it will be search backwards if it is zero, it
     * won't be searched at all and in a case of miss, null will be returned.
     *
     * Absolute value of this parameter determines, how much results will be
     * skipped.
     * @return Position of the found alpha carbon. Null is returned if edge or
     * break (discontinuity) was reached.
     */
    private int getNearestIndex(int i, int direction) {
        if (i < 0) {
            return -1;
        }
        if (i >= alphaCPositions.length) {
            return -1;
        }
        if (alphaCPositions[i] == null) {
            if (direction == 0) {
                return -1;
            }
            if ((direction > 0 && breaks.contains(i + 1))
                    || (direction < 0 && breaks.contains(i))) {
                return -1;
            }
            return getNearestIndex(direction > 0 ? i + 1 : i - 1, direction);
        }

        if (direction > 1) {
            if (breaks.contains(i + 1)) {
                return -1;
            }
            return getNearestIndex(i + 1, direction - 1);
        }
        if (direction < -1) {
            if (breaks.contains(i)) {
                return -1;
            }
            return getNearestIndex(i - 1, direction + 1);
        }
        return i;
    }

    /**
     * Puts next segment to the batch and calculates the transformation matrices
     * needed for its proper placement and bending.
     *
     * @param resID ID of alpha carbon atom defining the segment
     * @param elem secondary structure element
     */
    public void incrementCurrentBatchSize(int resID, SecondaryStructureElement elem) {
        boolean strand = elem.getTypeFamily() == SecondaryStructureTypeFamily.STRAND;

        // fetch 4 (5 in case of strand) adjacent atoms (nulls are skipped)
        int indices[] = new int[strand ? 5 : 4];
        for (int i = -1; i <= (strand ? 3 : 2); i++) {
            if (i > 0) {
                indices[i + 1] = getNearestIndex(resID, i + 1);
            } else if (i < 0) {
                indices[i + 1] = getNearestIndex(resID, i - 1);
            } else {
                indices[i + 1] = getNearestIndex(resID, i);
            }
        }

        // if empty space or end was reached, return.
        if (indices[1] < 0 || indices[2] < 0 || (strand && indices[3] < 0)) {
            return;
        }

        Vector3f points[] = new Vector3f[4];

        // points[] are definitive points defining the path (in the case of
        // strand it differs from carbon positions, because it is defined by
        // line segment centers.
        for (int i = 0; i < 4; i++) {
            if (strand) {
                if (indices[i] >= 0 && indices[i + 1] >= 0) {
                    points[i] = average(alphaCPositions[indices[i]], alphaCPositions[indices[i + 1]]);
                }
            } else {
                if (indices[i] >= 0) {
                    points[i] = alphaCPositions[indices[i]];
                }
            }
        }

        // fillingof the colors (if defined)
        Vector3f colors1[] = new Vector3f[4];
        if (alphaCColors != null) {
            for (int i = 0; i < 4; i++) {
                if (strand) {
                    if (indices[i] >= 0 && indices[i + 1] >= 0) {
                        colors1[i] = average(alphaCColors[indices[i]], alphaCColors[indices[i + 1]]);
                    }
                } else {
                    if (indices[i] >= 0) {
                        colors1[i] = alphaCColors[indices[i]];
                    }
                }
            }
        }

        Vector3f yDir[] = new Vector3f[4];

        // filling the y-directions
        for (int i = 0; i < 4; i++) {
            if (!strand) {
                if (indices[i] >= 0) {
                    yDir[i] = yDirections[indices[i]];
                }
            } else {
                if (indices[i] >= 0 && indices[i + 1] >= 0) {
                    yDir[i] = average(yDirections[indices[i]], yDirections[indices[i + 1]]);
                }
            }
        }

        // helix scaling
        float helixScale = Lookup.getDefault().lookup(SettingsController.class).getCartoonHelixRadiusScale();
        if (helixScale != 0) {
            if (elem.getTypeFamily() == SecondaryStructureTypeFamily.HELIX) {
                for (int i = 0; i < 4; i++) {
                    Vector3f next = alphaCPositions[indices[i] + 1];
                    Vector3f prev = alphaCPositions[indices[i] - 1];
                    if (next == null) {
                        next = alphaCPositions[indices[i]];
                    }
                    if (prev == null) {
                        prev = alphaCPositions[indices[i]];
                    }
                    Vector3f xDir = new Vector3f(next);
                    xDir.sub(prev);
                    xDir.normalize();
                    Vector3f zDir = new Vector3f();
                    zDir.cross(yDir[i], xDir);
                    zDir.normalize();
                    zDir.scale(helixScale);

                    points[i] = new Vector3f(points[i]);
                    points[i].add(zDir);
                }
            }
        }

        // if end was nearly reached, some corrections are neccessary
        int start = elem.getStartIndex();
        int end = elem.getEndIndex() + (strand ? 0 : 1);

        if (getNearestIndex(resID - 1, -1) == start) {
            yDir[0] = yDir[1];
        }
        if (getNearestIndex(resID + 1, 1) == end) {
            yDir[3] = yDir[2];
        }

        Vector3f dir = new Vector3f(points[2]);
        dir.sub(points[1]);
        if (points[0] == null || resID == start) {
            points[0] = new Vector3f(points[1]);
            points[0].sub(dir);
            yDir[0] = yDir[2];
            yDir[1] = yDir[2];
            colors1[0] = colors1[1];
        }
        if (points[3] == null || resID == end) {
            points[3] = new Vector3f(points[2]);
            points[3].add(dir);
            yDir[3] = yDir[1];
            yDir[2] = yDir[1];
            colors1[3] = colors1[2];
        }

        super.incrementCurrentBatchSize();

        for (int i = 0; i < 4; i++) {
            //    if(highlight)
            //        pushDataToBuffers(points[i], yDir[i], ColorHelper.addColor(colors1[i], highlightedColorAdd));
            //    else
            pushDataToBuffers(points[i], yDir[i], colors1[i]);
        }
    }

    public void updateColors(Chain chain, StructureColorProfile colorProfile) {
        if (colorProfile.getColoringType() == StructureColorController.getDefault().SECONDARY_STRUCTURE_COLORING_TYPE) {
            // nefarbi sa podla atomov takze to netreba riesit tu
            alphaCColors = null;
            return;
        }

        List<Atom> cAlphaAtoms = chain.getAlphaCarbons();
        alphaCColors = new Vector3f[cAlphaAtoms.size()];
        for (int i = 0; i < alphaCPositions.length; i++) {
            alphaCColors[i] = new Vector3f(colorProfile.getColor(cAlphaAtoms.get(i)).toVector());
        }
    }

    @Override
    public void renderBatch(GL2GL3 gl) {
        positionsBuffer.rewind();
        yDirBuffer.rewind();
        colors.rewind();

        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "positions");
        gl.glUniform3fv(unifLoc, getCurrentBatchSize() * 4, positionsBuffer);

        unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "yDirections");
        gl.glUniform3fv(unifLoc, getCurrentBatchSize() * 4, yDirBuffer);

        if (alphaCColors != null) {
            int locationC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "colors");
            gl.glUniform3fv(locationC, getCurrentBatchSize() * 4, colors);
        }

        gl.glDrawElements(GL.GL_TRIANGLES, getCurrentBatchSize() * facetsCount * 3, GL.GL_UNSIGNED_INT, 0);

        positionsBuffer.clear();
        yDirBuffer.clear();
        colors.clear();
        positionsBuffer.rewind();
        yDirBuffer.rewind();
        colors.rewind();
        clearBatch();
    }
    
}
