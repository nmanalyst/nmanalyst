package com.caversoft.core.utilities.strings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StringUtilities {

    /**
     * Due to C# substring functionality.
     *
     * @param str
     * @param start
     * @param length
     * @return
     */
    public static String substrByLength(String str, int start, int length) {
        return str.substring(start, start + length);
    }

    public static String concat(String delimiter, Set<String> strings) {
        return concat(delimiter, new ArrayList<>(strings));
    }

    public static String concat(String delimiter, char[] characters) {
        List<String> strs = new ArrayList<>();

        for (char ch : characters) {
            strs.add(Character.toString(ch));
        }

        return concat(delimiter, strs);
    }

    public static String concat(String delimiter, List<String> strings) {
        StringBuilder sb = new StringBuilder();
        if (strings.size() > 0) {
            sb.append(strings.get(0));
            for (int i = 1; i < strings.size(); i++) {
                sb.append(delimiter);
                sb.append(strings.get(i));
            }
        }
        return sb.toString();
    }

    public static String concat(String delimiter, String[] strings) {
        return concat(delimiter, Arrays.asList(strings));
    }

    public static boolean isNumeric(String str) {
        try {
            double d = Double.parseDouble(str);
        } catch (NumberFormatException nfe) {
            return false;
        }
        return true;
    }

    public static List<Integer> parseCSVToInt(String input) {
        List<Integer> values = new ArrayList<>();
        String[] csv = input.split(",");
        for (String v : csv) {
            try {
                values.add(Integer.parseInt(v) - 1);
            } catch (NumberFormatException ex) {
            }
        }
        return values;
    }
    
}
