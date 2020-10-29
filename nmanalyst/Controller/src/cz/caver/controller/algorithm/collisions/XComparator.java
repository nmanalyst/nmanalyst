package cz.caver.controller.algorithm.collisions;

import com.caversoft.structure.primary.Atom;
import java.util.Comparator;

public class XComparator implements Comparator<Atom> {
    
    private int frame = 0;
    
    public XComparator(int frame) {
        this.frame = frame;
    }
    
    @Override
    public int compare(Atom a1, Atom a2) {
        if (a1.getPosition(frame).x < a2.getPosition(frame).x) {
            return -1;
        } else if (a1.getPosition(frame).x > a2.getPosition(frame).x) {
            return 1;
        } else {
            return 0;
        }
    }
}
