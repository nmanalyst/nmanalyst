package cz.caver.controller.algorithm.alignment;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.SelectionHelper;
import java.util.List;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class AlignmentHelper {

    public static List<Residue> getResidues(Structure structure, AlignmentInterval interval) {
        Residue sElement = SelectionHelper.findClosestFollowingResidueOriginal(structure, null, interval.getStart());
        interval.setStartSequenceNumber(sElement.getSequenceNumber());
        Residue eElement = SelectionHelper.findClosestPreceedingResidueOriginal(structure, null, interval.getEnd());
        interval.setEndSequenceNumber(eElement.getSequenceNumber());
        
        List<Residue> selected = SelectionHelper.<Residue>getElementRange(structure.getResidues(), sElement, eElement);
        
        return selected;
    }
}
