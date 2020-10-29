package cz.caver.controller.algorithm.mutagenesis;

import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;

/**
 * Backbone dependent strategy of picking up rotamers from library.
 *
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
public class DependentStrategy implements RotamerStrategy {

    /**
     * Rotamer library with all available rotamers.
     */
    private RotamerLibrary rotamerLibrary;
    /**
     * Currently processed rotamer type.
     */
    private RotamerType rotamerType;
    /**
     * Signed torsion angle phi in position residue: C_{i-1}-N_i-CA_i-C_i.
     */
    private float phi;
    /**
     * Signed torsion angle psi in position residue: N_i-CA_i-C_i-N_{i+1}.
     */
    private float psi;

    @Override
    public void setRotamerLibrary(RotamerLibrary rotamerLibrary) {
        this.rotamerLibrary = rotamerLibrary;
    }

    @Override
    public List<Rotamer> getRotamers(RotamerType rotamerType, Residue position, Map<String, Vector3f> atomPositions) {
        phi = computePhiAngleInResidue(position, atomPositions);
        psi = computePsiAngleInResidue(position, atomPositions);

        this.rotamerType = rotamerType;
        return getBilinearInterpolatedRotamers();
    }

    /**
     * It gathers nearest rotamers from library for given residue position and
     * bilineary interpolates them to some suitable rotamers. Nearest rotamer is
     * defined by its phi/psi angles.
     *
     * @return List of suitable rotamers for residue defined by psi and phi
     */
    private List<Rotamer> getBilinearInterpolatedRotamers() {
        List<Rotamer> rotamers = new ArrayList<>();

        float phiU = (float) Math.floor((((double) phi + 10) / 10)) * 10;
        float phiD = (float) Math.floor((((double) phi) / 10)) * 10;
        float psiU = (float) Math.floor((((double) psi + 10) / 10)) * 10;
        float psiD = (float) Math.floor((((double) psi) / 10)) * 10;

        List<Rotamer> A = getPhiPsiRotamers(phiD, psiD); // lower-lower
        List<Rotamer> B = getPhiPsiRotamers(phiD, psiU); // lower-upper
        List<Rotamer> C = getPhiPsiRotamers(phiU, psiD); // upper-lower
        List<Rotamer> D = getPhiPsiRotamers(phiU, psiU); // upper-upper

        for (int i = 0; i < A.size(); i++) {
            rotamers.add(combineRotamers(A.get(i), B.get(i), C.get(i), D.get(i)));
        }

        return rotamers;
    }

    /**
     * It builds new rotamer as bilinear interpolation of given four rotamers.
     *
     * @param A Given rotamer lower-lower
     * @param B Given rotamer lower-upper
     * @param C Given rotamer upper-lower
     * @param D Given rotamer upper-upper
     * @return Rotamer bilineary interpolated from rotamers A, B, C and D
     */
    private Rotamer combineRotamers(Rotamer A, Rotamer B, Rotamer C, Rotamer D) {
        DependentRotamer AA = (DependentRotamer) A;
        DependentRotamer BB = (DependentRotamer) B;
        DependentRotamer CC = (DependentRotamer) C;
        DependentRotamer DD = (DependentRotamer) D;

        DependentRotamer rotamer = new DependentRotamer(rotamerType);

        rotamer.setChis(new ArrayList<Float>());
        rotamer.setStandardDeviation(new ArrayList<Float>());

        for (int i = 0; i < A.getChis().size(); i++) {
            rotamer.getChis().add(bilinearInterpolation(AA.getPsi(), BB.getPsi(), psi,
                    AA.getPhi(), CC.getPhi(), phi,
                    AA.getChi(i), BB.getChi(i), CC.getChi(i), DD.getChi(i)));

            rotamer.getStandardDeviation().add(bilinearInterpolation(AA.getPsi(), BB.getPsi(), psi,
                    AA.getPhi(), CC.getPhi(), phi,
                    AA.getStandardDeviation(i), BB.getStandardDeviation(i), CC.getStandardDeviation(i), DD.getStandardDeviation(i)));
        }

        rotamer.setProbability(bilinearInterpolation(AA.getPsi(), BB.getPsi(), psi,
                AA.getPhi(), CC.getPhi(), phi,
                AA.getProbability(), BB.getProbability(), CC.getProbability(), DD.getProbability()));
        // TODO: nic jinyho asi nema smysl interpolovat ne? pak asi muzu zahodit ty data z knihoven - count, designation ...
        return rotamer;
    }

    /**
     * It interpolates value P from values Q11, Q21, Q12 and Q22 in graph:
     *
     * (phi) | y2 |-----Q12----R2---Q22 | | | | y |------|-----P | | | | | | | |
     * | y1 |-----Q11----R1---Q21 | | | | |_ _ _ | _ _ | _ _ | _ x1 x x2 (psi)
     *
     * @param x1 x-coord of values Q11 and Q12
     * @param x2 x-coord of values Q21 and Q22
     * @param x x-coord of values P, R1 and R2
     * @param y1 y-coord of values R1, Q11 and Q21
     * @param y2 y-coord of values R2, Q12 and Q22
     * @param y y-coord of values P
     * @param Q11 value of f(x1, y1)
     * @param Q21 value of f(x2, y1)
     * @param Q12 value of f(x1, y2)
     * @param Q22 value of f(x2, y2)
     * @return Bilinear interpolated value P = f(x,y)
     */
    private float bilinearInterpolation(float x1, float x2, float x,
            float y1, float y2, float y,
            float Q11, float Q21, float Q12, float Q22) {

        float R1 = linearInterpolation(x1, x2, x, Q11, Q21);
        float R2 = linearInterpolation(x1, x2, x, Q12, Q22);
        return linearInterpolation(y1, y2, y, R1, R2);
    }

    /**
     * This method computes linear interpolation of values Q11 in x1 and Q21 in
     * x2 in frac given by parameter x.
     *
     * x1 x x2 |----------|------| Q11 ? Q21
     *
     * @param x1 Coordination of Q11
     * @param x2 Coordination of Q21
     * @param x Coordination of interpolated values
     * @param Q11 value of f(x1)
     * @param Q21 value of f(x2)
     * @return Linear interpolated value P = f(x)
     */
    private float linearInterpolation(float x1, float x2, float x, float Q11, float Q21) {
        float value = ((x2 - x) / (x2 - x1)) * Q11 + ((x - x1) / (x2 - x1)) * Q21;
        return value;
    }

    /**
     * It gets rotamers from backbone dependent library with specified phi and
     * psi values.
     *
     * @param phi Torsion angle phi
     * @param psi Torsion angle psi
     * @return List of rotamers for given phi and psi
     */
    private List<Rotamer> getPhiPsiRotamers(float phi, float psi) {
        List<Rotamer> rotamers = new ArrayList<>();

        try {
            List<Rotamer> availableRotamers = rotamerLibrary.getRotamersOf(rotamerType);
            if (availableRotamers != null) {
                for (Rotamer r : availableRotamers) {
                    if (((DependentRotamer) r).getPhi() == phi) {
                        if (((DependentRotamer) r).getPsi() == psi) {
                            rotamers.add(r);
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return rotamers;
    }

    // TODO: co vratit, kdyz je to NC term? vracim nulu tedka.
    /**
     * This method computes \phi angle (C_{i-1}-N_i-CA_i-C_i) in given residue.
     *
     * @param residue Given residue
     * @return Signed phi angle, 0 if residue is N terminus
     */
    private float computePhiAngleInResidue(Residue residue, Map<String, Vector3f> atomPositions) {
        Atom N = residue.findAtom("N");
        Atom CA = residue.findAtom("CA");
        Atom C = residue.findAtom("C");
        Atom Cm = null;

        for (Residue res : residue.getChain().getResidues()) {
            if (res.getSequenceNumber() == residue.getSequenceNumber() - 1) {
                Cm = res.findAtom("C");
            }
        }

        if (Cm == null) {
            return 0.0f;
        } else {
            Vector3f pCm = Cm.getPosition();
            Vector3f pN = atomPositions.get(N.getName());
            Vector3f pCA = atomPositions.get(CA.getName());
            Vector3f pC = atomPositions.get(C.getName());
            return Mutation.getSignedChiAngle(pCm, pN, pCA, pC);
        }
    }

    /**
     * This method computes \psi angle (N_i-CA_i-C_i-N_{i+1}) in given residue.
     *
     * @param residue Given residue
     *
     * @return Signed psi angle, 0 if residue is C terminus
     */
    private float computePsiAngleInResidue(Residue residue, Map<String, Vector3f> atomPositions) {
        Atom N = residue.findAtom("N");
        Atom CA = residue.findAtom("CA");
        Atom C = residue.findAtom("C");
        Atom Np = null;

        for (Residue res : residue.getChain().getResidues()) {
            if (res.getSequenceNumber() == residue.getSequenceNumber() + 1) {
                Np = res.findAtom("N");
            }
        }

        if (Np == null) {
            return 0.0f;
        } else {
            Vector3f pN = atomPositions.get(N.getName());
            Vector3f pCA = atomPositions.get(CA.getName());
            Vector3f pC = atomPositions.get(C.getName());
            Vector3f pNp = Np.getPosition();
            return Mutation.getSignedChiAngle(pN, pCA, pC, pNp);
        }
    }
}
