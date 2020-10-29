package cz.caver.controller.algorithm.alignment;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class AlignmentInterval {
    private String start = null;
    private String end = null;
    private int startIndex = 0;
    private int endIndex = 0;
    
    public AlignmentInterval(String start, String end) {
        this.start = start;
        this.end = end;
    }
    
    public void setStartSequenceNumber(int startId) {
        this.startIndex = startId;
    }
    
    public int getStartSequenceNumber() {
        return startIndex;
    }
    
    public void setEndSequenceNumber(int endId) {
        this.endIndex = endId;
    }
    
    public int getEndSequenceNumber() {
        return endIndex;
    }
    
    public String getStart() {
        return start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    public String getEnd() {
        return end;
    }

    public void setEnd(String end) {
        this.end = end;
    }    
}
