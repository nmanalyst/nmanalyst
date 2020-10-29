/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.devel;

import cz.caver.caver2.graphs.EdgeWeighted;
import cz.caver.caver2.graphs.Graph;
import cz.caver.caver2.graphs.NodeDijkstra;
import cz.caver.caver2.graphs.algorithms.AStarSearch;
import java.util.List;

/**
 *
 * @author ondra
 */
public class AStarSearchTest {
    
    public void run() {
        
        // testovaci graf
        Graph<NodeDijkstra, EdgeWeighted> g = new Graph<NodeDijkstra, EdgeWeighted>(NodeDijkstra.class);
        
        NodeDijkstra start = g.addAndGetNode(1);
        start.setReferenceObject(1);
        
        NodeDijkstra n1 = g.addAndGetNode(2);
        n1.setReferenceObject(2);
        NodeDijkstra n2 = g.addAndGetNode(3);
        n2.setReferenceObject(3);
        NodeDijkstra n3 = g.addAndGetNode(4);
        n3.setReferenceObject(4);
        
        NodeDijkstra end = g.addAndGetNode(5);
        end.setReferenceObject(5);
        
        g.addEdge(1, 2, createEdge(1.0f));
        g.addEdge(1, 3, createEdge(3.0f));
        g.addEdge(2, 5, createEdge(4.0f));
        g.addEdge(2, 3, createEdge(2.0f));
        g.addEdge(3, 4, createEdge(1.0f));
        g.addEdge(3, 5, createEdge(5.0f));
        g.addEdge(4, 5, createEdge(1.0f));
        
        // vyhledavaci algoritmus
        AStarSearch<NodeDijkstra, EdgeWeighted> astar = new AStarSearch<NodeDijkstra, EdgeWeighted>();
        
        List<NodeDijkstra> path = astar.search(g, null, null, start, end);        
        
        System.out.println("length: " + path.size());
    }
    
    private EdgeWeighted createEdge(float value) {
        EdgeWeighted edge = new EdgeWeighted();
        edge.setWeight(value);
    
        return edge;
    }
}
