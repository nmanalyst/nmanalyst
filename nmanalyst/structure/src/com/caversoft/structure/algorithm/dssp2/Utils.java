package com.caversoft.structure.algorithm.dssp2;

import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class Utils {
    
    public static <T> void addAllBeforeFirst(Deque<T> deque, Deque<T> other) {
        Iterator<T> it = other.descendingIterator();
        while (it.hasNext()) {
            deque.addFirst(it.next());
        }
    }
    
    public static <T> void addAllAfterLast(Deque<T> deque, Deque<T> other) {
        for (T e : other) {
            deque.addLast(e);
        }
    }
    
    public static <T> T getLast(List<T> list) {
        return list.get(list.size() - 1);
    }
    
}
