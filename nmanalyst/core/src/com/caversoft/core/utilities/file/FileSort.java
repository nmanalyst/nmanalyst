package com.caversoft.core.utilities.file;

import java.util.Collections;
import java.util.List;

/**
 * Sorting support.
 */
public class FileSort {

    /**
     * FileSort list on criteria defined by FileSortType.
     *
     * @param list list to be sorted
     * @param sortType sorting criteria
     */
    public static void sortList(List<String> list, FileSortType sortType) {
        if (sortType == FileSortType.NUMBERVALUE) {
            Collections.sort(list, new FileSuffixNumberComparator());
        } else if (sortType == FileSortType.ALPHABETICAL) {
            Collections.sort(list);
        }
    }
}
