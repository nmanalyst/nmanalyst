package cz.caver.controller.algorithm.alignment;

import Jama.LUDecomposition;
import Jama.Matrix;
import Jama.SingularValueDecomposition;
import com.caversoft.log.Log;
import java.util.Arrays;
import javax.vecmath.Vector3f;
import org.openide.util.lookup.ServiceProvider;

//TODO: exceptions a molecule with 16 and lower residues
/**
 * Class performing computation of structural alignment using the Combinatorial
 * Extensions algorithm.
 */
@ServiceProvider(service = CombinatorialExtensions.class)
public class CombinatorialExtensions {

    private Log log = new Log(CombinatorialExtensions.class);
    
    private int bufferSize;
    //CE specific variable
    private double[][] dmA;
    private double[][] dmB;
    private double[][] S;
    private AlignedFragmentPair[][] paths;
    private int indexAFP = -1; //index of best path in PATHS
    //CE specific cutoffs
    private final int winSize = 8; //size of AFP
    private final double D0 = 3.0; //heuristics 0
    private final double D1 = 4.0; //heuristics 1
    private final int MAX_KEPT = 20;
    private final int gapMax = 30; //max lenght of gap

    /**
     * Computes structural alignment between protein A and protein B using
     * Combinatorial Extensions algorithm
     *
     * @param coordsA protein A to be aligned (coordinates of alpha carbons)
     * @param coordsB protein A to be aligned (coordinates of alpha carbons)
     * @return alignment consisting of center of the masses of each protein and
     * rotation matrix of the protein B
     */
    public StructureAlignment align(Vector3f[] coordsA, Vector3f[] coordsB) {
        dmA = calcDM(coordsA);
        dmB = calcDM(coordsB);

        S = calcS();
        int smaller = dmA.length < dmB.length ? dmA.length : dmB.length;

        setBufferSize(0);
        paths = findPath();

        return findBest(coordsA, coordsB, getBufferSize(), smaller);
    }

    //getters and setters
    private int getBufferSize() {
        return bufferSize;
    }

    private void setBufferSize(int bufferSize) {
        this.bufferSize = bufferSize;
    }

    /**
     * Get best alignment path.
     *
     * @return best path
     */
    public AlignedFragmentPair[] getBestPath() {
        if (this.getAFPSize() == -1) {
            return null;
        }
        return paths[indexAFP];
    }

    /**
     * Get size of one fragment of AFP path
     *
     * @return size of AFP fragment
     */
    public int getAFPSize() {
        if (winSize < 0 || winSize > MAX_KEPT) {
            return -1;
        }
        return winSize;
    }

    /**
     * Computes distance between two atoms.
     *
     * @param v1 vector representing the position of first atom
     * @param v2 vector representing the position of second atom
     * @return distance
     */
    private float distance(Vector3f v1, Vector3f v2) {
        Vector3f v3 = new Vector3f();
        v3.x = v1.x - v2.x;
        v3.y = v1.y - v2.y;
        v3.z = v1.z - v2.z;
        return v3.length();
    }

    /**
     * Computes distance matrix.
     *
     * @param coords coordinates from which a distance matrix will be computed
     * @return distance matrix
     */
    private double[][] calcDM(Vector3f[] coords) {
        int len = coords.length;
        double[][] dm = new double[len][len]; //no need to allocation manually

        int row = 0, col = 0;
        for (row = 0; row < len; row++) {
            for (col = 0; col < len; col++) {
                dm[row][col] = distance(coords[row], coords[col]);  //modification
            }
        }
        return dm;
    }

