package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.converters.ConversionException;
import com.thoughtworks.xstream.converters.Converter;
import com.thoughtworks.xstream.converters.ConverterLookup;
import com.thoughtworks.xstream.core.ReferenceByIdUnmarshaller;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.migration.MigrationException;
import cz.caver.workspace.migration.Referable;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class LazyReferenceByIdUnmarshaller extends ReferenceByIdUnmarshaller {
    
    private Map<Long, Object> objects = new HashMap<>();
    private Set<Reference> references = new HashSet<>();
    
    public LazyReferenceByIdUnmarshaller(Object root, HierarchicalStreamReader reader,
            ConverterLookup converterLookup, Mapper mapper) {
        super(root, reader, converterLookup, mapper);
    }

    @SuppressWarnings("rawtypes")
    @Override
    protected Object convert(Object parent, Class type, Converter converter) {
        String idAttribute = getMapper().aliasForSystemAttribute("id");
        String id = reader.getAttribute(idAttribute);
        Object result;
        try {
            result = super.convert(parent, type, converter);
            if (id != null) {
                objects.put(Long.parseLong(id), result);
            }
        } catch (ConversionException e) {
            String referenceAttribute = getMapper().aliasForSystemAttribute("reference");
            String reference = reader.getAttribute(referenceAttribute);
            if (reference != null) {
                try {
                    Referable referable = MigrationUtils.newReferable(type);
                    referable.setReference(newReference(referable, parent, reference));
                    result = referable;
                } catch (MigrationException ex) {
                    throw new ConversionException(ex);
                }
            } else {
                throw e;
            }
        }
        return result;
    }
    
    private Reference newReference(Referable referable, Object parent, String reference) {
        Reference result;
        if (parent == null) {
            // Parent is array, see ArrayConverter in XStream
            result = new ArrayItemReference(reference);
        } else if (parent instanceof Collection<?>) {
            result = new CollectionItemReference((Collection<?>) parent, referable, reference);
        } else if (parent instanceof Map<?, ?>) {
            result = new MapEntryReference((Map<?, ?>) parent, referable, reference);
        } else {
            // Parent is class
            Class<?> parentType = parent.getClass();
            String fieldName = getMapper().realMember(parentType, reader.getNodeName());
            try {
                Field field = parentType.getDeclaredField(fieldName);
                result = new FieldReference(field, parent, reference);
            } catch (NoSuchFieldException | SecurityException ex) {
                throw new ConversionException(ex);
            }
        }
        references.add(result);
        return result;
    }
    
    public void resolveLazyReferences() {
        for (Reference reference : references) {
            Object object = objects.get(reference.id);
            reference.resolve(object);
        }
    }
    
    private abstract static class Reference {
        
        protected Referable referable;
        protected long id;
        
        public Reference(String reference) {
            this(null, reference);
        }
        
        public Reference(Referable referable, String reference) {
            this.referable = referable;
            id = Long.parseLong(reference);
        }
        
        public abstract void resolve(Object object);
        
    }
    
    public static class ArrayItemReference extends Reference {
        
        private Object array;
        private int index;

        public ArrayItemReference(String reference) {
            super(reference);
        }
        
        public void set(Object array, int index) {
            this.array = array;
            this.index = index;
        }
        
        @Override
        public void resolve(Object object) {
            Array.set(array, index, object);
        }
        
    }
    
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static class CollectionItemReference extends Reference {
        
        private Collection collection;

        public CollectionItemReference(Collection<?> collection, Referable item, String reference) {
            super(item, reference);
            this.collection = collection;
        }

        @Override
        public void resolve(Object object) {
            if (collection instanceof List<?>) {
                List list = (List) collection;
                for (int index = 0; index < list.size(); index++) {
                    if (referable.equals(list.get(index))) {
                        list.set(index, object);
                        break;
                    }
                }
            } else {
                collection.remove(referable);
                collection.add(object);
            }
        }
        
    }
    
    @SuppressWarnings("rawtypes")
    public static class MapEntryReference extends Reference {
        
        private Map map;
        private Map.Entry entry;
        
        public MapEntryReference(Map<?, ?> map, Referable keyOrValue, String reference) {
            super(keyOrValue, reference);
            this.map = map;
        }
        
        public void setEntry(Map.Entry<?, ?> entry) {
            this.entry = entry;
        }
        
        @SuppressWarnings("unchecked")
        @Override
        public void resolve(Object object) {
            Object key = entry.getKey();
            if (referable.equals(key)) {
                // Reference is key
                map.remove(key);
                map.put(object, entry.getValue());
            } else {
                // Reference is value
                entry.setValue(object);
            }
        }
        
    }
    
    private static class FieldReference extends Reference {
        
        private Field field;
        private Object definedIn;

        public FieldReference(Field field, Object definedIn, String reference) {
            super(null, reference);
            this.field = field;
            this.definedIn = definedIn;
        }
        
        @Override
        public void resolve(Object object) {
            try {
                field.setAccessible(true);
                field.set(definedIn, object);
            } catch (IllegalArgumentException | IllegalAccessException e) {
                throw new ConversionException(e);
            }
        }
        
    }
    
}
