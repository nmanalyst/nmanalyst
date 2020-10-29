package com.caversoft.color;

/**
 * Representation of coloring type. It specifies the elements which are colored.
 * <p>
 * This class is immutable.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 */
public class ColoringType implements Comparable<ColoringType> {

    /**
     * Unique coloring type ID.
     */
    private final int id;
    /**
     * Priority of the coloring type. The lower value, the higher the priority.
     */
    private final int priority;
    /**
     * Name of the coloring type.
     */
    private final String name;
    /**
     * Flag, if type is accessible via coloring panel.
     */
    private final boolean hidden;

    public ColoringType(int id, int priority, String name, boolean hidden) {
        this.id = id;
        this.priority = priority;
        this.name = name;
        this.hidden = hidden;
    }

    public int getId() {
        return id;
    }

    public int getPriority() {
        return priority;
    }

    public String getName() {
        return name;
    }

    public boolean isHidden() {
        return hidden;
    }

    @Override
    public String toString() {
        return name;
    }

    @Override
    public int hashCode() {
        int hash = 3;
        // TODO JB: the ID was removed from the hashCode as it is not present in the equals either
        // TODO JB: adding it to equals broke several things
        //hash = 31 * hash + this.id;
        hash = 31 * hash + (this.name != null ? this.name.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final ColoringType other = (ColoringType) obj;
        if ((this.name == null) ? (other.name != null) : !this.name.equals(other.name)) {
            return false;
        }
        return true;
    }

    @Override
    public int compareTo(ColoringType o) {
        return priority - o.priority;
    }
    
}
