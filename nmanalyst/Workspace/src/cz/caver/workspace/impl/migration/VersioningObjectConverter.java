package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.converters.MarshallingContext;
import com.thoughtworks.xstream.converters.reflection.ReflectionConverter;
import com.thoughtworks.xstream.converters.reflection.ReflectionProvider;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.impl.TypeInfo;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class VersioningObjectConverter extends AbstractVersioningConverter {
    
    private final ReflectionConverter reflectionConverter;
    
    public VersioningObjectConverter(Set<TypeInfo> types, Mapper mapper, ReflectionProvider reflectionProvider) {
        super(types);
        reflectionConverter = new ReflectionConverter(mapper, reflectionProvider);
    }

    @Override
    protected void marshalImpl(Object source, HierarchicalStreamWriter writer, MarshallingContext context) {
        reflectionConverter.marshal(source, writer, context);
    }
    
}
