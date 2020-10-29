package cz.caver.workspace;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class SaveContext {
    
    private Map<Object, Object> storables = new IdentityHashMap<>();
    
    public void addStorable(Object object, Object storable) {
        if (storables.containsKey(object)) {
            throw new IllegalStateException("Existing mapping can't be changed! Original: " + object);
        }
        storables.put(object, storable);
    }
    
    public <T> T getStorable(Object object, Class<T> type) {
        Object storable = storables.get(object);
        if (storable != null) {
            if (type.isInstance(storable)) {
                return type.cast(storable);
            } else {
                throw new IllegalStateException("Requested storable of type " + type.getName()
                        + ", but storable is of type " + storable.getClass().getName());
            }
        }
        return null;
    }
    
}
