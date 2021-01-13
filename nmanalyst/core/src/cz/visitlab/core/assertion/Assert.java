package cz.visitlab.core.assertion;

import java.util.Collection;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * A set of assertion methods useful for writing run time tests.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Assert {

//==============================================================================
// NULL 
//==============================================================================
    /**
     * Checks a specified {@code object} reference and throws a {@link NullPointerException} if it is {@code null}. This
     * method is specifically designed for testing method arguments.
     *
     * @param object the object reference to check for nullity
     * @param <T>    the type of the reference
     *
     * @return the tested {@code object}
     *
     * @throws NullPointerException if the {@code object} is {@code null}
     * @deprecated please use lombok.NonNull instead
     */
    public static <T> T nonNullArg(T object) {
        return Assert.nonNullArgument(object, "");
    }

    /**
     * Checks a specified {@code object} reference and throws a {@link NullPointerException} if it is {@code null}. This
     * method is specifically designed for testing method arguments.
     * <p>
     * The thrown exception contains a customize message specifying the name (passed by the second parameter) of the
     * argument that was {@code null}.
     *
     * @param object the object reference to check for nullity
     * @param name   the name of the argument to use in the error message
     * @param <T>    the type of the reference
     *
     * @return the tested {@code object}
     *
     * @throws NullPointerException if the {@code object} is {@code null}
     *
     * @deprecated please use lombok.NonNull instead
     */
    public static <T> T nonNullArgument(T object, String name) {
        return Objects.requireNonNull(object, String.format("The argument %s is not allowed to be null.", name));
    }

    /**
     * Checks a specified {@code collection} and throws a {@link NullPointerException} if it contains {@code null}
     * values.
     * <p>
     * The thrown exception contains a customize message specifying the name (passed by the second parameter) of the
     * collection that contains {@code null} values.
     *
     * @param collection the collection to test
     * @param name       the name of the argument to use in the error message
     * @param <T>        the type of the collection
     *
     * @return the tested {@code collection}
     *
     * @throws NullPointerException if the {@code collection} contains {@code null} values
     */
    public static <T extends Collection<?>> T nonNullValues(T collection, String name) {
        if (collection != null && collection.contains(null)) {
            String message = name == null || name.isEmpty()
                    ? "The collection contains null values wich is not allowed."
                    : String.format("The collection ('%s') contains null values wich is not allowed.", name);
            throw new NullPointerException(message);
        }
        return collection;
    }

//==============================================================================
// EMPTY 
//==============================================================================
    /**
     * Checks a specified {@code string} and throws an {@link IllegalArgumentException} if it is empty.
     * <p>
     * The thrown exception contains a message specifying the name (passed by the second parameter) of the string that
     * was empty.
     *
     * @param string the string reference to check
     * @param name   the name of the argument to use in the error message
     *
     * @return {@code string} if not {@code null} or empty
     *
     * @throws IllegalArgumentException if {@code object} is {@code null}
     */
    public static String nonEmpty(String string, String name) {
        Assert.nonNullArg(string); // cannot be null
        if (string.isEmpty()) {
            String message = name == null || name.isEmpty()
                    ? "The string is empty."
                    : String.format("The string '%s' is empty.", name);
            throw new IllegalArgumentException(message);
        }
        return string;
    }

    /**
     * Checks a specified {@code collection} and throws an {@link IllegalArgumentException} if it is empty.
     *
     * @param <T>        the collection type
     * @param collection the collection to test
     *
     * @return the tested {@code collection}
     *
     * @throws IllegalArgumentException if the collection is empty
     */
    public static <T extends Collection<?>> T nonEmpty(T collection) {
        return Assert.nonEmpty(collection, null);
    }

    /**
     * Checks a specified {@code collection} and throws an {@link IllegalArgumentException} if it is empty.
     * <p>
     * The thrown exception contains a message specifying the name (passed by the second parameter) of the collection
     * that was empty.
     *
     * @param <T>        the collection type
     * @param collection the collection to test
     * @param name       the name of the argument to use in the error message
     *
     * @return the tested {@code collection}
     *
     * @throws IllegalArgumentException if the collection is empty
     */
    public static <T extends Collection<?>> T nonEmpty(T collection, String name) {
        Assert.nonNullArgument(collection, name); // cannot be null
        if (collection.isEmpty()) {
            String message = name == null || name.isEmpty()
                    ? "The collection is empty."
                    : String.format("The collection '%s' is empty.", name);
            throw new IllegalArgumentException(message);

        }
        return collection;
    }

    /**
     * Checks a specified {@code array} and throws an {@link IllegalArgumentException} if it is empty.
     * <p>
     * The thrown exception contains a message specifying the name (passed by the second parameter) of the array that
     * was empty.
     *
     * @param <T>   the array type
     * @param array the array to test
     * @param name  the name of the argument to use in the error message
     *
     * @return the tested {@code array}
     *
     * @throws IllegalArgumentException if the array is empty
     */
    public static <T> T[] nonEmpty(T[] array, String name) {
        Assert.nonNullArgument(array, name); // cannot be null
        if (array.length == 0) {

            String message = name == null || name.isEmpty()
                    ? "The collection is empty."
                    : String.format("The collection '%s' is empty.", name);
            throw new IllegalArgumentException(message);

        }
        return array;
    }

    /**
     * Checks a specified {@code array} and throws an {@link IllegalArgumentException} if it is empty.
     * <p>
     * The thrown exception contains a message specifying the name (passed by the second parameter) of the array that
     * was empty.
     *
     * @param array the array to test
     * @param name  the name of the argument to use in the error message
     *
     * @return the tested {@code array}
     *
     * @throws IllegalArgumentException if the array is empty
     */
    public static char[] nonEmpty(char[] array, String name) {
        if (array.length == 0) {
            String message = name == null || name.isEmpty()
                    ? "The array is empty."
                    : String.format("The array '%s' is empty.", name);
            throw new IllegalArgumentException(message);
        }
        return array;
    }

    /**
     * Checks a specified {@code array} and throws an {@link IllegalArgumentException} if it is empty.
     * <p>
     * The thrown exception contains a message specifying the name (passed by the second parameter) of the array that
     * was empty.
     *
     * @param array the array to test
     * @param name  the name of the argument to use in the error message
     *
     * @return the tested {@code array}
     *
     * @throws IllegalArgumentException if the array is empty
     */
    public static int[] nonEmpty(int[] array, String name) {
        if (array.length == 0) {
            String message = name == null || name.isEmpty()
                    ? "The array is empty."
                    : String.format("The array '%s' is empty.", name);
            throw new IllegalArgumentException(message);
        }
        return array;
    }

    /**
     * Checks a specified {@code array} and throws an {@link IllegalArgumentException} if it is empty.
     * <p>
     * The thrown exception contains a message specifying the name (passed by the second parameter) of the array that
     * was empty.
     *
     * @param array the array to test
     * @param name  the name of the argument to use in the error message
     *
     * @return the tested {@code array}
     *
     * @throws IllegalArgumentException if the array is empty
     */
    public static long[] nonEmpty(long[] array, String name) {
        if (array.length == 0) {
            String message = name == null || name.isEmpty()
                    ? "The array is empty."
                    : String.format("The array '%s' is empty.", name);
            throw new IllegalArgumentException(message);
        }
        return array;
    }

    /**
     * Checks a specified {@code array} and throws an {@link IllegalArgumentException} if it is empty.
     * <p>
     * The thrown exception contains a message specifying the name (passed by the second parameter) of the array that
     * was empty.
     *
     * @param array the array to test
     * @param name  the name of the argument to use in the error message
     *
     * @return the tested {@code array}
     *
     * @throws IllegalArgumentException if the array is empty
     */
    public static float[] nonEmpty(float[] array, String name) {
        if (array.length == 0) {
            String message = name == null || name.isEmpty()
                    ? "The array is empty."
                    : String.format("The array '%s' is empty.", name);
            throw new IllegalArgumentException(message);
        }
        return array;
    }

    /**
     * Checks a specified {@code array} and throws an {@link IllegalArgumentException} if it is empty.
     * <p>
     * The thrown exception contains a message specifying the name (passed by the second parameter) of the array that
     * was empty.
     *
     * @param array the array to test
     * @param name  the name of the argument to use in the error message
     *
     * @return the tested {@code array}
     *
     * @throws IllegalArgumentException if the array is empty
     */
    public static double[] nonEmpty(double[] array, String name) {
        if (array.length == 0) {
            String message = name == null || name.isEmpty()
                    ? "The array is empty."
                    : String.format("The array '%s' is empty.", name);
            throw new IllegalArgumentException(message);
        }
        return array;
    }
}