    /**
     * Computes the similarity matrix.
     *
     * @return similarity matrix
     */
    private double[][] calcS() {

        double[][] d1 = dmA;
        double[][] d2 = dmB;
        int lenA = dmA.length;
        int lenB = dmB.length;

        // initialize the 2D similarity matrix
        double[][] _S = new double[lenA][lenB]; //no need to allocation manually

        double sumSize = (winSize - 1) * (winSize - 2) / 2.0;

        // This is where the magic of CE comes out.  In the similarity matrix,
        // for each i and j, the value of ceSIM[i][j] is how well the residues
        // i - i+winSize in protein A, match to residues j - j+winSize in protein
        // B.  A value of 0 means absolute match; a value >> 1 means bad match.

        int iA, iB, row, col;
        for (iA = 0; iA < lenA; iA++) {
            for (iB = 0; iB < lenB; iB++) {
                _S[iA][iB] = -1.0;
                if (iA > lenA - winSize || iB > lenB - winSize) {
                    continue;
                }

                double score = 0.0;

                // We always skip the calculation of the distance from THIS
                // residues, to the next residue.  This is a time-saving heur-
                // istic decision.  Almost all alpha carbon bonds of neighboring
                // residues is 3.8 Angstroms.  Due to entropy, S = -k ln pi * pi,
                // this tell us nothing, so it doesn't help so ignore it.


                for (row = 0; row < winSize - 2; row++) {
                    for (col = row + 2; col < winSize; col++) {
                        score += Math.abs(d1[iA + row][iA + col] - d2[iB + row][iB + col]);
                    }
                }
                _S[iA][iB] = score / sumSize;
            }
        }
        return _S;
    }

