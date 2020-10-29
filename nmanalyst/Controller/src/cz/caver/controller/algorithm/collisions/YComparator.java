package cz.caver.controller.algorithm.collisions;

import com.caversoft.structure.primary.Atom;
import java.util.Comparator;

public class YComparator implements Comparator<Atom> {
    
    private int frame = 0;
    
    public YComparator(int frame) {
        this.frame = frame;
    }
    
    @Override
    public int compare(Atom a1, Atom a2) {
        if (a1.getPosition(frame).y < a2.getPosition(frame).y) {
            return -1;
        } else if (a1.getPosition(frame).y > a2.getPosition(frame).y) {
            return 1;
        } else {
            return 0;
        }
    }
}
