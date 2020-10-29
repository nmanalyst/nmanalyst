package cz.caver.controller.algorithm.collisions;

import com.caversoft.structure.primary.Atom;
import java.util.Comparator;

public class ZComparator implements Comparator<Atom> {
    
    private int frame = 0;
    
    public ZComparator(int frame) {
        this.frame = frame;
    }
    
    @Override
    public int compare(Atom a1, Atom a2) {
        if (a1.getPosition(frame).z < a2.getPosition(frame).z) {
            return -1;
        } else if (a1.getPosition(frame).z > a2.getPosition(frame).z) {
            return 1;
        } else {
            return 0;
        }
    }
}
