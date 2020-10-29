package cz.caver.workspace;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class LoadContext {
    
    private Map<Object, Object> objects = new IdentityHashMap<>();
    
    public void addObject(Object storable, Object object) {
        if (objects.containsKey(storable)) {
            throw new IllegalStateException("Existing mapping can't be changed! Storable: " + storable);
        }
        objects.put(storable, object);
    }
    
    public <T> T getObject(Object storable, Class<T> type) {
        Object object = objects.get(storable);
        if (object != null) {
            if (type.isInstance(object)) {
                return type.cast(object);
            } else {
                throw new IllegalStateException("Requested object of type " + type.getName()
                        + ", but object is of type " + object.getClass().getName());
            }
        }
        return null;
    }
    
}
