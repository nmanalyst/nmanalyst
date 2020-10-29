package cz.caver.workspace.impl.dependency;

import cz.caver.workspace.Priority;
import cz.caver.workspace.impl.MemberInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class DependencyResolver {
    
    private static class Node {
        
        public MemberInfo member;
        public Priority priority;
        public int dependencies;

        public Node(MemberInfo member) {
            this.member = member;
            priority = member.getPriority();
            dependencies = member.getDependencies().size();
        }
        
        @Override
        public int hashCode() {
            return member.getType().hashCode();
        }

        @Override
        public boolean equals(Object obj) {
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            final Node other = (Node) obj;
            return member.getType().equals(other.member.getType());
        }
        
    }
    
    private static final Comparator<Node> PRIORITY_COMPARATOR = new Comparator<Node>() {
        @Override
        public int compare(Node o1, Node o2) {
            return o2.priority.getValue() - o1.priority.getValue();
        }
    };
    
    private List<Node> order = new ArrayList<>();
    private Map<Node, Set<Node>> graph = new HashMap<>();
    
    private Set<MemberInfo> members = new HashSet<>();
    
    public void addWorkspaceMember(MemberInfo member) {
        members.add(member);
    }
    
    public List<MemberInfo> resolve() throws CircularDependencyException {
        initGraph();
        order.clear();
        /** 
         * Modified topological sort algorithm.
         * @see http://en.wikipedia.org/wiki/Topological_sorting
         */
        Queue<Node> independent = new LinkedList<>();
        List<Node> roundOrder = new ArrayList<>();
        // Start with independent nodes
        for (Node node : graph.keySet()) {
            if (node.dependencies == 0) {
                roundOrder.add(node);
            }
        }
        sortByPriority(roundOrder);
        independent.addAll(roundOrder);
        // Process independent nodes and remove edges
        while (independent.isEmpty() == false) {
            Node node = independent.poll();
            order.add(node);
            // Remove all edges from processed node
            roundOrder.clear();
            for (Node edge : graph.get(node)) {
                edge.dependencies--;
                if (edge.dependencies == 0) {
                    // Dependencies were resolved
                    roundOrder.add(edge);
                }
            }
            sortByPriority(roundOrder);
            independent.addAll(roundOrder);
        }
        // Check whether graph was DAG
        List<Node> circularDependent = new ArrayList<>();
        for (Node node : graph.keySet()) {
            if (node.dependencies > 0) {
                circularDependent.add(node);
            }
        }
        if (circularDependent.isEmpty() == false) {
            throw new CircularDependencyException(unwrap(circularDependent));
        }
        return unwrap(order);
    }
    
    public List<MemberInfo> getOrder() {
        return unwrap(order);
    }
    
    private void initGraph() {
        graph.clear();
        // Add nodes
        Map<String, Node> nodesByName = new HashMap<>();
        for (MemberInfo member : members) {
            Node node = new Node(member);
            nodesByName.put(member.getTypeName(), node);
            graph.put(node, new HashSet<Node>());
        }
        // Add dependency edges
        for (MemberInfo member : members) {
            Node node = nodesByName.get(member.getTypeName());
            for (MemberInfo dependency : member.getDependencies()) {
                Node dependent = nodesByName.get(dependency.getTypeName());
                Set<Node> edges = graph.get(dependent);
                edges.add(node);
            }
        }
    }
    
    private void sortByPriority(List<Node> roundOrder) {
        Collections.sort(roundOrder, PRIORITY_COMPARATOR);
    }
    
    private List<MemberInfo> unwrap(List<Node> nodes) {
        List<MemberInfo> result = new ArrayList<>();
        for (Node node : nodes) {
            result.add(node.member);
        }
        return result;
    }
    
}
