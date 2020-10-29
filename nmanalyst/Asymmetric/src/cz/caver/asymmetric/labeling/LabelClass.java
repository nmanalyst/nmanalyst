package cz.caver.asymmetric.labeling;

import java.util.Collections;
import java.util.Iterator;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 *
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
public class LabelClass implements Iterable<Label> {

    private int area = 0;
    private SortedSet<Label> labels = new TreeSet<>();

    public LabelClass(Label label) {
        labels.add(label);
    }

    public boolean add(Label label) {
        return labels.add(label);
    }

    public boolean contains(Label label) {
        return labels.contains(label);
    }

    public Label first() {
        return labels.first();
    }

    public void merge(LabelClass other) {
        for (Label label : other) {
            labels.add(label);
        }
    }

    public int getId() {
        return labels.first().getId();
    }

    public int getArea() {
        if (area == 0) {
            for (Label label : labels) {
                area = area + label.getArea();
            }
        }
        return area;
    }

    public void resolve(int id) {
        labels.retainAll(Collections.singleton(labels.first()));
        labels.first().setId(id);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final LabelClass other = (LabelClass) obj;
        if (this.labels != other.labels && (this.labels == null || !this.labels.equals(other.labels))) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 3;
        hash = 67 * hash + (this.labels != null ? this.labels.hashCode() : 0);
        return hash;
    }

    @Override
    public Iterator<Label> iterator() {
        return labels.iterator();
    }
}
