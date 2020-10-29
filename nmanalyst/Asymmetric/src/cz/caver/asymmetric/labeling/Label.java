package cz.caver.asymmetric.labeling;

/**
 *
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
public class Label implements Comparable<Label> {

    private int id;
    private int area;

    public Label(int id) {
        this.id = id;
        area = 0;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getArea() {
        return area;
    }

    public void increment() {
        area++;
    }
    
    public void increment(int count) {
        area += count;
    }

    public void merge(Label other) {
        id = Math.min(id, other.id);
        area = area + other.area;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final Label other = (Label) obj;
        if (this.id != other.id) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 3;
        hash = 43 * hash + this.id;
        return hash;
    }

    @Override
    public int compareTo(Label other) {
        if (id < other.id) {
            return -1;
        } else if (id == other.id) {
            return 0;
        } else {
            return 1;
        }
    }
}
