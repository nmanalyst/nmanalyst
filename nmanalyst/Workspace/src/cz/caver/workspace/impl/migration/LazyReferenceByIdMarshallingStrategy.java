package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.converters.ConverterLookup;
import com.thoughtworks.xstream.converters.DataHolder;
import com.thoughtworks.xstream.core.AbstractTreeMarshallingStrategy;
import com.thoughtworks.xstream.core.TreeMarshaller;
import com.thoughtworks.xstream.core.TreeUnmarshaller;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import com.thoughtworks.xstream.mapper.Mapper;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class LazyReferenceByIdMarshallingStrategy extends AbstractTreeMarshallingStrategy {

    private LazyReferenceByIdUnmarshaller unmarshaller;
    
    public static void registerConverters(XStream xs) {
        xs.registerConverter(new LazyReferenceArrayConverter(xs.getMapper()));
        xs.registerConverter(new LazyReferenceMapConverter(xs.getMapper()));
    }
    
    @Override
    public Object unmarshal(Object root, HierarchicalStreamReader reader, DataHolder dataHolder, ConverterLookup converterLookup, Mapper mapper) {
        Object result = super.unmarshal(root, reader, dataHolder, converterLookup, mapper);
        unmarshaller.resolveLazyReferences();
        return result;
    }
    
    @Override
    protected TreeUnmarshaller createUnmarshallingContext(Object root, HierarchicalStreamReader reader, ConverterLookup converterLookup, Mapper mapper) {
        unmarshaller = new LazyReferenceByIdUnmarshaller(root, reader, converterLookup, mapper);
        return unmarshaller;
    }

    @Override
    protected TreeMarshaller createMarshallingContext(HierarchicalStreamWriter writer, ConverterLookup converterLookup, Mapper mapper) {
        throw new UnsupportedOperationException("This strategy supports only unmarshalling.");
    }
    
}
