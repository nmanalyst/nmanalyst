package com.caversoft.structure.algorithm.dssp;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.secondary.SecondaryStructure;
import com.caversoft.structure.secondary.SecondaryStructureElement;
import com.caversoft.structure.secondary.SecondaryStructureElementType;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Arrays;
import javax.vecmath.Vector3f;

/**
 * Old DSSP algorithm (probably Java port of C port of FORTRAN code).
 * 
 * @deprecated The algorithm does not work, e.g. for 2CA7.
 * Use <code>DSSP2</code> instead.
 */
// TODO optimize all, priority low:)
//@ServiceProvider(service = DSSP.class)
@Deprecated
public class DSSP {

    private final int MAXBRIDGE = 1000;
    private final int ORDER = 2;
    private final int MAXHIST = 30;
    private final int MAXSS = 300;
    private final int SETBITS = 32;
    private final int MAXATOM = 133000;
    private final double PIHALF = 1.570796;
    private final double PI = 3.141593;
    private final double TWOPI = 6.283185;
    private final double RADIAN = 57.29578;
    private final double RN = 1.65;
    private final double RCA = 1.87;
    private final double RC = 1.76;
    private final double RO = 1.4;
    private final double RSIDEATOM = 1.8;
    private final double RWATER = 1.4;
    private final double SSDIST = 3.0;
    private final double BREAKDIST = 2.5;
    private final double BUMPDIST = 1.0;
    private final double RESRAD = 10.0;
    private final double CADIST = 9.0;
    private final double DIST = 0.5;
    private final double MAXDIST = 10.0;
    private final double Q = (-27888.0);
    private final int HBLOW = (-9900);
    private final int HBHIGH = (-500);
    private final int MAXSIDEATOMS = 20;
    private final int NMAX = 20000;
    private char lastchain;
    private double[][] sidechain = new double[MAXATOM][4];
    private char[][][] ssbonds = new char[MAXSS][2][6];
    private Backbone[] chain = new Backbone[NMAX + 1];
    private int lchain;
    private Bridge[] bridgetable = new Bridge[MAXBRIDGE];
    private DataInputStream tapein;
    private LOC_Inputcoordinates V = new LOC_Inputcoordinates();
    private int lastresno;
    private char altrename;
    private int nss, nssintra, nssinter, nbridge;

    public DSSP() {
    }

    private void Checkdist(Backbone resinfo, LOC_Inputcoordinates LINK) {
        int i, j, FORLIM;

        i = 1;
        while (i <= resinfo.nsideatoms) {
            if (Distance(resinfo.ca, LINK.sidecoordinates[i - 1]) <= MAXDIST) {
                i++;
                continue;
            }
            // System.out.print(" !!! Residue ");
            Writeresidue(resinfo);
            // System.out.println(" has illegal sidechain atom named ");
            for (j = 0; j <= 3; j++) {
                //System.out.println(String.valueOf(LINK.sideatomnames[i - 1][j]));
            }
            //  System.out.println(".\n");
            //  System.out.println("     This atom will be ignored !!!\n\n");
            FORLIM = resinfo.nsideatoms;
            for (j = i + 1; j <= FORLIM; j++) {
                for (int k = 0; k < 4; k++) {
                    LINK.sideatomnames[j - 2][k] = LINK.sideatomnames[j - 1][k];
                }
                for (int k = 0; k < 4; k++) {
                    LINK.sidecoordinates[j - 2][k] = LINK.sidecoordinates[j - 1][k];
                }
            }
            resinfo.nsideatoms--;
        }
    }  /* Checkdist */


    private void Checksideatoms(DSSP.Backbone resinfo, DSSP.LOC_Inputcoordinates LINK) {

        int i, j;
        char c;

        /**
         *
         */
        Checkdist(resinfo, LINK);
        i = -1;
        c = resinfo.aa;
        if (c == 'G') {
            i = 0;
        }
        if (c == 'A') {
            i = 1;
        }
        if (c == 'S' || c == 'C') {
            i = 2;
        }
        if (c == 'P' || c == 'T' || c == 'V') {
            i = 3;
        }
        if (c == 'B' || c == 'M' || c == 'L' || c == 'I' || c == 'D' || c == 'N') {
            i = 4;
        }
        if (c == 'Z' || c == 'K' || c == 'Q' || c == 'E') {
            i = 5;
        }
        if (c == 'H') {
            i = 6;
        }
        if (c == 'F' || c == 'R') {
            i = 7;
        }
        if (c == 'Y') {
            i = 8;
        }
        if (c == 'W') {
            i = 10;
        }
        if (resinfo.nsideatoms < i) {
            //System.out.print(" !!! Residue ");
            //Writeresidue(resinfo);
            //System.out.print(" has " + String.valueOf(resinfo.nsideatoms) + "instead of expected ");
            //System.out.print(i + " sidechain atoms.\n");
            //System.out.print("     Calculated solvent accessibility refers to incomplete sidechain !!!\n\n");
        }
        if (i == -1 || resinfo.nsideatoms <= i) {
            return;
        }
        //System.out.print(" !!! Residue ");
        //Writeresidue(resinfo);
        //System.out.print(" has " + String.valueOf(resinfo.nsideatoms) + "instead of expected ");
        //System.out.print(i + " sidechain atoms.\n");
        //System.out.print("     last sidechain atom name is ");
        //for (j = 0; j <= 3; j++) {
        //    System.out.print(LINK.sideatomnames[resinfo.nsideatoms - 1][j]);
        //}
        //System.out.print("\n     calculated solvent accessibility includes extra atoms !!!\n\n");
    }

    private static double Dot(double[] x, double[] y) {
        return x[0] * y[0] + x[1] * y[1] + x[2] * y[2];
    }

    private double Cosangle(double[] v1, double[] v2, double[] v3, double[] v4) {
        double[] u = new double[4], v = new double[4];
        double x;

        u[0] = v1[0] - v2[0];
        u[1] = v1[1] - v2[1];
        u[2] = v1[2] - v2[2];

        v[0] = v3[0] - v4[0];
        v[1] = v3[1] - v4[1];
        v[2] = v3[2] - v4[2];

        x = Dot(u, u) * Dot(v, v);
        if (x > 0.0) {
            return (Dot(u, v) / Math.sqrt(x));
        } else {
            return 0.0;
        }
    }

    private double Dihedralangle(double[] v1, double[] v2, double[] v3, double[] v4) {
        /*CALCULATES TORSION ANGLE OF A SET OF 4 ATOMS V1-V2-V3-V4.
         DIHEDRALANGLE IS THE ANGLE BETWEEN THE PROJECTION OF
         V1-V2 AND THE PROJECTION OF V4-V3 ONTO A PLANE NORMAL TO
         BOND V2-V3.*/
        /**
         *
         */
        double Result, u, v;
        double[] v12 = new double[4], v43 = new double[4], x = new double[4], y = new double[4],
                z = new double[4], p = new double[4];


        v12[0] = v1[0] - v2[0];
        v12[1] = v1[1] - v2[1];
        v12[2] = v1[2] - v2[2];

        v43[0] = v3[0] - v4[0];
        v43[1] = v3[1] - v4[1];
        v43[2] = v3[2] - v4[2];

        z[0] = v2[0] - v3[0];
        z[1] = v2[1] - v3[1];
        z[2] = v2[2] - v3[2];

        p[0] = z[1] * v12[2] - v12[1] * z[2];
        p[1] = z[2] * v12[0] - v12[2] * z[0];
        p[2] = z[0] * v12[1] - v12[0] * z[1];

        x[0] = z[1] * v43[2] - v43[1] * z[2];
        x[1] = z[2] * v43[0] - v43[2] * z[0];
        x[2] = z[0] * v43[1] - v43[0] * z[1];

        y[0] = z[1] * x[2] - x[1] * z[2];
        y[1] = z[2] * x[0] - x[2] * z[0];
        y[2] = z[0] * x[1] - x[0] * z[1];
        u = Dot(x, x);
        v = Dot(y, y);
        Result = 360.0;
        if (u <= 0.0 || v <= 0.0) {
            return Result;
        }
        u = Dot(p, x) / Math.sqrt(u);
        v = Dot(p, y) / Math.sqrt(v);
        if (u != 0.0 || v != 0.0) {
            return (Atan2(v, u) * RADIAN);
        }
        return Result;
    }

    private double Atan2(double y, double x) {
        double z;

        if (x != 0.0) {
            z = Math.atan(y / x);
        } else if (y > 0.0) {
            z = PIHALF;
        } else if (y < 0.0) {
            z = -PIHALF;
        } else {
            z = TWOPI;
        }
        if (x >= 0.0) {
            return z;
        }
        if (y > 0.0) {
            z += PI;
        } else {
            z -= PI;
        }
        return z;
    }  /* Atan2 */


    private void Flagchirality() {

        int i;
        double ckap, skap;
        long FORLIM;
        Backbone WITH;

        FORLIM = lchain - 2;
        for (i = 2; i <= FORLIM; i++) {
            WITH = chain[i];
            if (Nochainbreak(i - 1, i + 2)) {
                WITH.alpha = Dihedralangle(chain[i - 1].ca, WITH.ca, chain[i + 1].ca,
                        chain[i + 2].ca);
                if (WITH.alpha < 0.0) {
                    WITH.ss[structures.chirality.ordinal() - structures.symbol.ordinal()] = '-';
                } else {
                    WITH.ss[structures.chirality.ordinal() - structures.symbol.ordinal()] = '+';
                }
            }
        }
        FORLIM = lchain - 2;
        for (i = 3; i <= FORLIM; i++) {
            WITH = chain[i];
            if (Nochainbreak(i - 2, i + 2)) {
                ckap = Cosangle(chain[i].ca, chain[i - 2].ca, chain[i + 2].ca,
                        chain[i].ca);
                skap = Math.sqrt(1.0 - ckap * ckap);
                WITH.kappa = RADIAN * Atan2(skap, ckap);
            }
        }
    }

    private boolean Testssbond(int i, int j) {
        boolean ssbond;
        int k;

        ssbond = false;
        k = 1;
        if (!(Nochainbreak(i, i) & Nochainbreak(j, j))) {
            return ssbond;
        }
        while (!(ssbond || k > nss)) {
            ssbond = ((!strncmp(chain[i].aaident, ssbonds[k - 1][0], 6, 0)
                    && !strncmp(chain[j].aaident, ssbonds[k - 1][1], 6, 0))
                    || (!strncmp(chain[i].aaident, ssbonds[k - 1][1], 6, 0)
                    && !strncmp(chain[j].aaident, ssbonds[k - 1][0], 6, 0)));
            k++;
        }
        return ssbond;
    }  /* Testssbond */


