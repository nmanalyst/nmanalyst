package cz.caver.workspace.impl.migration;

import com.caversoft.log.Log;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.converters.MarshallingContext;
import com.thoughtworks.xstream.converters.UnmarshallingContext;
import com.thoughtworks.xstream.converters.enums.EnumConverter;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.impl.TypeInfo;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class VersioningEnumConverter extends AbstractVersioningConverter {
    
    private final Log log = new Log(VersioningEnumConverter.class);
    private final EnumConverter enumConverter = new EnumConverter();
    
    public VersioningEnumConverter(Set<TypeInfo> types) {
        super(types);
    }
    
    @SuppressWarnings("rawtypes")
    @Override
    public boolean canConvert(Class type) {
        return super.canConvert(type) && enumConverter.canConvert(type);
    }

    @Override
    protected void marshalImpl(Object source, HierarchicalStreamWriter writer, MarshallingContext context) {
        Enum<?> value = (Enum<?>) source;
        XStreamAlias alias = null;
        try {
            Field field = source.getClass().getField(value.name());
            alias = field.getAnnotation(XStreamAlias.class);
        } catch (NoSuchFieldException | SecurityException ex) {
            // Should not happen
            log.error(ex.getMessage());
        }
        if (alias != null) {
            writer.setValue(alias.value());
        } else {
            log.warn("Marshalling field " + source.getClass().getName() + "." + value.name() + " by name");
            enumConverter.marshal(source, writer, context);
        }
    }
    
    @Override
    public Object unmarshal(HierarchicalStreamReader reader, UnmarshallingContext context) {
        Class<?> type = context.getRequiredType();
        if (type.getSuperclass() != Enum.class) {
            type = type.getSuperclass(); // polymorphic enums
        }
        Map<String, String> names = new HashMap<>();
        for (Field field : type.getFields()) {
            if (!field.isEnumConstant()) {
                // this is ok, since XStream serializes only enum names
                continue;
            }
            XStreamAlias alias = field.getAnnotation(XStreamAlias.class);
            if (alias == null) {
                log.warn("Field " + field + " is not annotated with XStreamAlias");
                continue;
            }
            names.put(alias.value(), field.getName());
        }
        String alias = reader.getValue();
        String name = names.get(alias);
        if (name == null) {
            log.error("Alias " + alias + " not found in " + type.getName());
            name = alias;
        }
        try {
            @SuppressWarnings("rawtypes")
            final Class rawType = type;
            @SuppressWarnings("unchecked")
            final Enum<?> enumValue = Enum.valueOf(rawType, name);
            return enumValue;
        } catch (final IllegalArgumentException e) {
            // failed to find it, do a case insensitive match
            for (final Enum<?> c : (Enum<?>[])type.getEnumConstants()) {
                if (c.name().equalsIgnoreCase(name)) {
                    return c;
                }
            }
            // all else failed
            throw e;
        }
    }
    
}