    /**
     * Combinatorial extensions algorithm. It uses the similarity matrix to
     * compute alignment paths.
     *
     * @return 20 best alignment paths, Afp[] = path, Afp[][] = array of paths
     */
    private AlignedFragmentPair[][] findPath() {
        double[][] dA = dmA;
        double[][] dB = dmB;
        int lenA = dmA.length;
        int lenB = dmB.length;

        // the best Path's score
        double bestPathScore = 1e6;  //million
        int bestPathLength = 0;

        // length of longest possible alignment
        int smaller = (lenA < lenB) ? lenA : lenB; //length of shorter selection will be length of path
        int winSum = (winSize - 1) * (winSize - 2) / 2;

        // BEST PATH, array of AFPs ERROR!
        AlignedFragmentPair[] bestPath = new AlignedFragmentPair[smaller]; //Afp[] bestPath = (path) malloc( sizeof(afp)*smaller );

        // index variable for below, reset pairs
        int i, j;
        for (i = 0; i < smaller; i++) {
            bestPath[i] = new AlignedFragmentPair(-1, -1);
        }

        //======================================================================
        // for storing the best 20 paths
        // init variables
        int bufferIndex = 0; //, bufferSize = 0;
        int[] lenBuffer = new int[MAX_KEPT];
        double[] scoreBuffer = new double[MAX_KEPT];

        AlignedFragmentPair[][] pathBuffer = new AlignedFragmentPair[MAX_KEPT][];


        for (i = 0; i < MAX_KEPT; i++) {
            // initialize the paths
            scoreBuffer[i] = 1e6;
            lenBuffer[i] = 0;
            pathBuffer[i] = null;
        }

        // winCache
        // this array stores a list of residues seen.  We use it to calculate the
        // total score of a path from 1..M and then add it to M+1..N.
        int[] winCache = new int[smaller];
        for (i = 0; i < smaller; i++) {
            winCache[i] = (i + 1) * i * winSize / 2 + (i + 1) * winSum;
        }

        // allScoreBuffer
        // this 2D array keeps track of all partial gapped scores
        double[][] allScoreBuffer = new double[smaller][gapMax * 2 + 1];
        for (i = 0; i < smaller; i++) {
            // initialize the ASB
            for (j = 0; j < gapMax * 2 + 1; j++) {
                allScoreBuffer[i][j] = 1e6;
            }
        }

        int[] tIndex = new int[smaller];
        int gapBestIndex = -1;

        //======================================================================
        // Start the search through the CE matrix.
        //
        int iA, iB; //iterators through protein A,B
        for (iA = 0; iA < lenA; iA++) {
            if (iA > lenA - winSize * (bestPathLength - 1)) {
                break;
            }

            for (iB = 0; iB < lenB; iB++) {
                if (S[iA][iB] >= D0) //HEURISTICS N.1, inapropriate
                {
                    continue;
                }

                if (S[iA][iB] == -1.0) //UNDEFINED
                {
                    continue;
                }

                if (iB > lenB - winSize * (bestPathLength - 1)) {
                    break;
                }

                //
                // Restart curPath here
                //
                AlignedFragmentPair[] curPath = new AlignedFragmentPair[smaller];

                for (i = 0; i < smaller; i++) {
                    curPath[i] = new AlignedFragmentPair(-1, -1);
                }
                curPath[0].first = iA;
                curPath[0].second = iB;
                int curPathLength = 1;
                tIndex[curPathLength - 1] = 0;
                double curTotalScore = 0.0;

                //
                // Check all possible paths starting from iA, iB
                //
                boolean done = false;
                while (!done) {
                    double gapBestScore = 1e6;
                    gapBestIndex = -1;

                    //
                    // Check all possible gaps [1..gapMax] from here
                    //
                    int g; //gap iterator
                    for (g = 0; g < (gapMax * 2) + 1; g++) {
                        int jA = curPath[curPathLength - 1].first + winSize;
                        int jB = curPath[curPathLength - 1].second + winSize;

                        if ((g + 1) % 2 == 0) { //(g even)
                            jA += (g + 1) / 2;
                        } else { // ( g odd )
                            jB += (g + 1) / 2;
                        }
                        //
                        // Following are three heuristics to ensure high quality
                        // long paths and make sure we don't run over the end of
                        // the S, matrix.

                        // 1st: If jA and jB are at the end of the matrix
                        if (jA > lenA - winSize - 1 || jB > lenB - winSize - 1) {
                            continue;
                        }
                        // 2nd: If this gapped octapeptide is bad, ignore it.
                        if (S[jA][jB] > D0) {
                            continue;
                        }
                        // 3rd: if too close to end, ignore it.
                        if (S[jA][jB] == -1.0) {
                            continue;
                        }

                        double curScore = 0.0;
                        int s;
                        //using score I, adding new AFP to path
                        //condition 6
                        for (s = 0; s < curPathLength; s++) {
                            curScore += Math.abs(dA[curPath[s].first][jA] - dB[curPath[s].second][jB]);
                            curScore += Math.abs(dA[curPath[s].first + (winSize - 1)][jA + (winSize - 1)]
                                    - dB[curPath[s].second + (winSize - 1)][jB + (winSize - 1)]);
                            int k;
                            for (k = 1; k < winSize - 1; k++) {
                                curScore += Math.abs(dA[curPath[s].first + k][jA + (winSize - 1) - k]
                                        - dB[curPath[s].second + k][jB + (winSize - 1) - k]);
                            }
                        }

                        curScore /= (double) winSize * (double) curPathLength;//divided by number of residues in path

                        if (curScore >= D1) {
                            continue;
                        }

                        // store GAPPED best
                        if (curScore < gapBestScore) {
                            curPath[curPathLength].first = jA;
                            curPath[curPathLength].second = jB;
                            gapBestScore = curScore;
                            gapBestIndex = g;
                            allScoreBuffer[curPathLength - 1][g] = curScore;
                        }
                    } /// ROF -- END GAP SEARCHING

                    //
                    // DONE GAPPING:
                    //

                    // calculate curTotalScore
                    curTotalScore = 0.0;
                    int jGap, gA, gB;
                    double score1 = 0.0, score2 = 0.0;

                    if (gapBestIndex != -1) {
                        jGap = (gapBestIndex + 1) / 2;
                        if ((gapBestIndex + 1) % 2 == 0) {
                            gA = curPath[curPathLength - 1].first + winSize + jGap;
                            gB = curPath[curPathLength - 1].second + winSize;
                        } else {
                            gA = curPath[curPathLength - 1].first + winSize;
                            gB = curPath[curPathLength - 1].second + winSize + jGap;
                        }

                        // perfect
                        score1 = (allScoreBuffer[curPathLength - 1][gapBestIndex] * winSize * curPathLength
                                + S[gA][gB] * winSum) / (winSize * curPathLength + winSum);

                        // perfect
                        score2 = ((curPathLength > 1 ? (allScoreBuffer[curPathLength - 2][tIndex[curPathLength - 1]])
                                : S[iA][iB])
                                * winCache[curPathLength - 1]
                                + score1 * (winCache[curPathLength] - winCache[curPathLength - 1]))
                                / winCache[curPathLength];

                        curTotalScore = score2;
                        // heuristic -- path is getting sloppy(ríedky), stop looking
                        //condition 11
                        if (curTotalScore >= D1) {
                            done = true;
                            gapBestIndex = -1;
                            break;
                        } else {
                            allScoreBuffer[curPathLength - 1][gapBestIndex] = curTotalScore;
                            tIndex[curPathLength] = gapBestIndex;
                            curPathLength++;
                        }
                    } else {
                        // if here, then there was no good gapped path
                        // so quit and restart from iA, iB+1
                        done = true;
                        curPathLength--;
                        break;
                    }


                    // test this gapped path against the best seen
                    // starting from iA, iB
                    //

                    // if our currently best gapped path from iA and iB is LONGER
                    // than the current best; or, it's equal length and the score's
                    // better, keep the new path.
                    if (curPathLength > bestPathLength
                            || (curPathLength == bestPathLength && curTotalScore < bestPathScore)) {
                        bestPathLength = curPathLength;
                        bestPathScore = curTotalScore;
                        // deep copy curPath
                        AlignedFragmentPair[] tempPath = new AlignedFragmentPair[smaller];

                        for (i = 0; i < smaller; i++) {
                            tempPath[i] = new AlignedFragmentPair();
                            tempPath[i].first = curPath[i].first;
                            tempPath[i].second = curPath[i].second;
                        }


                        bestPath = tempPath;
                    }
                } /// END WHILE

                //
                // At this point, we've found the best path starting at iA, iB.
                //
                if (bestPathLength > lenBuffer[bufferIndex]
                        || (bestPathLength == lenBuffer[bufferIndex]
                        && bestPathScore < scoreBuffer[bufferIndex])) {

                    // we're going to add an entry to the ring-buffer.
                    // Adjust maxSize values and curIndex accordingly.
                    bufferIndex = (bufferIndex == MAX_KEPT - 1) ? 0 : bufferIndex + 1;
                    bufferSize = (bufferSize < MAX_KEPT) ? bufferSize + 1 : MAX_KEPT;
                    AlignedFragmentPair[] pathCopy = new AlignedFragmentPair[smaller];

                    for (i = 0; i < smaller; i++) {
                        pathCopy[i] = new AlignedFragmentPair();
                        pathCopy[i].first = bestPath[i].first;
                        pathCopy[i].second = bestPath[i].second;
                    }

                    if (bufferIndex == 0 && bufferSize == MAX_KEPT) {
                        pathBuffer[MAX_KEPT - 1] = pathCopy;
                        scoreBuffer[MAX_KEPT - 1] = bestPathScore;
                        lenBuffer[MAX_KEPT - 1] = bestPathLength;
                    } else {
                        pathBuffer[bufferIndex - 1] = pathCopy;
                        scoreBuffer[bufferIndex - 1] = bestPathScore;
                        lenBuffer[bufferIndex - 1] = bestPathLength;
                    }
                }
            } // ROF -- end for iB
        } // ROF -- end for iA

        return pathBuffer;
    }

