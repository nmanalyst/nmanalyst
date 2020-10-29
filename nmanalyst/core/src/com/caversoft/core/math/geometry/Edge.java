package com.caversoft.core.math.geometry;

/**
 * Representation of a geometrical edge.
 */
public class Edge {

    /**
     * First vertex ID.
     */
    public int firstVertex;
    /**
     * Second vertex ID.
     */
    public int secondVertex;

    public Edge(int firstVertex, int secondVertex) {
        this.firstVertex = firstVertex;
        this.secondVertex = secondVertex;
    }

    /**
     * Compares two edges. Doesn't concern their orientation!
     *
     * @param edge given edge to compare to
     * @return true if the edge has same vertices as the given edge, false
     * otherwise
     */
    public boolean isSame(Edge edge) {
        return ((firstVertex == edge.firstVertex && secondVertex == edge.secondVertex) || (firstVertex == edge.secondVertex && secondVertex == edge.firstVertex));
    }
}
