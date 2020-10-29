package com.caversoft.configuration;

import com.thoughtworks.xstream.converters.MarshallingContext;
import com.thoughtworks.xstream.converters.UnmarshallingContext;
import com.thoughtworks.xstream.converters.collections.AbstractCollectionConverter;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import com.thoughtworks.xstream.mapper.Mapper;
import java.util.HashMap;
import java.util.Map;

/**
 * Package private class responsible for formating settings managed by
 * Configuration service into/from XML. It is used by XStream class when writing
 * or parsing settings XML file located in CAVER_HOME/settings directory.
 *
 * @author <author20@nmanalyst.invalid>
 */
class ConfigConverter extends AbstractCollectionConverter {

    public ConfigConverter(Mapper mapper) {
        super(mapper);
    }

    @Override
    @SuppressWarnings("rawtypes")
    public boolean canConvert(Class type) {
        if (type == null) {
            return false;
        }
        return type.equals(HashMap.class);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void marshal(Object o, HierarchicalStreamWriter writer, MarshallingContext context) {
        final Map<String, Object> map = (Map<String, Object>) o;

        for (final Map.Entry<String, Object> entry : map.entrySet()) {
            writer.startNode("entry");

            writer.addAttribute("key", entry.getKey());
            writeItem(entry.getValue(), context, writer);

            writer.endNode();
        }
    }

    @Override
    public Object unmarshal(HierarchicalStreamReader reader, UnmarshallingContext context) {
        Map<String, Object> map = new HashMap<>();

        while (reader.hasMoreChildren()) {
            reader.moveDown();
            String key = reader.getAttribute("key");

            reader.moveDown();
            Object value = readItem(reader, context, map);
            reader.moveUp();

            map.put(key, value);
            reader.moveUp();
        }
        return map;
    }
}