    /**
     * Filters through the results and finds the best alignment using Kabsch
     * algorithm to minimize RMSD JAMA library is used to matrix operations SVD
     * decomposition and determinant computation
     *
     * @param coordsA coordinates of protein A (alpha carbons)
     * @param coordsB coordinates of protein A (alpha carbons)
     * @param bufferSize
     * @param smaller length of the shorter protein
     * @return Alignment(center of masses, rotation)
     */
    private StructureAlignment findBest(Vector3f[] coordsA, Vector3f[] coordsB, int bufferSize, int smaller) {
        //keep the best values after each iteration
        double bestRMSD = 1e6;
        Matrix bestU = null;  //final rotation matrix

        double[] bestCOM1 = null; //center of mass of first molecule
        double[] bestCOM2 = null; //center of mass of second molecule

        int bestLen = 0;

        // loop through the buffer
        for (int o = 0; o < bufferSize; o++) {

            // grab the current path
            //matrix of smaller-rows and 3 columns (representing x,y,z coordinates)
            Matrix c1 = new Matrix(smaller, 3, 0.0);
            Matrix c2 = new Matrix(smaller, 3, 0.0);
            int curLen = 0;

            int j = 0;
            int it = 0;
            while (j < smaller) {

                // rebuild the coordinate lists for this path
                if (paths[o][j].first != -1) {
                    int k = 0;
                    while (k++ < winSize) {
                        double t1[] = {coordsA[paths[o][j].first + k].x, coordsA[paths[o][j].first + k].y, coordsA[paths[o][j].first + k].z};
                        double t2[] = {coordsB[paths[o][j].second + k].x, coordsB[paths[o][j].second + k].y, coordsB[paths[o][j].second + k].z};
                        for (int d = 0; d < 3; d++) { // d = number of dimensions (3)
                            c1.set(it, d, t1[d]);
                            c2.set(it, d, t2[d]);
                        }
                        it++;
                    }
                    j++;
                } else {
                    curLen = it;
                    break;
                }
            }

            //
            // m - number of points
            // n - number of dimensions
            //
            int m = curLen;
            int n = 3;

            //==========================================================================
            //
            // Superpose the two proteins
            // kabsch algorithm using rotation matrix
            //
            //==========================================================================

            // centers of mass for c1 and c2
            double[] c1COM = new double[3];
            double[] c2COM = new double[3];

            // Calc CsOM = center of mass
            for (int i = 0; i < m; i++) {
                for (j = 0; j < n; j++) //int j
                {
                    c1COM[j] += c1.get(i, j) / (double) m;
                    c2COM[j] += c2.get(i, j) / (double) m;
                }
            }

            // Move the two vectors to the origin to 0,0,0
            for (int i = 0; i < m; i++) {
                for (j = 0; j < n; j++) {
                    c1.set(i, j, c1.get(i, j) - c1COM[j]);
                    c2.set(i, j, c2.get(i, j) - c2COM[j]);
                }
            }

            //==========================================================================
            //
            // Calculate U and RMSD. Where U is rotation matrix
            // U = Wt * V, where Wt and V are NxN matrices from the SVD of
            // R, the correlation matrix between the two origin-based vector sets.
            //
            //==========================================================================

            // Calculate the initial residual, E0
            double E0 = 0.0;
            for (int i = 0; i < m; i++) {
                for (j = 0; j < n; j++) {
                    E0 += (c1.get(i, j) * c1.get(i, j))
                            + (c2.get(i, j) * c2.get(i, j));
                }
            }
            //
            // SVD is the SVD of the correlation matrix Xt*Y
            // R = c2' * c1 = W * S * Vt
            Matrix a = c2.transpose().times(c1);
            //System.out.println(a.getColumnDimension() + "x" + a.getRowDimension());
            SingularValueDecomposition svd = c2.transpose().times(c1).svd();


            // left singular vectors
            Matrix W;
            // diagonal matrix of singular values
            Matrix S1;
            // right singular vectors = transposed
            Matrix Vt;
            // singular values
            double[] sigmas;

            W = svd.getU();
            S1 = svd.getS();
            Vt = svd.getV();
            Vt = Vt.transpose();

            sigmas = svd.getSingularValues();

            //
            // Check any reflections before rotation of the points;
            // if det(W)*det(V) == -1 then we just reflect
            // the principal axis corresponding to the smallest eigenvalue by -1
            //

            LUDecomposition LU_Vt = new LUDecomposition(Vt);
            LUDecomposition LU_W = new LUDecomposition(W);

            if (LU_W.det() * LU_Vt.det() == -1) {
                // revese the smallest axes and last sigma
                S1.set(n - 1, n - 1, -S1.get(n - 1, n - 1));

                for (int i = 0; i < n; i++) {
                    W.set(n - 1, i, -W.get(n - 1, i));
                }

                sigmas[n - 1] = -sigmas[n - 1];
            }

            // calculate the rotation matrix, U.
            // U = W * Vt
            Matrix U = W.times(Vt);

            //
            // Rotate the points in the 2nd vector by U, thus solving the problem
            //
            c2 = c2.times(U);
            //
            // Now calculate the RMSD
            //
            double sig = 0.0;
            for (int i = 0; i < n; i++) {
                sig += sigmas[i];
            }

            double curRMSD = Math.sqrt(Math.abs((E0 - 2 * sig) / (double) m));

            //
            // Save the best alignment
            //
            if (curRMSD < bestRMSD || (curRMSD == bestRMSD && smaller > bestLen)) {
                bestU = U.copy();
                bestRMSD = curRMSD;
                bestLen = curLen;

                bestCOM1 = Arrays.copyOf(c1COM, c1COM.length);
                bestCOM2 = Arrays.copyOf(c2COM, c2COM.length);

                indexAFP = o;
            }
            o++;
        }

        //TODO: throw exception
        //System.out.println("RMSD is: " + bestRMSD);
        //System.out.println(bestLen + " alpha carbons have been aligned");
        if (bestRMSD == 1e6) {
            log.error("Best RMSD found was 1e6. Alignment failed");
        }

        //return center of mass of protein A, B
        //and rotation matrix
        return new StructureAlignment(bestCOM1, bestCOM2, bestU.getArray(), bestRMSD);
    }
    
}
