package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.converters.reflection.FieldKey;
import com.thoughtworks.xstream.converters.reflection.FieldKeySorter;
import com.thoughtworks.xstream.core.Caching;
import com.thoughtworks.xstream.io.StreamException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Patched default implementation (SortableFieldKeySorter) which ignores order
 * for fields that won't be serialized. Must be used with FieldDictionary!
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public class PersistentFieldKeySorter implements FieldKeySorter, Caching {

    private final Map map = new HashMap();

    @Override
    public Map sort(Class type, Map keyedByFieldKey) {
        if (map.containsKey(type)) {
            Map result = new LinkedHashMap();
            Set includedFieldKeys = new HashSet();
            List omittedFieldKeys = new ArrayList();
            for (Object entry : keyedByFieldKey.entrySet()) {
                Map.Entry fieldEntry = (Map.Entry) entry;
                FieldKey fieldKey = (FieldKey) fieldEntry.getKey();
                Field field = (Field) fieldEntry.getValue();
                if (Modifier.isTransient(field.getModifiers())) {
                    omittedFieldKeys.add(fieldKey);
                } else if (Modifier.isStatic(field.getModifiers())) {
                    omittedFieldKeys.add(fieldKey);
                } else {
                    includedFieldKeys.add(fieldKey);
                }
            }
            List fieldKeys = new ArrayList(includedFieldKeys);
            Collections.sort(fieldKeys, (Comparator)map.get(type));
            for (int i = 0; i < fieldKeys.size(); i++) {
                result.put(fieldKeys.get(i), keyedByFieldKey.get(fieldKeys.get(i)));
            }
            // Include omitted fields at end
            for (int i = 0; i < omittedFieldKeys.size(); i++) {
                result.put(omittedFieldKeys.get(i), keyedByFieldKey.get(omittedFieldKeys.get(i)));
            }
            return result;
        } else {
            return keyedByFieldKey;
        }
    }

    public void registerFieldOrder(Class type, List<String> fields) {
        map.put(type, new FieldComparator(fields.toArray(new String[] {})));
    }
    
    public void registerFieldOrder(Class type, String[] fields) {
        map.put(type, new FieldComparator(fields));
    }

    private static class FieldComparator implements Comparator {

        private final String[] fieldOrder;

        public FieldComparator(String[] fields) {
            this.fieldOrder = fields;
        }

        public int compare(String first, String second) {
            int firstPosition = -1;
            int secondPosition = -1;
            for (int i = 0; i < fieldOrder.length; i++) {
                if (fieldOrder[i].equals(first)) {
                    firstPosition = i;
                }
                if (fieldOrder[i].equals(second)) {
                    secondPosition = i;
                }
            }
            if (firstPosition == -1 && secondPosition == -1) {
                // fields not defined!!!
                throw new StreamException("You have not given XStream a list of all fields to be serialized."
                        + "Fields " + first + ", " + second + " not defined.");
            } else if (firstPosition == -1) {
                // field not defined!!!
                throw new StreamException("You have not given XStream a list of all fields to be serialized."
                        + "Field " + first + " not defined.");
            } else if (secondPosition == -1) {
                // field not defined!!!
                throw new StreamException("You have not given XStream a list of all fields to be serialized. "
                        + "Field " + second + " not defined.");
            }
            return firstPosition - secondPosition;
        }

        @Override
        public int compare(Object firstObject, Object secondObject) {
            FieldKey first = (FieldKey)firstObject, second = (FieldKey)secondObject;
            return compare(first.getFieldName(), second.getFieldName());
        }

    }

    @Override
    public void flushCache() {
        map.clear();
    }
}

