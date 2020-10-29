package com.caversoft.structure.algorithm.dssp2;

import static com.caversoft.structure.algorithm.dssp2.DSSP2.*;
import static com.caversoft.structure.algorithm.dssp2.MResidueType.*;
import java.io.BufferedWriter;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class DSSP {
    
    public static String ResidueToDSSPLine(MResidue residue) throws DSSPException {
        /*   
         This is the header line for the residue lines in a DSSP file:

         #  RESIDUE AA STRUCTURE BP1 BP2  ACC     N-H-->O    O-->H-N    N-H-->O    O-->H-N    TCO  KAPPA ALPHA  PHI   PSI    X-CA   Y-CA   Z-CA 

         */
        String kDSSPResidueLine
                = "%5d%5d%1s%1s %c  %c %c%c%c%c%c%c%c%4d%4d%c%4d %11s%11s%11s%11s  %6.3f%6.1f%6.1f%6.1f%6.1f %6.1f %6.1f %6.1f";

        MAtom ca = residue.GetCAlpha();

        char code = kResidueInfo.get(residue.GetType().ordinal()).code;
        if (residue.GetType() == kCysteine && residue.GetSSBridgeNr() != 0) {
            code = (char) ('a' + ((residue.GetSSBridgeNr() - 1) % 26));
        }

        char ss;
        switch (residue.GetSecondaryStructure()) {
            case alphahelix:
                ss = 'H';
                break;
            case betabridge:
                ss = 'B';
                break;
            case strand:
                ss = 'E';
                break;
            case helix_3:
                ss = 'G';
                break;
            case helix_5:
                ss = 'I';
                break;
            case turn:
                ss = 'T';
                break;
            case bend:
                ss = 'S';
                break;
            case loop:
                ss = ' ';
                break;
            default:
                throw new IllegalStateException("unknown secondary structure");
        }

        char[] helix = new char[3];
        for (int stride = 3; stride <= 5; ++stride) {
            switch (residue.GetHelixFlag(stride)) {
                case helixNone:
                    helix[stride - 3] = ' ';
                    break;
                case helixStart:
                    helix[stride - 3] = '>';
                    break;
                case helixEnd:
                    helix[stride - 3] = '<';
                    break;
                case helixStartAndEnd:
                    helix[stride - 3] = 'X';
                    break;
                case helixMiddle:
                    helix[stride - 3] = (char) ('0' + stride);
                    break;
            }
        }

        char bend = ' ';
        if (residue.IsBend()) {
            bend = 'S';
        }

	MResidue.Alpha a = residue.Alpha();

        int[] bp = new int[2];
        char[] bridgelabel = { ' ', ' ' };
        for (int i = 0; i < 2; ++i) {
            MBridgeParner p = residue.GetBetaPartner(i);
            if (p.residue != null) {
                bp[i] = p.residue.GetNumber();
                bp[i] %= 10000;	// won't fit otherwise...
                bridgelabel[i] = (char) ('A' + p.ladder % 26);
                if (p.parallel) {
                    bridgelabel[i] = Character.toLowerCase(bridgelabel[i]);
                }
            }
        }

        char sheet = ' ';
        if (residue.GetSheet() != 0) {
            sheet = (char) ('A' + (residue.GetSheet() - 1) % 26);
        }

        String[] NHO = new String[2], ONH = new String[2];
        HBond[] acceptors = residue.Acceptor();
        HBond[] donors = residue.Donor();
        for (int i = 0; i < 2; ++i) {
            NHO[i] = ONH[i] = "0, 0.0";

            if (acceptors[i].residue != null) {
                /*int32*/ int d = acceptors[i].residue.GetNumber() - residue.GetNumber();
                NHO[i] = String.format("%d,%3.1f", d, acceptors[i].energy);
            }

            if (donors[i].residue != null) {
                /*int32*/ int d = donors[i].residue.GetNumber() - residue.GetNumber();
                ONH[i] = String.format("%d,%3.1f", d, donors[i].energy);
            }
        }

        return String.format(kDSSPResidueLine, residue.GetNumber(), ca.mResSeq, ""/*ca.mICode*/, ca.mChainID, code,
                ss, helix[0], helix[1], helix[2], bend, a.chirality, bridgelabel[0], bridgelabel[1],
                bp[0], bp[1], sheet, 0 /*floor(residue.Accessibility() + 0.5)*/,
                NHO[0], ONH[0], NHO[1], ONH[1],
                residue.TCO(), residue.Kappa(), a.alpha, residue.Phi(), residue.Psi(),
                ca.mLoc.mX, ca.mLoc.mY, ca.mLoc.mZ);
    }
    
    public static void WriteDSSP(MProtein protein, OutputStream os) throws DSSPException {
        try (PrintWriter out = new PrintWriter(new BufferedWriter(new OutputStreamWriter(os)))) {
            String kFirstLine = "==== Secondary Structure Definition by the program DSSP, CMBI version by M.L. Hekkelman/2010-10-21 ==== ";
            String kHeaderLine = "%-127s%c";
            
            MProtein.Statistics s = protein.GetStatistics();
            Date today = new Date();
            
            out.println(String.format(kHeaderLine, kFirstLine + String.format("DATE=%tF", today), '.'));
            out.println(String.format(kHeaderLine, "REFERENCE W. KABSCH AND C.SANDER, BIOPOLYMERS 22 (1983) 2577-2637", '.'));
            out.println(String.format(kHeaderLine, protein.GetHeader(), '.'));
            if (!protein.GetCompound().isEmpty()) {
                out.println(String.format(kHeaderLine, protein.GetCompound(), '.'));
            }
            if (!protein.GetSource().isEmpty()) {
                out.println(String.format(kHeaderLine, protein.GetSource(), '.'));
            }
            if (!protein.GetAuthor().isEmpty()) {
                out.println(String.format(kHeaderLine, protein.GetAuthor(), '.'));
            }
            
            double accessibleSurface = 0;	// calculate accessibility as
            /*foreach (const MChain* chain, protein.GetChains())
            {
            foreach (const MResidue* residue, chain->GetResidues())
            accessibleSurface += residue->Accessibility();
            }*/
            
            out.println(String.format(kHeaderLine, String.format("%5d%3d%3d%3d%3d TOTAL NUMBER OF RESIDUES, NUMBER OF CHAINS, NUMBER OF SS-BRIDGES(TOTAL,INTRACHAIN,INTERCHAIN)",
                    s.nrOfResidues, s.nrOfChains, s.nrOfSSBridges, s.nrOfIntraChainSSBridges, (s.nrOfSSBridges - s.nrOfIntraChainSSBridges)), '.'));
            out.println(String.format(kHeaderLine, String.format("%8.1f   ACCESSIBLE SURFACE OF PROTEIN (ANGSTROM**2)", accessibleSurface), '.'));

            // hydrogenbond summary
            out.println(String.format(kHeaderLine, String.format(
                    "%5d%5.1f   TOTAL NUMBER OF HYDROGEN BONDS OF TYPE O(I)-->H-N(J)  , SAME NUMBER PER 100 RESIDUES",
                    s.nrOfHBonds, (s.nrOfHBonds * 100.0 / s.nrOfResidues)), '.'));

            int nrOfHBondsInParallelBridges = protein.GetNrOfHBondsInParallelBridges();
            out.println(String.format(kHeaderLine, String.format("%5d%5.1f   TOTAL NUMBER OF HYDROGEN BONDS IN     PARALLEL BRIDGES, SAME NUMBER PER 100 RESIDUES", nrOfHBondsInParallelBridges, (nrOfHBondsInParallelBridges * 100.0 / s.nrOfResidues)), '.'));

            int nrOfHBondsInAntiparallelBridges = protein.GetNrOfHBondsInAntiparallelBridges();
            out.println(String.format(kHeaderLine, String.format("%5d%5.1f   TOTAL NUMBER OF HYDROGEN BONDS IN ANTIPARALLEL BRIDGES, SAME NUMBER PER 100 RESIDUES",
                    nrOfHBondsInAntiparallelBridges, (nrOfHBondsInAntiparallelBridges * 100.0 / s.nrOfResidues)), '.'));

            String kHBondsLine = "%5d%5.1f   TOTAL NUMBER OF HYDROGEN BONDS OF TYPE O(I)-->H-N(I%c%1d), SAME NUMBER PER 100 RESIDUES";
            for (/*int32*/int k = 0; k < 11; ++k) {
                out.println(String.format(kHeaderLine, String.format(kHBondsLine, s.nrOfHBondsPerDistance[k], (s.nrOfHBondsPerDistance[k] * 100.0 / s.nrOfResidues), (k - 5 < 0 ? '-' : '+'), Math.abs(k - 5)), '.'));
            }
            
            // histograms...
            
            int[] histogram;
            out.println("  1  2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18 19 20 21 22 23 24 25 26 27 28 29 30     *** HISTOGRAMS OF ***           .");
            
            histogram = protein.GetResiduesPerAlphaHelixHistogram();
            for ( int i = 0; i < kHistogramSize; ++i) {
                out.print(String.format("%3d", histogram[i]));
            }
            out.println("    RESIDUES PER ALPHA HELIX         .");
            
            histogram = protein.GetParallelBridgesPerLadderHistogram();
            for (int i = 0; i < kHistogramSize; ++i) {
                out.print(String.format("%3d", histogram[i]));
            }
            out.println("    PARALLEL BRIDGES PER LADDER      .");

            histogram = protein.GetAntiparallelBridgesPerLadderHistogram();
            for (int i = 0; i < kHistogramSize; ++i) {
                out.print(String.format("%3d", histogram[i]));
            }
            out.println("    ANTIPARALLEL BRIDGES PER LADDER  .");

            histogram = protein.GetLaddersPerSheetHistogram();
            for (int i = 0; i < kHistogramSize; ++i) {
                out.print(String.format("%3d", histogram[i]));
            }
            out.println("    LADDERS PER SHEET                .");

            // per residue information
            out.println("  #  RESIDUE AA STRUCTURE BP1 BP2  ACC     N-H-->O    O-->H-N    N-H-->O    O-->H-N    TCO  KAPPA ALPHA  PHI   PSI    X-CA   Y-CA   Z-CA ");
            String kDSSPResidueLine
                    = "%5d        !%c             0   0    0      0, 0.0     0, 0.0     0, 0.0     0, 0.0   0.000 360.0 360.0 360.0 360.0    0.0    0.0    0.0";
            List<MResidue> residues = new ArrayList<>();
            for (MChain chain : protein.GetChains()) {
                for (MResidue residue : chain.GetResidues()) {
                    residues.add(residue);
                }
            }   // keep residues sorted by residue number as assigned during reading the PDB file
            //sort(residues.begin(), residues.end(), boost::bind(&MResidue::GetNumber, _1) < boost::bind(&MResidue::GetNumber, _2));
            Collections.sort(residues, new Comparator<MResidue>() {
                @Override
                public int compare(MResidue o1, MResidue o2) {
                    return Integer.compare(o1.GetNumber(), o2.GetNumber());
                }
            }); MResidue last = null;
            for (MResidue residue : residues) {
                // insert a break line whenever we detect missing residues
                // can be the transition to a different chain, or missing residues in the current chain
                if (last != null && last.GetNumber() + 1 != residue.GetNumber()) {
                    char breaktype = ' ';
                    if (!last.GetChainID().equals(residue.GetChainID())) {
                        breaktype = '*';
                    }
                    out.println(String.format(kDSSPResidueLine, last.GetNumber() + 1, breaktype));;
                }
                out.println(ResidueToDSSPLine(residue));
                last = residue;
            }
        }
    }

}
