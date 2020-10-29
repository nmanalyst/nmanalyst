package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.converters.UnmarshallingContext;
import com.thoughtworks.xstream.converters.collections.MapConverter;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.impl.migration.LazyReferenceByIdUnmarshaller.MapEntryReference;
import cz.caver.workspace.migration.Referable;
import java.util.Map;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class LazyReferenceMapConverter extends MapConverter {

    public LazyReferenceMapConverter(Mapper mapper) {
        super(mapper);
    }
    
    @Override
    public Object unmarshal(HierarchicalStreamReader reader, UnmarshallingContext context) {
        Map<?, ?> map = (Map<?, ?>) super.unmarshal(reader, context);
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Object key = entry.getKey();
            if (key instanceof Referable) {
                initReference((Referable) key, entry);
            }
            Object value = entry.getValue();
            if (value instanceof Referable) {
                initReference((Referable) value, entry);
            }
        }
        return map;
    }
    
    private void initReference(Referable referable, Map.Entry<?, ?> entry) {
        MapEntryReference reference = (MapEntryReference) referable.getReference();
        reference.setEntry(entry);
    }
    
}
