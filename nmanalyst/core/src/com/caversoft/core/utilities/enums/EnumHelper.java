package com.caversoft.core.utilities.enums;

import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
@SuppressWarnings("rawtypes")
public class EnumHelper {

    public static <T extends Enum<T>> T getValueByName(Class<T> cls, String name) {
        return Enum.valueOf(cls, name);
    }

    /**
     *
     * @param c
     * @return
     */
    public static List<String> getEnumFields(Class c) {
        Object[] objs = c.getEnumConstants();

        List<String> set = new ArrayList<>();
        for (Object o : objs) {
            set.add(o.toString());
        }

        return set;
    }
    
//    public static List<String> getEnumNames(Class c) {
//        Object[] objs = c.getEnumConstants();
//
//        List<String> set = new ArrayList<>();
//        for (Object o : objs) {
//            set.add(o.toString());
//        }
//
//        return set;
//    }
}
