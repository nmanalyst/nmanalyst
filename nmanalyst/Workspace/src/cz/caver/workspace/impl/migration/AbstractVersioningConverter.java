package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.converters.Converter;
import com.thoughtworks.xstream.converters.MarshallingContext;
import com.thoughtworks.xstream.converters.UnmarshallingContext;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.impl.TypeInfo;
import cz.caver.workspace.migration.MigrationConstants;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class AbstractVersioningConverter implements Converter {

    protected Map<Class<?>, TypeInfo> types = new HashMap<>();

    public AbstractVersioningConverter(Set<TypeInfo> types) {
        for (TypeInfo type : types) {
            this.types.put(type.getType(), type);
        }
    }
    
    @Override
    public void marshal(Object source, HierarchicalStreamWriter writer, MarshallingContext context) {
        TypeInfo type = types.get(source.getClass());
        writer.addAttribute(MigrationConstants.UUID_ATTRIBUTE, type.getUUID().toString());
        marshalImpl(source, writer, context);
    }
    
    protected abstract void marshalImpl(Object source, HierarchicalStreamWriter writer, MarshallingContext context);
    
    @Override
    public Object unmarshal(HierarchicalStreamReader reader, UnmarshallingContext context) {
        throw new UnsupportedOperationException("Converter supports only marshalling.");
    }
    
    @SuppressWarnings("rawtypes")
    @Override
    public boolean canConvert(Class type) {
        return types.containsKey(type);
    }
    
}
