package cz.caver.asymmetric.macrogrid;

import com.caversoft.tunnel.model.Tunnel;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MacroGridSimilarityEvent {

    private Tunnel t1, t2;
    private String intervals;
    private String similarity;

    public MacroGridSimilarityEvent(Tunnel t1, Tunnel t2, String similarity, String intervals) {
        this.t1 = t1;
        this.t2 = t2;
        this.similarity = similarity;
        this.intervals = intervals;
    }

    public Tunnel getT1() {
        return t1;
    }

    public Tunnel getT2() {
        return t2;
    }

    public String getIntervals() {
        return intervals;
    }

    public String getSimilarity() {
        return similarity;
    }
}
