package cz.visitlab.core.util;

import java.util.Random;

/**
 * This class consists of static utility methods for generating random sequences.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RandomUtils {

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Generates a random alphanumeric string of a specified length.
     *
     * @param length the requested length of the random alphanumeric string
     *
     * @return the generated alphanumeric string
     */
    public static String GenerateRandomAlphanumericString(int length) {
        int leftLimit = 48; // numeral '0'
        int rightLimit = 122; // letter 'z'
        Random random = new Random();

        String generatedString = random.ints(leftLimit, rightLimit + 1)
                .filter(i -> (i <= 57 || i >= 65) && (i <= 90 || i >= 97))
                .limit(length)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();

        return generatedString;
    }

}
