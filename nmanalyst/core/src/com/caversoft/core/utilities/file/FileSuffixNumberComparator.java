package com.caversoft.core.utilities.file;

import java.util.Comparator;

/**
 * Compares strings of two files ending with numbers. First are strings with no
 * number suffix, then by number value in suffix in ascending order.
 */
public class FileSuffixNumberComparator implements Comparator<String> {

    /**
     * Analyzes given string and separates number from the end of string.
     *
     * @param string string with interested number suffix
     * @return 0 if no number suffix, suffix value otherwise
     */
    private int getNumberSuffix(String string) {
        int resultNumber = 0, exponent = 0;
        //try to separate number from end of the string.
        for (int lastUnprocessedCharIndex = string.length() - 1;
                Character.isDigit(string.charAt(lastUnprocessedCharIndex));
                lastUnprocessedCharIndex--) {
            char ch = string.charAt(lastUnprocessedCharIndex);
            int numericValue = Character.getNumericValue(ch);
            resultNumber += (numericValue * Math.pow(10, exponent));
            exponent++;
        }
        return resultNumber;
    }

    @Override
    public int compare(String s1, String s2) {
        String fileString1 = s1.substring(s1.lastIndexOf(System.getProperty("file.separator")) + 1);
        String fileString2 = s2.substring(s2.lastIndexOf(System.getProperty("file.separator")) + 1);
        return getNumberSuffix(fileString1) - getNumberSuffix(fileString2);
    }
}
