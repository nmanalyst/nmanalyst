package cz.caver.nma.computation;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A range of a tunnel's spheres for the SNMV ranking: the first and the last sphere, both included, in the numbers the
 * Single Mode Chart gives its rows (the sphere's place in the tunnel's reference snapshot, from 0).
 *
 * <p>
 * No range (null wherever one is held) is the whole tunnel, the ranking as it always was. A range never stretches or
 * cuts itself to fit a tunnel: a range that does not fit is refused where it meets the tunnel, with a message.</p>
 */
public final class SphereRange {

    private final int first;
    private final int last;

    private SphereRange(int first, int last) {
        this.first = first;
        this.last = last;
    }

    /**
     * @param first the first sphere, from 0
     * @param last the last sphere, not before the first
     * @return the range
     * @throws IllegalArgumentException when first is below 0 or after last
     */
    public static SphereRange of(int first, int last) {
        if (first < 0 || last < first) {
            throw new IllegalArgumentException("No sphere range from " + first + " to " + last
                    + ": the first sphere must be 0 or more and not after the last.");
        }
        return new SphereRange(first, last);
    }

    public int getFirst() {
        return first;
    }

    public int getLast() {
        return last;
    }

    /** @return how many spheres the range holds */
    public int size() {
        return last - first + 1;
    }

    /** @return whether a tunnel of that many spheres holds the range's last sphere */
    public boolean fits(int sphereCount) {
        return last < sphereCount;
    }

    /** @return the words that name the range, "spheres 38 to 55" */
    public String label() {
        return "spheres " + first + " to " + last;
    }

    /** @return the range as a RANK_DUMP field value, "38-55" */
    public String dumpField() {
        return first + "-" + last;
    }

    /** @return the range as a workspace stores it: its first and last sphere */
    public List<Integer> toStored() {
        return Collections.unmodifiableList(Arrays.asList(first, last));
    }

    /**
     * @param stored a stored range: its first and last sphere, or null
     * @return the range, or null (the whole tunnel) when none is stored
     * @throws IllegalArgumentException when the stored form is not two spheres in order
     */
    public static SphereRange fromStored(List<Integer> stored) {
        if (stored == null) {
            return null;
        }
        if (stored.size() != 2 || stored.get(0) == null || stored.get(1) == null
                || stored.get(0) < 0 || stored.get(1) < stored.get(0)) {
            throw new IllegalArgumentException("The stored sphere range " + stored + " is not a first and a last sphere in order.");
        }
        return new SphereRange(stored.get(0), stored.get(1));
    }

    /**
     * The settings dialog's check of its two fields against the tunnel's spheres.
     *
     * @param fromText the From field's text
     * @param toText the To field's text
     * @param sphereCount the tunnel's spheres; 0 or less when not known
     * @return null when the two texts give a range the tunnel holds, otherwise the message that says why not
     */
    public static String refusal(String fromText, String toText, int sphereCount) {
        if (sphereCount <= 0) {
            return "The tunnel's spheres are not known: only the whole tunnel can be ranked.";
        }
        Integer from = wholeNumber(fromText);
        if (from == null) {
            return "From sphere must be a whole number from 0 to " + (sphereCount - 1) + ".";
        }
        Integer to = wholeNumber(toText);
        if (to == null) {
            return "To sphere must be a whole number from 0 to " + (sphereCount - 1) + ".";
        }
        for (int value : new int[]{from, to}) {
            if (value < 0 || value >= sphereCount) {
                return "Sphere " + value + " is outside this tunnel, whose spheres are 0 to " + (sphereCount - 1) + ".";
            }
        }
        if (from > to) {
            return "From sphere " + from + " is after To sphere " + to + ".";
        }
        return null;
    }

    /**
     * @return the range the two texts give
     * @throws IllegalArgumentException with {@link #refusal}'s message when they give none
     */
    public static SphereRange parse(String fromText, String toText, int sphereCount) {
        String refused = refusal(fromText, toText, sphereCount);
        if (refused != null) {
            throw new IllegalArgumentException(refused);
        }
        return new SphereRange(wholeNumber(fromText), wholeNumber(toText));
    }

    private static Integer wholeNumber(String text) {
        if (text == null) {
            return null;
        }
        String t = text.trim();
        if (!t.matches("-?[0-9]{1,9}")) {
            return null;
        }
        return Integer.valueOf(t);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof SphereRange)) {
            return false;
        }
        SphereRange r = (SphereRange) o;
        return first == r.first && last == r.last;
    }

    @Override
    public int hashCode() {
        return 31 * first + last;
    }

    @Override
    public String toString() {
        return "SphereRange[" + first + " to " + last + "]";
    }
}
