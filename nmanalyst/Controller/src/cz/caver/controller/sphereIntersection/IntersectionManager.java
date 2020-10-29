package cz.caver.controller.sphereIntersection;

import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector4f;
import org.openide.util.lookup.ServiceProvider;

/**
 * TODO comment
 * 
 * @author xkotry
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = IntersectionManager.class)
public class IntersectionManager {

    private Map<Structure, List<Integer>> lists1 = new HashMap<>();
    private Map<Structure, List<Integer>> lists2 = new HashMap<>();
    private Map<Structure, List<Vector4f>> lists1v4 = new HashMap<>();
    private Map<Structure, List<Vector4f>> lists2v4 = new HashMap<>();
    
    private List<IntersectionChangedListener> listeners = new ArrayList<>();

    public void defineList(Structure struct, List<Integer> list1, List<Integer> list2) {
        lists1.put(struct, list1);
        lists2.put(struct, list2);
        fireChangeEvent(struct);        
    }

    public void defineListv4(Structure struct, List<Vector4f> list1, List<Vector4f> list2) {
        lists1v4.put(struct, list1);
        lists2v4.put(struct, list2);
        fireChangeEvent(struct);        
    }

    public void remove(Structure structure) {
        lists1.remove(structure);
        lists2.remove(structure);
        lists1v4.remove(structure);
        lists2v4.remove(structure);
        fireChangeEvent(structure);
    }
    
    public List<Integer> getList1(Structure structure) {
        return lists1.get(structure);
    }

    public List<Integer> getList2(Structure structure) {
        return lists2.get(structure);
    }

    public List<Vector4f> getList1v4(Structure structure) {
        return lists1v4.get(structure);
    }

    public List<Vector4f> getList2v4(Structure structure) {
        return lists2v4.get(structure);
    }
    
    public void addChangeListener(IntersectionChangedListener listener) {
        listeners.add(listener);
    }

    private void fireChangeEvent(Structure structure) {
        for (IntersectionChangedListener listener : listeners) {
            listener.intersectionChanged(structure);
        }
    }
    
}
