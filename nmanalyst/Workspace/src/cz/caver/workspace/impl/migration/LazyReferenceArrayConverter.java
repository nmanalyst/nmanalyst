package cz.caver.workspace.impl.migration;

import cz.caver.workspace.migration.Referable;
import com.thoughtworks.xstream.converters.UnmarshallingContext;
import com.thoughtworks.xstream.converters.collections.ArrayConverter;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.impl.migration.LazyReferenceByIdUnmarshaller.ArrayItemReference;
import java.lang.reflect.Array;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class LazyReferenceArrayConverter extends ArrayConverter {

    public LazyReferenceArrayConverter(Mapper mapper) {
        super(mapper);
    }

    /**
     * Every array but a byte array: the save writes a byte array with XStream's own converter, as one base64 value,
     * which this converter (reading the elements as child nodes) would read as an empty array; declined, it loads with
     * the converter that wrote it.
     */
    @Override
    public boolean canConvert(Class type) {
        return super.canConvert(type) && type != byte[].class;
    }

    @Override
    public Object unmarshal(HierarchicalStreamReader reader, UnmarshallingContext context) {
        Object array = super.unmarshal(reader, context);
        Class<?> componentType = array.getClass().getComponentType();
        if (!componentType.isPrimitive()) {
            int length = Array.getLength(array);
            for (int index = 0; index < length; index++) {
                Object item = Array.get(array, index);
                if (item instanceof Referable) {
                    ArrayItemReference reference = (ArrayItemReference) ((Referable) item).getReference();
                    reference.set(array, index);
                }
            }
        }
        return array;
    }
    
}
