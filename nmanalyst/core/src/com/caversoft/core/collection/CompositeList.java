package com.caversoft.core.collection;

import java.util.AbstractList;
import java.util.List;

/**
 * Provides <b>read-only</b> view of two lists without the need of copying their
 * values.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class CompositeList<E> extends AbstractList<E> {

    private List<E> list1;
    private List<E> list2;

    public CompositeList(List<E> list1, List<E> list2) {
        this.list1 = list1;
        this.list2 = list2;
    }
    
    @Override
    public E get(int index) {
        int size1 = list1.size();
        if (index < size1) {
            return list1.get(index);
        } else {
            return list2.get(index - size1);
        }
    }

    @Override
    public int size() {
        return list1.size() + list2.size();
    }
    
}