    private void Flagssbonds() {
        boolean ssbond;
        char cc;
        int i, j, ii, jj;
        double d;
        long FORLIM;
        Backbone WITH;
        long FORLIM1;

        /**
         *
         */
        nssintra = 0;
        nssinter = 0;
        cc = 'a' - 1;
        FORLIM = lchain - 2;
        for (i = 1; i <= FORLIM; i++) {
            if (chain[i].aa == 'C' && chain[i].nsideatoms > 1) {
                ii = chain[i].atompointer + 2;
                j = i + 1;
                do {
                    j++;
                    ssbond = false;
                    if (chain[j].nsideatoms > 1 && chain[j].aa == 'C') {
                        jj = chain[j].atompointer + 2;
                    } else {
                        jj = 0;
                    }
                    if (jj > 0) {
                        ssbond = (Distance(sidechain[ii - 1], sidechain[jj - 1]) < SSDIST);
                    }
                } while (!(ssbond || j == lchain));
                if (ssbond && (!Testssbond(i, j))) {
                    //   System.out.println(" !!! Additional ssbond found between ");
                    //   System.out.println("residues ");
                    Writeresidue(chain[i]);
                    //   System.out.println(" and ");
                    Writeresidue(chain[j]);
                    //   System.out.println(" !!!\n\n");
                }
            }
        }
        if (nss > 0) {
            FORLIM = lchain - 2;
            for (i = 1; i <= FORLIM; i++) {
                WITH = chain[i];
                if (WITH.aa == 'C') {
                    FORLIM1 = lchain;
                    for (j = i + 2; j <= FORLIM1; j++) {
                        if (chain[j].aa == 'C') {
                            if (Testssbond(i, j)) {
                                if (cc == 'z') {
                                    //           System.out.println(" !!! SS-bridge label restart at a !!!\n");
                                    cc = 'a' - 1;
                                }
                                cc++;
                                WITH.aa = cc;
                                chain[j].aa = cc;
                                if (Nochainbreak(i, j)) {
                                    nssintra++;
                                } else {
                                    nssinter++;
                                }
                                if (WITH.nsideatoms > 1) {
                                    if (chain[j].nsideatoms > 1) {
                                        jj = chain[j].atompointer + 2;
                                        ii = WITH.atompointer + 2;
                                        d = Distance(sidechain[ii - 1], sidechain[jj - 1]);
                                        if (d > SSDIST) {
                                            //                System.out.println(" !!! SS-bond distance is " + d + " between residues");
                                            Writeresidue(chain[i]);
                                            //                System.out.println(" and ");
                                            Writeresidue(chain[j]);
                                            //                System.out.println(" !!!\n\n");
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (nss != nssintra + nssinter) {
            //      System.out.println(" !!! Error in SSBOND data records !!!\n");
        }

    }

    private void Getresidue(char[] atomname, double[] coordinates, DSSP.LOC_Inputcoordinates LINK) {

        boolean hydrogenatom;

        hydrogenatom = ((atomname[0] == '9' || atomname[0] == '8'
                || atomname[0] == '7' || atomname[0] == '6'
                || atomname[0] == '5' || atomname[0] == '4'
                || atomname[0] == '3' || atomname[0] == '2'
                || atomname[0] == '1' || atomname[0] == '0'
                || atomname[0] == ' ')
                && (atomname[1] == 'D' || atomname[1] == 'H'));
        if (hydrogenatom) {
            LINK.hatoms++;
            return;
        }
        if (!strncmp(atomname, " N  ", 4, 0)) {
            LINK.nmissing = false;
            for (int i = 0; i < 4; i++) {
                LINK.resinfo.n[i] = coordinates[i];
            }
            LINK.resinfo.n[3] = RN;
            return;
        }
        if (!strncmp(atomname, " CA ", 4, 0)) {
            LINK.camissing = false;
            for (int i = 0; i < 4; i++) {
                LINK.resinfo.ca[i] = coordinates[i];
            }
            LINK.resinfo.ca[3] = RCA;
            return;
        }
        if (!strncmp(atomname, " C  ", 4, 0)) {
            LINK.cmissing = false;
            for (int i = 0; i < 4; i++) {
                LINK.resinfo.c[i] = coordinates[i];
            }
            LINK.resinfo.c[3] = RC;
            return;
        }
        if (!strncmp(atomname, " O  ", 4, 0)) {
            LINK.omissing = false;
            for (int i = 0; i < 4; i++) {
                LINK.resinfo.o[i] = coordinates[i];
            }
            LINK.resinfo.o[3] = RO;
            return;
        }
        if (LINK.resinfo.nsideatoms >= MAXSIDEATOMS) {
            return;
        }
        LINK.resinfo.nsideatoms++;
        for (int i = 0; i < 4; i++) {
            LINK.sidecoordinates[LINK.resinfo.nsideatoms - 1][i] = coordinates[i];
        }
        for (int i = 0; i < 4; i++) {
            LINK.sideatomnames[LINK.resinfo.nsideatoms - 1][i] = atomname[i];
        }
    }

    private void Putresidue(DSSP.LOC_Inputcoordinates LINK) {

        /* insert residue into protein chain */
        int i;
        boolean complete, superposed;
        long FORLIM;

        complete = !(LINK.nmissing || LINK.camissing || LINK.cmissing
                || LINK.omissing);
        /* EK: CHECK FOR INSERTION CODE BUG (LIKE 1AL4) */
        superposed = false;
        /* EK: IF iCODE FIELD IS NOT EMPTY AND BACKBONE IS COMPLETE */
        if (LINK.resinfo.aaident[4] != ' ' && complete) { /* EK: INSERTION CODE IS PRESENT, CHECK IF CURRENT RESIDUE IS SUPERIMPOSED
             ON ONE OF THE PREVIOUS ONES */
            for (i = lchain; i >= 0; i--) {
                if (Distance(chain[i].n, LINK.resinfo.n) < DIST
                        || Distance(chain[i].ca, LINK.resinfo.ca) < DIST
                        || Distance(chain[i].c, LINK.resinfo.c) < DIST) {
                    superposed = true;
                    //   System.out.println("  !!! Residue with insertion code ");
                    Writeresidue(LINK.resinfo);
                    //   System.out.println("\n is superposed on previous one and will be ignored !!!\n\n");
                    break;
                }
            }
        }
        if (!complete
                && strncmp(LINK.reszero.aaident, LINK.resinfo.aaident, 6, 0)
                && LINK.resinfo.aa != 'X') {
            //   System.out.println(" !!! Backbone incomplete for residue ");
            Writeresidue(LINK.resinfo);
            //   System.out.println("\n     residue will be ignored !!!\n\n");
        }

        /*MS if X has no Backbone it is no aminoacid!*/
        LINK.corelimit = (LINK.latom + LINK.resinfo.nsideatoms > MAXATOM
                || lchain > NMAX - 2);
        if (complete && !superposed && !LINK.corelimit) {
            Checksideatoms(LINK.resinfo, LINK);
            for (i = 0; i < 4; i++) {
                LINK.resinfo.h[i] = LINK.resinfo.n[i];
            }
            if (Nochainbreak(lchain, lchain)) {
                if (Distance(chain[lchain].c, LINK.resinfo.n) > BREAKDIST) { /* keep ! at LCHAIN */
                    /* CS Oct 1987 */
                    //System.out.println(" !!! Excessive C to N distance ");
                    //System.out.println(String.valueOf(Distance(chain[lchain].c, LINK.resinfo.n)) + " > "
                    //         + String.valueOf(BREAKDIST) + "\n");
                    //System.out.println("     before residue ");
                    //Writeresidue(LINK.resinfo);
                    //System.out.println(". chain break residue inserted !!!\n\n");
                    lchain++;
                }
            }
            if (Nochainbreak(lchain, lchain) && LINK.resinfo.aa != 'P') {
                LINK.dco = Distance(chain[lchain].c, chain[lchain].o);
                for (i = 0; i <= 2; i++) {
                    LINK.resinfo.h[i] = LINK.resinfo.n[i]
                            + (chain[lchain].c[i] - chain[lchain].o[i]) / LINK.dco;
                }
            }
            (lchain)++;
            chain[lchain] = LINK.resinfo;

            FORLIM = LINK.resinfo.nsideatoms;
            for (i = 0; i < FORLIM; i++) {
                for (int j = 0; j < 4; j++) {
                    sidechain[LINK.latom + i][j] = LINK.sidecoordinates[i][j];
                }
                sidechain[LINK.latom + i][3] = RSIDEATOM;
            }
            LINK.latom += LINK.resinfo.nsideatoms;
        }
        if (Nochainbreak(lchain, lchain) && !complete) {
            (lchain)++;
        }
        LINK.resinfo = LINK.reszero.myclone();
        LINK.nmissing = true;
        LINK.camissing = true;
        LINK.cmissing = true;
        LINK.omissing = true;
    }
    private int nextChar = -2;

    private boolean fileEnded() {
        if (nextChar == -1) {
            return true;
        } else {
            return false;
        }
    }

    private boolean endOfLine() {
        if (nextChar == '\n') {
            return true;
        } else {
            return false;
        }
    }

    private char getChar() {
        int c = 0;
        try {
            if (nextChar == -2) {
                c = tapein.read();
            } else {
                c = nextChar;
            }
            nextChar = tapein.read();
        } catch (IOException ex) {
        }
        return (char) c;
    }

    private static char Onelettercode(char[] aaa, LOC_Inputcoordinates LINK) {
        String aasymbol = "ARNDCEQGHILKMFPSTWYVBZXXXXXXXXXXXXXXXX--CCCCIPPPW-";
        char[] aminoacid = new char[150];
        String[] string = new String[5];
        int i, l, k;
        char a;

        // aasymbol = "ARNDCEQGHILKMFPSTWYVBZXXXXXXXXXXXXXXXX--CCCCIPPPW-";
        string[0] = "ALAARGASNASPCYSGLUGLNGLYHISILE";
        string[1] = "LEULYSMETPHEPROSERTHRTRPTYRVAL";
        string[2] = "ASXGLXACDALBALIABUAROBASBETHSE";
        string[3] = "HYPHYLORNPCASARTAUTHYUNKACEFOR";
        string[4] = "CYHCSHCSSCYXILUPRZPR0CPRTRYHOH";
        l = 0;
        for (k = 0; k <= 4; k++) {
            for (i = 0; i <= 29; i++) {
                l++;
                aminoacid[l - 1] = string[k].charAt(i);
            }
        }
        a = '-';
        i = 1;
        k = 1;
        while (k < 51 && a == '-') {
            if (aminoacid[i - 1] == aaa[0]) {
                if (aminoacid[i] == aaa[1]) {
                    if (aminoacid[i + 1] == aaa[2]) {
                        a = aasymbol.charAt(k - 1);
                    }
                }
            }
            i += 3;
            k++;
        }
        if (a == '-') /*MS Let's assume that anything is an aminoacid. */ {
            a = 'X';
        }
        return a;
    }

    private void Readcard(DSSP.cardcontents cardinfo, DSSP.LOC_Inputcoordinates LINK) {
        char c;
        char[] buff = new char[8];
        int k, l, m, n;
        char[] key = new char[6];
        cardinfo.art = cardtype.othercard;
        do {
            if (!fileEnded()) {
                key[0] = getChar();
                if (key[0] == '\n') {
                    key[0] = ' ';
                }
            }
        } while (!(Character.isUpperCase(key[0]) || fileEnded()));

        if (fileEnded()) {
            cardinfo.art = cardtype.endcard;
            return;
        }
        for (l = 1; l <= 5; l++) {
            if (!endOfLine()) {
                key[l] = getChar();
                if (key[l] == '\n') {
                    key[l] = ' ';
                }
            }
        }
        if (!strncmp(key, "HEADER", 6, 0)) {
            cardinfo.art = cardtype.headercard;
        }
        if (!strncmp(key, "COMPND", 6, 0)) {
            cardinfo.art = cardtype.compndcard;
        }
        if (!strncmp(key, "SOURCE", 6, 0)) {
            cardinfo.art = cardtype.sourcecard;
        }
        if (!strncmp(key, "AUTHOR", 6, 0)) {
            cardinfo.art = cardtype.authorcard;
        }
        if (!strncmp(key, "SSBOND", 6, 0)) {
            cardinfo.art = cardtype.ssbondcard;
        }
        if (!strncmp(key, "ATOM  ", 6, 0)) {
            cardinfo.art = cardtype.atomcard;
        }
        if (!strncmp(key, "HETATM", 6, 0)) /*MS Let's look also at HETATM's (e.g.: 1amt) */ {
            cardinfo.art = cardtype.atomcard;
        }
        if (!strncmp(key, "TER   ", 6, 0)) {
            cardinfo.art = cardtype.tercard;
        }
        if (!strncmp(key, "END   ", 6, 0)) {
            cardinfo.art = cardtype.endcard;
        }
        if (!strncmp(key, "MODEL ", 6, 0)) {
            //tutok bolo !=, v starom ==, opravujem
            if (lastchain == 0) {
                cardinfo.art = cardtype.endcard;
            } else {
                LINK.modelfound = true;
            }
        }
        if (!strncmp(key, "ENDMDL", 6, 0)) /*MS Terminate: read only one MODEL! */ {
            cardinfo.art = cardtype.endcard;
        }
        switch (cardinfo.art) {
            case headercard:
            case compndcard:
            case sourcecard:
            case authorcard:
                /* COPY FIELD ID */
                for (l = 0; l <= 5; l++) {
                    cardinfo.uu.z[l] = key[l];
                }
                /* FILL REST OF LINE WITH SPACES + DOT */
                for (l = 6; l <= 126; l++) {
                    cardinfo.uu.z[l] = ' ';
                }
                cardinfo.uu.z[127] = '.';
                /* READ FIELD CONTENT */
                if (cardinfo.art == cardtype.headercard) {
                    m = 66;
                } else {
                    m = 70;
                }
                for (l = 6; l < m; l++) {
                    if (!endOfLine()) {
                        cardinfo.uu.z[l] = getChar();
                        if (cardinfo.uu.z[l] == '\n') {
                            cardinfo.uu.z[l] = ' ';
                        }
                    }
                }
                break;

            case ssbondcard:
                for (l = 7; l <= 8; l++) {
                    c = getChar();
                    if (c == '\n') {
                        c = ' ';
                    }
                }
                for (k = 0; k <= 1; k++) {
                    for (l = 1; l <= 7; l++) {
                        c = getChar();
                        c = ' ';
                    }
                    cardinfo.uu.r[k][5] = getChar();
                    c = getChar();
                    if (cardinfo.uu.r[k][5] == '\n') {
                        cardinfo.uu.r[k][5] = ' ';
                    }
                    if (c == '\n') {
                        c = ' ';
                    }
                    /* minor modification suggested by Steven Sheriff */
                    for (l = 0; l <= 3; l++) {
                        cardinfo.uu.r[k][l] = getChar();
                        if (cardinfo.uu.r[k][l] == '\n') {
                            cardinfo.uu.r[k][l] = ' ';
                        }
                    }
                    if (endOfLine()) {
                        cardinfo.uu.r[k][4] = ' ';
                    } else {
                        cardinfo.uu.r[k][4] = getChar();
                        if (cardinfo.uu.r[k][4] == '\n') {
                            cardinfo.uu.r[k][4] = ' ';
                        }
                    }
                }
                /* end minor modification suggested by Steven Sheriff */
                break;

            case atomcard:
                /* SKIP ATOM NUMBER */
                for (l = 7; l <= 12; l++) {
                    c = getChar();
                }
                /* READ ATOM NAME */
                for (l = 0; l <= 3; l++) {
                    cardinfo.uu.u5.atomname[l] = getChar();
                    if (cardinfo.uu.u5.atomname[l] == '\n') {
                        cardinfo.uu.u5.atomname[l] = ' ';
                    }
                }
                /* READ ALTERNATE LOCATION INDICATOR */
                cardinfo.uu.u5.altloc = getChar();
                if (cardinfo.uu.u5.altloc == '\n') {
                    cardinfo.uu.u5.altloc = ' ';
                }
                /* READ AMINO ACID NAME */
                for (l = 0; l <= 2; l++) {
                    cardinfo.uu.u5.aaname[l] = getChar();
                    if (cardinfo.uu.u5.aaname[l] == '\n') {
                        cardinfo.uu.u5.aaname[l] = ' ';
                    }
                }
                cardinfo.uu.u5.aaname[3] = ' ';
                cardinfo.uu.u5.residuename = Onelettercode(cardinfo.uu.u5.aaname, LINK);
                getChar();
                /* READ CHAIN NAME */
                c = getChar();
                if (c == '\n') {
                    c = ' ';
                }
                if (c != lastchain) { /* EK: CHAIN NAME HAS CHANGED */
                    lastchain = c;
                    /* EK: RESET RESIDUE COUNTER AND ALTERNATE LOCATION RENAMING */
                    lastresno = -1;
                    altrename = 0;
                }
                cardinfo.uu.u5.reseqnum[5] = c;
                /* EK: READ RESIDUE NUMBER */
                for (l = 0; l <= 3; l++) {
                    cardinfo.uu.u5.reseqnum[l] = getChar();
                    if (cardinfo.uu.u5.reseqnum[l] == '\n') {
                        cardinfo.uu.u5.reseqnum[l] = ' ';
                    }
                }
                /* EK: CONVERT RESIDUE NUMBER TO INTEGER, STORED IN n */
                cardinfo.uu.u5.reseqnum[4] = 0;
                n = Integer.parseInt(new String(cardinfo.uu.u5.reseqnum).substring(0, 4).trim());
                /* EK: READ INSERTION CODE */
                c = getChar();
                if (c == '\n') {
                    c = ' ';
                }
                cardinfo.uu.u5.reseqnum[4] = c;
                /* EK: CHECK IF CURRENT RESIDUE NUMBER IS HIGHER THAN PREVIOUS ONE */
                c = cardinfo.uu.u5.altloc;
                if (n > lastresno) { /* EK: A RESIDUE WITH HIGHER NUMBER HAS BEEN FOUND */
                    lastresno = n;
                    /* EK: RENAME ALTERNATE LOCATION INDICATOR TO 'A' */
                    if (c > 'A' || (c > '1' && c <= '9')) {
                        altrename = c;
                    } else {
                        altrename = 0;
                    }
                }
                /* EK: RENAME IF NEEDED */
                if (c == altrename) {
                    cardinfo.uu.u5.altloc = 'A';
                }
                /* READ COORDINATES */

                getChar();
                getChar();
                getChar();

                for (l = 0; l <= 2; l++) {
                    buff[0] = getChar();
                    buff[1] = getChar();
                    buff[2] = getChar();
                    buff[3] = getChar();
                    buff[4] = getChar();
                    buff[5] = getChar();
                    buff[6] = getChar();
                    buff[7] = getChar();
                    String s = String.copyValueOf(buff);
                    cardinfo.uu.u5.coordinates[l] = Double.parseDouble(s);
                    //cardinfo.uu.u5.coordinates[l] = tapein.readDouble();
                }

                break;

            case tercard:
            case endcard:
            case othercard:
                /* blank case */
                break;
        }
        while (getChar() != '\n') {
        }
        // fscanf(tapein, "%*[^\n]");
//  getChar();
    }

    private class cardcontents {

        private class UU {

            char[] z = new char[128];
            char[][] r = new char[2][6];
            char ch;
            U5 u5 = new U5();

            private class U5 {

                char[] atomname = new char[4];
                char[] aaname = new char[4];
                char altloc, residuename;
                char[] reseqnum = new char[6];
                double[] coordinates = new double[4];
            }
        }
        UU uu = new UU();
        cardtype art;
    }

    private enum bridgetyp {

        parallel, antiparallel, nobridge
    }

    private enum cardtype {

        headercard, compndcard, sourcecard, authorcard, ssbondcard, atomcard,
        tercard, endcard, othercard
    }

    private class Bridge {

        char sheetname, laddername;
        bridgetyp btyp;
        long[] linkset = new long[MAXBRIDGE / 32 + 2];
        long ib, ie, jb, je, from, towards;
    }

    private enum structures {

        symbol, turn3, turn4, turn5, bend, chirality, beta1, beta2
    }

    private class HydrogenBond {

        long residue, energy;

        public HydrogenBond myclone2() {
            HydrogenBond bond = new HydrogenBond();
            bond.residue = residue;
            bond.energy = energy;
            return bond;
        }
    }

    private class Backbone {

        char[] aaident = new char[6];
        char sheetlabel, aa;
        char[] threelettercode = new char[6];
        char[] ss = new char[8];
        long[] partner = new long[2];
        long access;
        double alpha, kappa;
        HydrogenBond[] acceptor = new HydrogenBond[2];
        HydrogenBond[] donor = new HydrogenBond[2];
        double[] boxmin = new double[4];   /* minimun of a box around the residue */

        double[] boxmax = new double[4];   /* maximum of a box around the residue */

        double[] h = new double[4], n = new double[4], ca = new double[4], c = new double[4], o = new double[4];
        int atompointer, nsideatoms;

        private Backbone() {
            for (int i = 0; i < 2; i++) {
                acceptor[i] = new HydrogenBond();
                donor[i] = new HydrogenBond();
            }
        }

        public Backbone myclone() {
            Backbone b = new Backbone();
            b.aaident = aaident.clone();
            b.sheetlabel = sheetlabel;
            b.aa = aa;
            b.threelettercode = threelettercode.clone();
            b.ss = ss.clone();
            b.partner = partner.clone();
            b.access = access;
            b.alpha = alpha;
            b.kappa = kappa;
            b.boxmin = boxmin.clone();
            b.boxmax = boxmax.clone();
            b.h = h.clone();
            b.n = n.clone();
            b.ca = ca.clone();
            b.c = c.clone();
            b.o = o.clone();
            b.atompointer = atompointer;
            b.nsideatoms = nsideatoms;
            for (int i = 0; i < acceptor.length; i++) {
                b.acceptor[i].energy = acceptor[i].energy;
                b.acceptor[i].residue = acceptor[i].residue;
            }

            for (int i = 0; i < donor.length; i++) {
                b.donor[i].energy = donor[i].energy;
                b.donor[i].residue = donor[i].residue;
            }
            return b;
        }
    }

    private class LOC_Inputcoordinates {
        //int lchain;

        int latom, hatoms;
        boolean nmissing, camissing, cmissing, omissing;
        boolean modelfound;
        /*MS Flag to indicate that a MODEL line has been found. */
        boolean corelimit;
        double[][] sidecoordinates = new double[MAXSIDEATOMS][4];
        double dco;
        char[][] sideatomnames = new char[MAXSIDEATOMS][4];
        Backbone reszero = new Backbone(), resinfo = new Backbone();
    }

    private class LOC_Sheet {

        long[] ladderset = new long[MAXBRIDGE / 32 + 2];
        long[] sheetset = new long[MAXBRIDGE / 32 + 2];
    };

    private long[] P_addset(long[] s, long val) /* s := s + [val] */ {
        long[] sbase = s;
        long bit, size;
        bit = val % SETBITS;
        val /= SETBITS;
        size = s[0];

        int i = 0;
        if (++val > size) {
            i += size;
            //s += size;
            while (val > size) {
                s[++i] = 0;
                size++;
            }

            sbase[0] = size;
        } else {
            i += val;
        }

        s[i] |= 1 << bit;
        return sbase;
    }

    private long[] P_expset(long[] d, long s) /* d := s */ {
        if (s != 0) {
            d[1] = s;
            d[0] = 1;
        } else {
            d[0] = 0;
        }
        return d;
    }

    private boolean P_inset(long val, long[] s) /* val IN s */ {
        long bit;
        bit = val % SETBITS;
        val /= SETBITS;
        int i = 0;
        //if (val < s[0] && ((1<<bit) & s[(int)(1+val)]) != 0) //OPRAVA
        if (val < s[i++] && ((1 << bit) & s[(int) (i + val)]) != 0) {
            return true;
        }
        return false;
    }

    private void Flagsymbol() {
        /* FLAGS ALPHA HELICES AND TURNS IN SYMBOL COLUMN */
        int i, j, k;
        char cc;
        long[] nhset = new long[9];
        int turn;
        boolean empty;
        long FORLIM;
        Backbone WITH;

        P_addset(P_expset(nhset, 0), '>');
        P_addset(nhset, 'X');
        FORLIM = lchain - 4;
        for (i = 2; i <= FORLIM; i++) {
            if (P_inset(chain[i - 1].ss[structures.turn4.ordinal() - structures.symbol.ordinal()], nhset)
                    && P_inset(chain[i].ss[structures.turn4.ordinal() - structures.symbol.ordinal()], nhset)) {
                for (j = i; j <= i + 3; j++) {
                    chain[j].ss[0] = 'H';
                }
            }
        }
        FORLIM = lchain - 3;
        for (i = 2; i <= FORLIM; i++) {
            if (P_inset(chain[i - 1].ss[structures.turn3.ordinal() - structures.symbol.ordinal()], nhset)
                    && P_inset(chain[i].ss[structures.turn3.ordinal() - structures.symbol.ordinal()], nhset)) {
                empty = true;
                for (j = i; j <= i + 2; j++) {
                    WITH = chain[j];
                    if (WITH.ss[0] != 'G' && WITH.ss[0] != ' ') {
                        empty = false;
                    }
                }
                if (empty) {
                    for (j = i; j <= i + 2; j++) {
                        chain[j].ss[0] = 'G';
                    }
                }
            }
        }
        FORLIM = lchain - 5;
        for (i = 2; i <= FORLIM; i++) {
            if (P_inset(chain[i - 1].ss[structures.turn5.ordinal() - structures.symbol.ordinal()], nhset)
                    && P_inset(chain[i].ss[structures.turn5.ordinal() - structures.symbol.ordinal()], nhset)) {
                empty = true;
                for (j = i; j <= i + 4; j++) {
                    WITH = chain[j];
                    if (WITH.ss[0] != 'I' && WITH.ss[0] != ' ') {
                        empty = false;
                    }
                }
                if (empty) {
                    for (j = i; j <= i + 4; j++) {
                        chain[j].ss[0] = 'I';
                    }
                }
            }
        }
        FORLIM = lchain;
        for (i = 2; i < FORLIM; i++) {
            WITH = chain[i];
            if (WITH.ss[0] == ' ') {
                cc = ' ';
                j = 1;
                for (turn = structures.turn3.ordinal(); turn <= structures.turn5.ordinal(); turn++) {
                    j++;
                    for (k = 1; k <= j; k++) {
                        if (i > k) {
                            if (P_inset(chain[i - k].ss[turn - structures.symbol.ordinal()], nhset)) {
                                cc = 'T';
                            }
                        }
                    }
                }
                if (cc == ' ') {
                    cc = WITH.ss[structures.bend.ordinal() - structures.symbol.ordinal()];
                }
                WITH.ss[0] = cc;
            }
        }
    }  /* Flagsymbol */


    private boolean Nochainbreak(long i, long j) {
        int k;
        boolean test;

        test = (i >= 1 && j <= NMAX && i <= j);
        k = (int) i;
        while (test && k <= j) {
            if (chain[k].aa == '!') {
                test = false;
            } else {
                k++;
            }
        }
        return test;
    }  /* Nochainbreak */


    private boolean Testbond(long i, long j) {
        /* TESTBOND IS TRUE IF I IS DONOR[=NH] TO J, OTHERWISE FALSE */
        Backbone WITH;

        WITH = chain[(int) i];
        return ((WITH.acceptor[0].residue == j && WITH.acceptor[0].energy < HBHIGH)
                || (WITH.acceptor[1].residue == j && WITH.acceptor[1].energy < HBHIGH));
    }  /* Testbond */


    private void Flagturn() {
        int i, j, k;
        int turn;
        char cc;
        long FORLIM1;
        Backbone WITH;

        /**
         *
         */
        k = 2;
        cc = '2';
        for (turn = structures.turn3.ordinal(); turn <= structures.turn5.ordinal(); turn++) {
            k++;
            cc++;
            FORLIM1 = lchain - k;
            for (i = 1; i <= FORLIM1; i++) {
                if (Nochainbreak(i, i + k)) {
                    if (Testbond(i + k, i)) {
                        chain[i + k].ss[turn - structures.symbol.ordinal()] = '<';
                        for (j = 1; j < k; j++) {
                            WITH = chain[i + j];
                            if (WITH.ss[turn - structures.symbol.ordinal()] == ' ') {
                                WITH.ss[turn - structures.symbol.ordinal()] = cc;
                            }
                        }
                        WITH = chain[i];
                        if (WITH.ss[turn - structures.symbol.ordinal()] == '<') {
                            WITH.ss[turn - structures.symbol.ordinal()] = 'X';
                        } else {
                            WITH.ss[turn - structures.symbol.ordinal()] = '>';
                        }
                    }
                }
            }
        }
        FORLIM1 = lchain;
        for (i = 1; i <= FORLIM1; i++) {
            WITH = chain[i];
            if (WITH.kappa != 360.0 && WITH.kappa > 70.0) {
                WITH.ss[structures.bend.ordinal() - structures.symbol.ordinal()] = 'S';
            }
        }
        Flagsymbol();
    }  /* Flagturn */


    private void Testbridge(long i) {
        long j1, j2, j;
        bridgetyp b;

        /**
         *
         */
        j1 = 0;
        j2 = 0;
        j = i + 3;
        if (!Nochainbreak(i - 1, i + 1)) {
            return;
        }
        while (j2 == 0 && j < lchain) {
            if (Nochainbreak(j - 1, j + 1)) {
                if ((Testbond(i + 1, j) & Testbond(j, i - 1))
                        | (Testbond(j + 1, i) & Testbond(i, j - 1))) {
                    b = bridgetyp.parallel;
                } else if ((Testbond(i + 1, j - 1) & Testbond(j + 1, i - 1))
                        | (Testbond(j, i) & Testbond(i, j))) {
                    b = bridgetyp.antiparallel;
                } else {
                    b = bridgetyp.nobridge;
                }
                if (b != bridgetyp.nobridge) {
                    if (j1 == 0) {
                        j1 = j;
                        Ladder(i, j, b);
                    } else if (j != j1) {
                        j2 = j;
                        Ladder(i, j, b);
                    }
                }
            }
            j++;
        }
    }  /* Testbridge */


    private void Ladder(long i, long j, bridgetyp b) {
        int k;
        boolean found;
        Bridge WITH;

        found = false;
        k = 1;
        if (b == bridgetyp.nobridge || i >= j) {
            return;
        }
        do {
            WITH = bridgetable[k - 1];
            if (WITH.ib == 0) {
                WITH.ib = i;
                WITH.ie = i;
                WITH.jb = j;
                WITH.je = j;
                WITH.from = 0;
                WITH.towards = 0;
                WITH.btyp = b;
                nbridge++;
                found = true;
            } else {
                found = (WITH.btyp == b && i == WITH.ie + 1) & Nochainbreak(WITH.ie,
                        i) & (((j == WITH.je + 1 && b == bridgetyp.parallel)
                        & Nochainbreak(WITH.je, j)) | ((j == WITH.jb - 1
                        && b == bridgetyp.antiparallel) & Nochainbreak(j, WITH.jb)));
                if (found) {
                    WITH.ie++;
                    if (b == bridgetyp.parallel) {
                        WITH.je++;
                    } else {
                        WITH.jb--;
                    }
                } else {
                    k++;
                    if (k > MAXBRIDGE) {
                        //           System.out.println(" !!! Bridgetable overflow !!!");
                        System.exit(1);
                    }
                }
            }
        } while (!found);   /* Ladder */
    }

    private void FlagHydrogenBonds() {
        int i, j;
        long FORLIM;
        Backbone WITH;
        long FORLIM1;

        /**
         *
         */
        FORLIM = lchain;
        for (i = 1; i <= FORLIM; i++) {
            if (Nochainbreak(i, i)) {
                WITH = chain[i];
                FORLIM1 = lchain;
                for (j = i + 1; j <= FORLIM1; j++) {
                    if (Nochainbreak(j, j)) {
                        if (Distance(WITH.ca, chain[j].ca) < CADIST) {
                            Setbonds(i, j);
                            if (j != i + 1) {
                                Setbonds(j, i);
                            }
                        }
                    }
                }
            }
        }
    }  /* FlagHydrogenBonds */


    private void Setbonds(long i, long j) {
        /*I IS NH, J IS CO*/
        HydrogenBond hb = new HydrogenBond();

        hb.energy = Bondenergy(i, j);
        hb.residue = j;
        /* CO(J) IS ACCEPTOR OF NH(I) */
        Updatebonds(chain[(int) i].acceptor, hb);
        hb.residue = i;
        Updatebonds(chain[(int) j].donor, hb);
    }  /* Setbond */


    private void Updatebonds(HydrogenBond[] b, HydrogenBond hb) {
        if (hb.energy < b[0].energy) {
            b[1] = b[0].myclone2();
            b[0] = hb.myclone2();
        } else if (hb.energy < b[1].energy) {
            b[1] = hb.myclone2();
        }
    }  /* Updatebonds */


    private long Bondenergy(long i, long j) {
        /*RESIDUE I IS DONOR[=NH],J IS ACCEPTOR[=CO] OF THE PROTON IN THE
         HYDROGEN BOND. THE BONDENERGY IS IN CAL/MOL */
        double dho, dhc, dnc, dno;
        long hbe;
        Backbone WITH = new Backbone();

        hbe = 0;
        WITH = chain[(int) i];
        if (WITH.aa == 'P') {
            return hbe;
        }
        dho = Distance(WITH.h, chain[(int) j].o);
        dhc = Distance(WITH.h, chain[(int) j].c);
        dnc = Distance(WITH.n, chain[(int) j].c);
        dno = Distance(WITH.n, chain[(int) j].o);
        if (dho < DIST || dhc < DIST || dnc < DIST || dno < DIST) {
            hbe = HBLOW;
        } else {
            hbe = (long) Math.floor(Q / dho - Q / dhc + Q / dnc - Q / dno + 0.5);
        }
        if (hbe > HBLOW) {
            return hbe;
        }
        //     System.out.println(" !!! Contact between residues ");
        Writeresidue(chain[(int) i]);
        //     System.out.println(" and ");
        Writeresidue(chain[(int) j]);
        //     System.out.println("  too close !!!");
        hbe = HBLOW;
        return hbe;
    }  /* Bondenergy */


    private void Writeresidue(Backbone res) {
        int i;

        for (i = 0; i <= 3; i++) {
            //       System.out.print(res.threelettercode[i]);
        }
        for (i = 0; i <= 5; i++) {
            //       System.out.print(res.aaident[i]);
        }
    }  /* Writeresidue */


    private double Distance(double[] u, double[] v) {
        return Math.sqrt(Distsq(u, v));
    }

    private double Distsq(double[] u, double[] v) {
        return (u[0] - v[0]) * (u[0] - v[0])
                + (u[1] - v[1]) * (u[1] - v[1])
                + (u[2] - v[2]) * (u[2] - v[2]);
    }

    private void Flagbridge() {
        int i;
        long FORLIM;

        /**
         *
         */
        for (i = 0; i < MAXBRIDGE; i++) {
            bridgetable[i] = new Bridge();
            bridgetable[i].ib = 0;
            bridgetable[i].ie = 0;
            bridgetable[i].jb = 0;
            bridgetable[i].je = 0;
            bridgetable[i].btyp = bridgetyp.nobridge;
        }
        nbridge = 0;
        FORLIM = lchain;
        for (i = 2; i < FORLIM; i++) {
            Testbridge(i);
        }
        if (nbridge <= 0) {
            return;
        }
        Extendladder();
        Sheet();
        Markstrands();
    }  /* Flagbridge */


    private boolean P_setequal(long[] s1, long[] s2) /* s1 = s2 */ {
        int i = 0;
        int j = 0;
        long size = s1[i++];
        if (s2[j++] != size) {
            return false;
        }
        while (--size >= 0) {
            if (s1[i++] != s2[j++]) {
                return false;
            }
        }
        return true;
    }

    private void Markstrands() {
        int i, j, l;
        long ib0, ie0, jb0, je0;
        int beta, betai, betaj;
        long[][] iset = new long[structures.beta2.ordinal() - structures.beta1.ordinal() + 1][9];
        long[][] jset = new long[structures.beta2.ordinal() - structures.beta1.ordinal() + 1][9];
        char cc;
        long FORLIM, FORLIM1;
        Bridge WITH;
        Backbone WITH1;
        long[] SET1 = new long[3];
        long[] SET2 = new long[3];

        FORLIM = nbridge;
        for (i = 1; i <= FORLIM; i++) {
            if (bridgetable[i - 1].from == 0) {
                j = i;
                for (beta = structures.beta1.ordinal();
                        beta <= structures.beta2.ordinal();
                        beta++) {
                    P_expset(iset[beta - structures.beta1.ordinal()], 0);
                    P_expset(jset[beta - structures.beta1.ordinal()], 0);
                }
                ib0 = lchain;
                ie0 = 0;
                jb0 = lchain;
                je0 = 0;
                do {
                    WITH = bridgetable[j - 1];
                    FORLIM1 = WITH.ie;
                    for (l = (int) WITH.ib; l <= FORLIM1; l++) {
                        WITH1 = chain[l];
                        for (beta = structures.beta1.ordinal();
                                beta <= structures.beta2.ordinal();
                                beta++) {
                            P_addset(iset[beta - structures.beta1.ordinal()],
                                    WITH1.ss[beta - structures.symbol.ordinal()]);
                        }
                    }
                    FORLIM1 = WITH.je;
                    for (l = (int) WITH.jb; l <= FORLIM1; l++) {
                        WITH1 = chain[l];
                        for (beta = structures.beta1.ordinal();
                                beta <= structures.beta2.ordinal();
                                beta++) {
                            P_addset(jset[beta - structures.beta1.ordinal()],
                                    WITH1.ss[beta - structures.symbol.ordinal()]);
                        }
                    }
                    if (WITH.ib < ib0) {
                        ib0 = WITH.ib;
                    }
                    if (WITH.ie > ie0) {
                        ie0 = WITH.ie;
                    }
                    if (WITH.jb < jb0) {
                        jb0 = WITH.jb;
                    }
                    if (WITH.je > je0) {
                        je0 = WITH.je;
                    }
                    j = (int) WITH.towards;
                } while (j != 0);
                j = i;
                if (P_setequal(iset[0], P_addset(P_expset(SET1, 0), ' '))) {
                    betai = structures.beta1.ordinal();
                } else {
                    betai = structures.beta2.ordinal();
                }
                if (P_setequal(jset[0], P_addset(P_expset(SET1, 0), ' '))) {
                    betaj = structures.beta1.ordinal();
                } else {
                    betaj = structures.beta2.ordinal();
                }
                if ((!P_setequal(iset[betai - structures.beta1.ordinal()],
                        P_addset(P_expset(SET1, 0), ' ')))
                        | (!P_setequal(jset[betaj - structures.beta1.ordinal()],
                        P_addset(P_expset(SET2, 0), ' ')))) {
                    //            System.out.println(" !!! Strand column overwritten !!!");
                }
                do {
                    WITH = bridgetable[j - 1];
                    FORLIM1 = WITH.ie;
                    for (l = (int) WITH.ib; l <= FORLIM1; l++) {
                        WITH1 = chain[l];
                        WITH1.ss[betai - structures.symbol.ordinal()] = WITH.laddername;
                        if (WITH.btyp == bridgetyp.parallel) {
                            WITH1.partner[betai - structures.beta1.ordinal()] = WITH.jb + l - WITH.ib;
                        } else {
                            WITH1.partner[betai - structures.beta1.ordinal()] = WITH.je - l + WITH.ib;
                        }
                    }
                    FORLIM1 = WITH.je;
                    for (l = (int) WITH.jb; l <= FORLIM1; l++) {
                        WITH1 = chain[l];
                        WITH1.ss[betaj - structures.symbol.ordinal()] = WITH.laddername;
                        if (WITH.btyp == bridgetyp.parallel) {
                            WITH1.partner[betaj - structures.beta1.ordinal()] = WITH.ib + l - WITH.jb;
                        } else {
                            WITH1.partner[betaj - structures.beta1.ordinal()] = WITH.ie - l + WITH.jb;
                        }
                    }
                    j = (int) WITH.towards;
                } while (j != 0);
                if (ib0 == ie0) {
                    cc = 'B';
                } else {
                    cc = 'E';
                }
                for (j = (int) ib0; j <= ie0; j++) {
                    WITH1 = chain[j];
                    if (WITH1.ss[0] != 'E') {
                        WITH1.ss[0] = cc;
                    }
                }
                for (j = (int) jb0; j <= je0; j++) {
                    WITH1 = chain[j];
                    if (WITH1.ss[0] != 'E') {
                        WITH1.ss[0] = cc;
                    }
                }
            }
        }
        FORLIM = nbridge;
        for (j = 0; j < FORLIM; j++) {
            WITH = bridgetable[j];
            FORLIM1 = WITH.ie;
            for (l = (int) WITH.ib; l <= FORLIM1; l++) {
                chain[l].sheetlabel = WITH.sheetname;
            }
            FORLIM1 = WITH.je;
            for (l = (int) WITH.jb; l <= FORLIM1; l++) {
                chain[l].sheetlabel = WITH.sheetname;
            }
        }
    }  /* Markstrands */


    private void Sheet() {
        LOC_Sheet VV = new LOC_Sheet();
        int i, j;
        long asci;
        char ccs;
        long FORLIM;
        Bridge WITH;

        /**
         *
         */
        P_expset(VV.ladderset, 0);
        FORLIM = nbridge;
        for (i = 1; i <= FORLIM; i++) {
            P_addset(VV.ladderset, i);
        }
        ccs = 'A' - 1;
        asci = 64;
        while (VV.ladderset[0] != 0) {
            ccs++;
            if (ccs == 'Z' + 1) /* continue with lowercase (don't use []\_')*/ {
                ccs = 'a';
            }
            if (ccs > 'z') {
                //            System.out.println(" !!! Sheet label restart at A !!!");
                ccs = 'A';
            }
            Findsheet(VV);
            FORLIM = nbridge;
            for (i = 1; i <= FORLIM; i++) {
                WITH = bridgetable[i - 1];
                if (P_inset(i, VV.sheetset) && WITH.from == 0) {
                    if (asci == 90) {
                        //                  System.out.println(" !!! Strand label restart at A !!!");
                        asci = 64;
                    }
                    asci++;
                    if (WITH.btyp == bridgetyp.parallel) {
                        WITH.laddername = (char) (asci + 32);
                    } else {
                        WITH.laddername = (char) asci;
                    }
                    WITH.sheetname = ccs;
                    P_setcpy(WITH.linkset, VV.sheetset);
                    j = (int) WITH.towards;
                    while (j != 0) {
                        bridgetable[j - 1].laddername = WITH.laddername;
                        bridgetable[j - 1].sheetname = WITH.sheetname;
                        P_setcpy(bridgetable[j - 1].linkset, VV.sheetset);
                        j = (int) bridgetable[j - 1].towards;
                    }
                }
            }
        }
    }  /* Sheet */


    private void Findsheet(LOC_Sheet LINK) {
        int l1, l2;
        boolean finish;
        long FORLIM, FORLIM1;

        /**
         *
         */
        P_expset(LINK.sheetset, 0);
        l1 = 0;
        if (LINK.ladderset[0] != 0) {
            do {
                l1++;
            } while (!P_inset(l1, LINK.ladderset));
        }
        if (l1 > 0) {
            P_setcpy(LINK.sheetset, bridgetable[l1 - 1].linkset);
        }
        if (l1 <= 0) {
            return;
        }
        do {
            finish = true;
            FORLIM = nbridge;
            for (l1 = 1; l1 <= FORLIM; l1++) {
                if (P_inset(l1, LINK.sheetset)) {
                    FORLIM1 = nbridge;
                    for (l2 = 1; l2 <= FORLIM1; l2++) {
                        if (P_inset(l2, LINK.ladderset)) {
                            if (Link(l1, l2)) {
                                P_setunion(LINK.sheetset, LINK.sheetset,
                                        bridgetable[l2 - 1].linkset);
                                P_setdiff(LINK.ladderset, LINK.ladderset,
                                        bridgetable[l2 - 1].linkset);
                                finish = false;
                            }
                        }
                    }
                }
            }
        } while (!finish);   /* Findsheet */
    }

    private boolean Link(long l1, long l2) {
        /* LINK IS TRUE IF THERE IS A COMMON RESIDUE IN LADDERS L1 AND L2 */
        long ib1, ie1, jb1, je1, ib2, ie2, jb2, je2;

        ib1 = bridgetable[(int) l1 - 1].ib;
        ie1 = bridgetable[(int) l1 - 1].ie;
        jb1 = bridgetable[(int) l1 - 1].jb;
        je1 = bridgetable[(int) l1 - 1].je;
        ib2 = bridgetable[(int) l2 - 1].ib;
        ie2 = bridgetable[(int) l2 - 1].ie;
        jb2 = bridgetable[(int) l2 - 1].jb;
        je2 = bridgetable[(int) l2 - 1].je;
        return ((ie1 >= ib2 && ib1 <= ie2) || (ie1 >= jb2 && ib1 <= je2)
                || (je1 >= ib2 && jb1 <= ie2) || (je1 >= jb2 && jb1 <= je2));
    }  /* Link */


    private long[] P_setdiff(long[] d, long[] s1, long[] s2) /* d := s1 - s2 */ {
        //for(int i = 0; i < d.length; i++) {
        //    d[i] = s1[i] - s2[i];
        //}
        //return d;
        //OPRAVA
        int i = 1;
        int j = 1;
        int k = 1;
        long[] dbase = d;
        long sz1 = s1[0];
        long sz2 = s2[0];

        while (--sz1 >= 0 && --sz2 >= 0) {
            d[i] = s1[j] & ~s2[k];
            i++;
            j++;
            k++;
        }
        if (sz1 >= 0) {
            while (sz1-- >= 0) {
                d[i] = s1[j];
                i++;
                j++;
            }
        }
        while (--i > 0 && d[i] != 0) {
        }

        dbase[0] = i;
        return dbase;
    }

    private long[] P_setunion(long[] d, long[] s1, long[] s2) /* d := s1 + s2 */ {
        // FIXME: possible bad implementation
        long[] dbase = d;
        int i = 1;
        int j = 1;
        int k = 1;
        long sz1 = s1[0];
        long sz2 = s2[0];

        while (sz1 > 0 && sz2 > 0) {
            d[i] = s1[j] | s2[k];
            i++;
            j++;
            k++;
            sz1--;
            sz2--;
        }
        while (--sz1 >= 0) {
            d[i] = s1[j];
            i++;
            j++;
        }
        while (--sz2 >= 0) {
            d[i] = s2[k];
            i++;
            k++;
        }
        dbase[0] = i - 1;   // fake mozno treba +- 1
        return dbase;
    }

    private void Extendladder() {
        int i, j;
        long ib1, jb1, je1;
        boolean bulge;
        long FORLIM;
        Bridge WITH;

        FORLIM = nbridge;
        for (i = 1; i <= FORLIM; i++) {
            WITH = bridgetable[i - 1];
            j = i + 1;
            while (j <= nbridge && WITH.towards == 0) {
                ib1 = bridgetable[j - 1].ib;
                jb1 = bridgetable[j - 1].jb;
                je1 = bridgetable[j - 1].je;
                bulge = (Nochainbreak(WITH.ie, ib1) && ib1 - WITH.ie < 6
                        && bridgetable[j - 1].btyp == WITH.btyp
                        && bridgetable[j - 1].from == 0);
                if (bulge) {
                    switch (WITH.btyp) {

                        case parallel:
                            bulge = ((jb1 - WITH.je < 6 && ib1 - WITH.ie < 3)
                                    || jb1 - WITH.je < 3) & Nochainbreak(WITH.je, jb1);
                            break;

                        case antiparallel:
                            bulge = ((WITH.jb - je1 < 6 && ib1 - WITH.ie < 3)
                                    || WITH.jb - je1 < 3) & Nochainbreak(je1, WITH.jb);
                            break;

                        case nobridge:
                            break;
                    }
                }
                if (bulge) {
                    WITH.towards = j;
                    bridgetable[j - 1].from = i;
                }
                j++;
            }
        }
        FORLIM = nbridge;
        for (i = 1; i <= FORLIM; i++) {
            WITH = bridgetable[i - 1];
            if (WITH.from == 0) {
                P_expset(WITH.linkset, 0);
                j = i;
                do {
                    P_addset(WITH.linkset, j);
                    j = (int) bridgetable[j - 1].towards;
                } while (j != 0);
                j = (int) WITH.towards;
                while (j != 0) {
                    P_setcpy(bridgetable[j - 1].linkset, WITH.linkset);
                    j = (int) bridgetable[j - 1].towards;
                }
            }
        }
    }  /* Extendladder */


    private long[] P_setcpy(long[] d, long[] s) /* d := s */ {
        long[] save_d = d;

        long i = s[0] + 1;
        int j = 0;
        while (--i >= 0) {
            d[j] = s[j++];
        }

        return save_d;
    }

    private boolean strncmp(char[] str1, char[] str2, int num, int offset) {
        for (int i = 0; i < num; i++) {
            if (str1[i + offset] != str2[i]) {
                return true;
            }
        }
        return false;
    }

    private boolean strncmp(char[] str1, String str2, int num, int offset) {
        for (int i = 0; i < num; i++) {
            if (str1[i + offset] != str2.charAt(i)) {
                return true;
            }
        }
        return false;
    }

    private void Inputcoordinates() {
        int i, j;
        boolean finish;
//      structures s;
//      cardtype ctype;
        cardcontents cardinfo = new cardcontents();
        long[] cardhist = new long[cardtype.othercard.ordinal() - cardtype.headercard.ordinal() + 1];

//        lchain = lchain;
        nss = 0;
        V.latom = 0;
        V.hatoms = 0;
        V.modelfound = false;
        for (j = 0; j <= 5; j++) {
            V.reszero.aaident[j] = ' ';
        }
        V.reszero.aa = '!';
        V.reszero.access = 0;
        V.reszero.threelettercode = ("    ").toCharArray();

        //for (s = structures.symbol; s.ordinal() <= structures.beta2.ordinal(); s = structures.values()[s.ordinal() + 1])
        for (i = structures.values().length - 1; i >= 0; i--) {
            V.reszero.ss[i] = ' ';
        }
        V.reszero.sheetlabel = ' ';
        V.reszero.partner[0] = 0;
        V.reszero.partner[structures.beta2.ordinal() - structures.beta1.ordinal()] = 0;
        V.reszero.alpha = 360.0;
        V.reszero.kappa = 360.0;
        for (j = 0; j <= 1; j++) {
            V.reszero.acceptor[j].residue = 0;
            V.reszero.acceptor[j].energy = 0;
            V.reszero.donor[j].residue = 0;
            V.reszero.donor[j].energy = 0;
        }
        V.reszero.atompointer = 0;
        V.reszero.nsideatoms = 0;
        for (j = 0; j <= 2; j++) {
            V.reszero.h[j] = 0.0;
            V.reszero.h[3] = 0.0;
            V.reszero.n[j] = 0.0;
            V.reszero.n[3] = 0.0;
            V.reszero.ca[j] = 0.0;
            V.reszero.ca[3] = 0.0;
            V.reszero.c[j] = 0.0;
            V.reszero.c[3] = 0.0;
            V.reszero.o[j] = 0.0;
            V.reszero.o[3] = 0.0;
        }
        for (i = 0; i <= NMAX; i++) {
            chain[i] = V.reszero;
        }
//  for (ctype = cardtype.headercard;ctype.ordinal() <= cardtype.othercard.ordinal();
//       ctype = cardtype.values()[ctype.ordinal() + 1])
        for (i = cardtype.values().length - 1; i >= 0; i--) {
            cardhist[i] = 0;
        }
        V.corelimit = false;
        finish = false;
        V.resinfo = V.reszero.myclone();
        V.nmissing = true;
        V.camissing = true;
        V.cmissing = true;
        V.omissing = true;
        /* EK: RESET LAST CHAIN NAME */
        lastchain = 0;
        char[] _molid = ("MOL_ID:").toCharArray();

        do {
            Readcard(cardinfo, V);
            /* THE CARDINFO STRUCTURE:
             typedef struct cardcontents {
             cardtype art;
             union {
             char z[128];
             Char6 r[2];
             struct {
             Char4 atomname, aaname;
             char altloc, residuename;
             Char6 reseqnum;
             Vector coordinates;
             } U5;
             char ch;
             } UU;

             THE V STRUCTURE:
             struct LOC_Inputcoordinates {
             long *lchain, latom, hatoms;
             int nmissing, camissing, cmissing, omissing, modelfound;
             int corelimit;
             Vector sidecoordinates[MAXSIDEATOMS];
             double dco;
             Char4 sideatomnames[MAXSIDEATOMS];
             Backbone reszero, resinfo;
             } ;

             */

            cardhist[cardinfo.art.ordinal() - cardtype.headercard.ordinal()]++;
            //String _ignore = new String();
            switch (cardinfo.art) {

                case headercard:
                case compndcard:
                case sourcecard:
                case authorcard:
                    if (!strncmp(cardinfo.uu.z, _molid, 10, 7)) {
                        cardhist[cardinfo.art.ordinal() - cardtype.headercard.ordinal()]--;
                    }
//        else if (cardhist[cardinfo.art.ordinal() - cardtype.headercard.ordinal()] == 1){
//            for (i = 0; i <= 127; i++)
//	  putc(cardinfo.UU.z[i], tapeout);
//	putc('\n', tapeout);
//      }
                    break;
                case ssbondcard:
                    nss++;
                    /* EK: CHECK IF SSBOND ARRAY IS STILL LARGE ENOUGH */
                    if (nss >= MAXSS) {
                        //                System.out.println("!! Too many disulfide bridges, increase MAXSS !!");
                        return;
                    }
                    //for (i = 0; i<2; i++)
                    //    for(j = 0; j<6; j++)
                    //        ssbonds[nss - 1][i][j] = cardinfo.uu.r[i][j];
                    //OPRAVA
                    for (i = 0; i <= 1; i++) {
                        for (j = 0; j < 6; j++) {
                            ssbonds[nss - 1][i][i * 6 + j] = cardinfo.uu.r[i][j];
                        }
                    }

                    break;

                case atomcard:
                    /* EK: IF (NOT (nmissing OR camissing OR cmissing OR omissing)
                     AND (altloc IN [' ', 'A', '1'])) THEN */
                    if (cardinfo.uu.u5.residuename != '-'
                            && (cardinfo.uu.u5.altloc == 'A' || cardinfo.uu.u5.altloc == '1'
                            || cardinfo.uu.u5.altloc == ' ')) {
                        if (strncmp(V.resinfo.aaident, cardinfo.uu.u5.reseqnum, 6, 0)) {
                            Putresidue(V);
                            V.resinfo.atompointer = V.latom;
                            for (i = 0; i < 6; i++) {
                                V.resinfo.aaident[i] = cardinfo.uu.u5.reseqnum[i];
                            }
                            V.resinfo.aa = cardinfo.uu.u5.residuename;
                            for (i = 0; i < 4; i++) {
                                V.resinfo.threelettercode[i] = cardinfo.uu.u5.aaname[i];
                            }
                        }
                        Getresidue(cardinfo.uu.u5.atomname, cardinfo.uu.u5.coordinates, V);
                    }
//      if (cardinfo.uu.u5.residuename == '-') {
//	for (i = 0; i <= 3; i++)
//	  fprintf(stderr,"%c",cardinfo.UU.U5.aaname[i]);
//	for (i = 0; i <= 5; i++)
//	  fprintf(stderr,"%c",cardinfo.UU.U5.reseqnum[i]);
//	fprintf(stderr," has nonstandard name.\n");
//	fprintf(stderr,"     residue will be ");
//	fprintf(stderr,"ignored !!!\n");
//      }
//      if (cardinfo.uu.u5.altloc != 'A' && cardinfo.uu.u5.altloc != '1' &&
//          cardinfo.uu.u5.altloc != ' ') {
//	/* ????????? */
//	fprintf(stderr," !!! In residue");
//	for (i = 0; i <= 3; i++)
//	  fprintf(stderr," %c", cardinfo.UU.U5.aaname[i]);
//	for (i = 0; i <= 5; i++)
//	  fprintf(stderr,"%c",cardinfo.UU.U5.reseqnum[i]);
//	fprintf(stderr," alternate location indicator ");
//	fprintf(stderr,"is %c and\n", cardinfo.UU.U5.altloc);
//	fprintf(stderr,"     not blank,A or 1. Atom ");
//	fprintf(stderr,"named ");
//	for (i = 0; i <= 3; i++)
//	  fprintf(stderr,"%c",cardinfo.UU.U5.atomname[i]);
//	fprintf(stderr," will be ignored !!!\n\n");
//      }
                    break;

                case tercard:
                    Putresidue(V);
                    break;

                case endcard:
                    finish = true;
                    Putresidue(V);
                    break;

                case othercard:
                    /* blank case */
                    break;
            }
        } while (!(V.corelimit || finish));
//  if (V.corelimit) {
//    fprintf(stderr," !!! Number of atoms or residues exceeds ");
//    fprintf(stderr,"storage capacity !!!\n");
//  }
        if (!Nochainbreak(lchain, lchain)) {
            lchain--;
        }
//  if (V.hatoms > 0) {
//    fprintf(stderr," !!! %12ld hydrogen or deuterium atoms were ignored\n", V.hatoms);
//    fprintf(stderr,"     in the calculation of side chain solvent \n");
//    fprintf(stderr,"     accessibility !!!\n");
//  }
//  if (cardhist[0] < 1)
//    fprintf(stderr," !!! HEADER-card missing !!!\n");
//  if (cardhist[(long)compndcard - (long)headercard] < 1)
//    fprintf(stderr," !!! COMPOUND-card missing !!!\n");
//  if (cardhist[(long)sourcecard - (long)headercard] < 1)
//    fprintf(stderr," !!! SOURCE-card missing !!!\n");
//  if (cardhist[(long)authorcard - (long)headercard] < 1)
//    fprintf(stderr," !!! AUTHOR-card missing !!!\n");
        if (lchain < 1) {
            //        System.out.println(" !!! No residue with complete backbone !!!\n");
            return;
        }
        if (V.latom == 0) {
            //       System.out.println(" !!! All sidechain coordinates missing !!!\n");
        }
    }
    private Structure struct;

    private void generateAtomCard(Atom atom, Vector3f position, Residue residue, Chain molecule, cardcontents cardinfo,
            DSSP.LOC_Inputcoordinates LINK) {
        cardinfo.art = cardtype.atomcard;

        // read atom name
        Arrays.fill(cardinfo.uu.u5.atomname, ' ');
        String atomLabel = atom.getName();
        if (atomLabel.length() < 4) {
            // put one space in front of the name
            atomLabel = ' ' + atomLabel;
        }
        atomLabel.getChars(0, Math.min(atomLabel.length(), 4), cardinfo.uu.u5.atomname, 0);

        // alternate location, FIXME
        cardinfo.uu.u5.altloc = ' ';

        // read residue name
        Arrays.fill(cardinfo.uu.u5.aaname, ' ');
        String residueLabel = residue.getIdentifier();
        residueLabel.getChars(0, Math.min(residueLabel.length(), 3), cardinfo.uu.u5.aaname, 0);
        cardinfo.uu.u5.aaname[3] = ' ';
        cardinfo.uu.u5.residuename = Onelettercode(cardinfo.uu.u5.aaname, LINK);

        // read chain name
        char c = molecule.getIdentifier().charAt(0);
        if (c != lastchain) { /* EK: CHAIN NAME HAS CHANGED */
            lastchain = c;
            /* EK: RESET RESIDUE COUNTER AND ALTERNATE LOCATION RENAMING */
            lastresno = -1;
            altrename = 0;
        }
        cardinfo.uu.u5.reseqnum[5] = c;

        // read residue seqnumber
        int seqnumber = residue.getSequenceNumber();
        String seqnumberString = String.valueOf(seqnumber);
        Arrays.fill(cardinfo.uu.u5.reseqnum, ' ');
        seqnumberString.getChars(0, Math.min(seqnumberString.length(), 4), cardinfo.uu.u5.reseqnum, 0);

        cardinfo.uu.u5.reseqnum[4] = 0;
        int n = Integer.parseInt(new String(cardinfo.uu.u5.reseqnum).substring(0, 4).trim());

        // FIXME: insertion code
        cardinfo.uu.u5.reseqnum[4] = ' ';

        // FIXME: alt location again
        c = cardinfo.uu.u5.altloc;
        if (n > lastresno) { /* EK: A RESIDUE WITH HIGHER NUMBER HAS BEEN FOUND */
            lastresno = n;
            /* EK: RENAME ALTERNATE LOCATION INDICATOR TO 'A' */
            if (c > 'A' || (c > '1' && c <= '9')) {
                altrename = c;
            } else {
                altrename = 0;
            }
        }
        /* EK: RENAME IF NEEDED */
        if (c == altrename) {
            cardinfo.uu.u5.altloc = 'A';
        }

        // read coordinates
        cardinfo.uu.u5.coordinates[0] = position.x;
        cardinfo.uu.u5.coordinates[1] = position.y;
        cardinfo.uu.u5.coordinates[2] = position.z;
    }

    private void processAtomCard(cardcontents cardinfo) {
        /* EK: IF (NOT (nmissing OR camissing OR cmissing OR omissing)
         AND (altloc IN [' ', 'A', '1'])) THEN */
        if (cardinfo.uu.u5.residuename != '-'
                && (cardinfo.uu.u5.altloc == 'A' || cardinfo.uu.u5.altloc == '1'
                || cardinfo.uu.u5.altloc == ' ')) {
            if (strncmp(V.resinfo.aaident, cardinfo.uu.u5.reseqnum, 6, 0)) {
                Putresidue(V);
                V.resinfo.atompointer = V.latom;
                for (int i = 0; i < 6; i++) {
                    V.resinfo.aaident[i] = cardinfo.uu.u5.reseqnum[i];
                }
                V.resinfo.aa = cardinfo.uu.u5.residuename;
                for (int i = 0; i < 4; i++) {
                    V.resinfo.threelettercode[i] = cardinfo.uu.u5.aaname[i];
                }
            }
            Getresidue(cardinfo.uu.u5.atomname, cardinfo.uu.u5.coordinates, V);
        }
    }

    private void addCardtoHistory(cardcontents cardinfo, long[] cardhist) {
        cardhist[cardinfo.art.ordinal() - cardtype.headercard.ordinal()]++;
    }

    private void InputcoordinatesMolecule(Structure str, int snapshot) {
        this.struct = str;
//        chainIterator = molecule.getChainIterator();
//        myChain = chainIterator.next();
//        residueIterator = myChain.getResidueIterator();
//        myResidue = residueIterator.next();


        int i, j;
        boolean finish;
//      structures s;
//      cardtype ctype;
        cardcontents cardinfo = new cardcontents();
        long[] cardhist = new long[cardtype.othercard.ordinal() - cardtype.headercard.ordinal() + 1];

//        lchain = lchain;
        nss = 0;
        V.latom = 0;
        V.hatoms = 0;
        V.modelfound = false;
        for (j = 0; j <= 5; j++) {
            V.reszero.aaident[j] = ' ';
        }
        V.reszero.aa = '!';
        V.reszero.access = 0;
        V.reszero.threelettercode = ("    ").toCharArray();

        //for (s = structures.symbol; s.ordinal() <= structures.beta2.ordinal(); s = structures.values()[s.ordinal() + 1])
        for (i = structures.values().length - 1; i >= 0; i--) {
            V.reszero.ss[i] = ' ';
        }
        V.reszero.sheetlabel = ' ';
        V.reszero.partner[0] = 0;
        V.reszero.partner[structures.beta2.ordinal() - structures.beta1.ordinal()] = 0;
        V.reszero.alpha = 360.0;
        V.reszero.kappa = 360.0;
        for (j = 0; j <= 1; j++) {
            V.reszero.acceptor[j].residue = 0;
            V.reszero.acceptor[j].energy = 0;
            V.reszero.donor[j].residue = 0;
            V.reszero.donor[j].energy = 0;
        }
        V.reszero.atompointer = 0;
        V.reszero.nsideatoms = 0;
        for (j = 0; j <= 2; j++) {
            V.reszero.h[j] = 0.0;
            V.reszero.h[3] = 0.0;
            V.reszero.n[j] = 0.0;
            V.reszero.n[3] = 0.0;
            V.reszero.ca[j] = 0.0;
            V.reszero.ca[3] = 0.0;
            V.reszero.c[j] = 0.0;
            V.reszero.c[3] = 0.0;
            V.reszero.o[j] = 0.0;
            V.reszero.o[3] = 0.0;
        }
        for (i = 0; i <= NMAX; i++) {
            chain[i] = V.reszero;
        }
//  for (ctype = cardtype.headercard;ctype.ordinal() <= cardtype.othercard.ordinal();
//       ctype = cardtype.values()[ctype.ordinal() + 1])
        for (i = cardtype.values().length - 1; i >= 0; i--) {
            cardhist[i] = 0;
        }
        V.corelimit = false;
        finish = false;
        V.resinfo = V.reszero.myclone();
        V.nmissing = true;
        V.camissing = true;
        V.cmissing = true;
        V.omissing = true;
        /* EK: RESET LAST CHAIN NAME */
        lastchain = 0;
        char[] _molid = ("MOL_ID:").toCharArray();

        // FIXME: ssbondcard is not generated
        for (Chain mol : struct.getChains()) {
            for (Residue res : mol.getResidues()) {
                for (Atom at : res.getAtoms()) {
                    Vector3f myPos = at.getPosition(snapshot);
                    generateAtomCard(at, myPos, res, mol, cardinfo, V);
                    processAtomCard(cardinfo);
                    addCardtoHistory(cardinfo, cardhist);
                }
            }
            Putresidue(V);
            cardinfo.art = cardtype.tercard;
            addCardtoHistory(cardinfo, cardhist);
            //break;
        }
        finish = true;
        Putresidue(V);
        cardinfo.art = cardtype.endcard;
        addCardtoHistory(cardinfo, cardhist);

        // FIXME: V.corelimit

//  if (V.corelimit) {
//    fprintf(stderr," !!! Number of atoms or residues exceeds ");
//    fprintf(stderr,"storage capacity !!!\n");
//  }
        if (!Nochainbreak(lchain, lchain)) {
            lchain--;
        }
//  if (V.hatoms > 0) {
//    fprintf(stderr," !!! %12ld hydrogen or deuterium atoms were ignored\n", V.hatoms);
//    fprintf(stderr,"     in the calculation of side chain solvent \n");
//    fprintf(stderr,"     accessibility !!!\n");
//  }
//  if (cardhist[0] < 1)
//    fprintf(stderr," !!! HEADER-card missing !!!\n");
//  if (cardhist[(long)compndcard - (long)headercard] < 1)
//    fprintf(stderr," !!! COMPOUND-card missing !!!\n");
//  if (cardhist[(long)sourcecard - (long)headercard] < 1)
//    fprintf(stderr," !!! SOURCE-card missing !!!\n");
//  if (cardhist[(long)authorcard - (long)headercard] < 1)
//    fprintf(stderr," !!! AUTHOR-card missing !!!\n");
        if (lchain < 1) {
            //        System.out.println(" !!! No residue with complete backbone !!!\n");
            return;
        }
        if (V.latom == 0) {
            //        System.out.println(" !!! All sidechain coordinates missing !!!\n");
        }
    }
    private int[] data;

    private void updateString() {
        if (lchain < 1) {
            return;
        }

        int counter = 0;

        data = new int[lchain * 3];

        for (int i = 0; i < lchain; i++) {
            String number = "" + chain[i + 1].aaident[0] + chain[i + 1].aaident[1] + chain[i + 1].aaident[2] + chain[i + 1].aaident[3];
            number = number.trim(); // FIXME: dont know if 4 bytes is enough

            int chainID = chain[i + 1].aaident[5];

            if (number.equals("")) {
                //System.out.println("free position, possible error?");
                continue;
            }
            data[counter * 3] = Integer.valueOf(number);
            data[counter * 3 + 1] = chainID;
            data[counter * 3 + 2] = chain[i + 1].ss[0];
            counter++;
        }

        data = Arrays.copyOf(data, counter * 3);
    }

    /**
     * Returns the family type of secondary structure given by the code.
     *
     * @param sscode code of the secondary structure
     * @return family type
     */
    private static SecondaryStructureTypeFamily getSStructureFamilyCode(int sscode) {
        if (sscode == 71 || sscode == 72 || sscode == 73) { // G = 3-helix (3/10 helix) ,H = alpha helix , I = 5 helix (pi helix)
            return SecondaryStructureTypeFamily.HELIX;
        } else if (sscode == 66 || sscode == 69) { // B = residue in isolated beta-bridge , E = extended strand, participates in beta ladder
            return SecondaryStructureTypeFamily.STRAND;
        } else {
            return SecondaryStructureTypeFamily.COIL;
        }
    }
    
    /**
     * Computes secondary structure of given structure and saves its parts to
     * coresponding molecules in the structure.
     *
     * @param structure
     */
    public void computeDSSP(Structure structure, int snapshot) throws DSSPException {
        try {
            InputcoordinatesMolecule(structure, snapshot);
            updateString();
            Flagssbonds();
            updateString();
            Flagchirality();
            updateString();
            FlagHydrogenBonds();
            updateString();
            Flagbridge();
            updateString();
            Flagturn();
            updateString();

            if (data != null) {
                // Array of codes of secondary structures generated by DSSP algorithm
                int[] secondaryStructureData = new int[data.length / 3];
                for (int i = 0; i < secondaryStructureData.length; i++) {
                    secondaryStructureData[i] = data[3 * i + 2];
                }
                if (secondaryStructureData == null) {
                    throw new IllegalArgumentException("data");
                }

                int startId, endId;

                SecondaryStructureElement newSS = null;
                int lastSSEnd = -1;
                for (int i = 0; i < secondaryStructureData.length; i++) {
                    //int previousSSCode = i > 0 ? data[i-1] : 0;
                    int currentSSCode = secondaryStructureData[i];
                    int nextSSCode = i < secondaryStructureData.length - 1 ? secondaryStructureData[i + 1] : -1;

                    SecondaryStructureTypeFamily currentSSFamilyCode = getSStructureFamilyCode(currentSSCode);
                    SecondaryStructureTypeFamily nextSSFamilyCode = nextSSCode != -1 ? getSStructureFamilyCode(nextSSCode) : SecondaryStructureTypeFamily.COIL;
                    //nova struktura alebo koniec sekvencie takze ulozime minulu
                    if (currentSSFamilyCode != nextSSFamilyCode || (i == secondaryStructureData.length - 1)
                            || (i > 0 && structure.getCAlphaAtoms().get(i).getChain() != structure.getCAlphaAtoms().get(i - 1).getChain())) {
                        startId = lastSSEnd + 1;
                        endId = i > 0 ? i - 1 : 0;

                        Chain mol = structure.getCAlphaAtoms().get(startId).getChain();
                        int localStartID = mol.getLocalAlphaCarbonID(startId);
                        int localEndID = mol.getLocalAlphaCarbonID(endId);
                        newSS = new SecondaryStructureElement(localStartID, localEndID);
                        newSS.setTypeFamily(currentSSFamilyCode);

                        if (currentSSCode == 71) {// G = 3-helix (3/10 helix)
                            newSS.setType(SecondaryStructureElementType.HELIX_3);
                        } else if (currentSSCode == 72) {//H = alpha helix
                            newSS.setType(SecondaryStructureElementType.ALPHA_HELIX);
                        } else if (currentSSCode == 73) {//I = 5 helix (pi helix)
                            newSS.setType(SecondaryStructureElementType.HELIX_PI);
                        } else if (currentSSCode == 66) {//B = residue in isolated beta-bridge
                            newSS.setType(SecondaryStructureElementType.BETA_STRAND);
                        } else if (currentSSCode == 69) {//E = extended strand, participates in beta ladder
                            newSS.setType(SecondaryStructureElementType.EXTENDED_STRAND);
                        } else {
                            newSS.setType(SecondaryStructureElementType.COIL);
                        }

                        for (int j = localStartID; j <= localEndID; j++) {
                            mol.getResidues().get(j).setSecondaryStructureFamily(currentSSFamilyCode);
                        }

                        if (mol.getSecondaryStructure(snapshot) == null) {
                            mol.addSecondaryStructure(snapshot, new SecondaryStructure(mol));
                        }
                        mol.getSecondaryStructure(snapshot).addElement(newSS);
                        //System.out.println(newSS.getType() + " start: " + newSS.getStartIndex() + ", end: " + newSS.getEndIndex());
                        lastSSEnd = endId;
                    }
                }
            }
        } catch (Exception ex) {
            throw new DSSPException(structure, ex.getCause());
        }
    }

    public static void computeAllSnapshots(Structure structure) throws InterruptedException, DSSPException {
        for (int snapshot = 0; snapshot < structure.getSnapshotCount(); snapshot++) {
            DSSP dssp = new DSSP();
            dssp.computeDSSP(structure, snapshot);
            //System.out.println(snapshot);
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }
        }
    }

    public static void computeSnapshot(Structure structure, int frame) throws InterruptedException, DSSPException {
        DSSP dssp = new DSSP();
        dssp.computeDSSP(structure, frame);
    }
}
