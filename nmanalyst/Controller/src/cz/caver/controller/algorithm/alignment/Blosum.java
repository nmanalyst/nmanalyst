package cz.caver.controller.algorithm.alignment;

import com.caversoft.log.Log;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.commons.io.IOUtils;

/**
 * Enum representing BLOSUM amino acid scoring matrices.
 * 
 * @author Jakub Vallo <author08@nmanalyst.invalid>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public enum Blosum {
    
    /**
     * BLOSUM30 matrix.
     */
    BLOSUM30,
    /**
     * BLOSUM45 matrix.
     */
    BLOSUM45,
    /**
     * BLOSUM62 matrix.
     */
    BLOSUM62,
    /**
     * BLOSUM80 matrix.
     */
    BLOSUM80,
    /**
     * BLOSUM90 matrix.
     */
    BLOSUM90;
    
    private static final String BLOSUM_DIR = "/cz/caver/controller/resources/blosum/";
    private static final String AA_CODES = "ARNDCQEGHILKMFPSTWYVBZX*"; // AA positions in matrix
    private static final int SIZE = 24;
    
    private static Log log = new Log(Blosum.class);
    
    private final int[][] matrix;
    
    private Blosum() {
        try {
            matrix = load(BLOSUM_DIR + name() + ".txt");
        } catch (IOException ex) {
            // does not happen
            throw new IllegalStateException(ex);
        }
    }
    
    private static int[][] load(String name) throws IOException {
        InputStream is = Blosum.class.getResourceAsStream(name);
        if (is == null) {
            throw new IOException("Unable to load BLOSUM matrix. Resource: " + name);
        }
        
        List<String> lines = IOUtils.readLines(is, StandardCharsets.US_ASCII);
        int[][] matrix = new int[SIZE][SIZE];
        
        int r = -1;
        for (String l : lines) {
            if (l.startsWith("#")) {
                // skip comments
                continue;
            }
            if (r < 0) {
                // skip header
                r++;
                continue;
            }
            // read row
            String[] row = l.split("\\s+");
            for (int c = 0; c < SIZE; c++) {
                matrix[r][c] = Integer.parseInt(row[c + 1]);
            }
            r++;
        }
        
        return matrix;
    }
    
    /**
     * Substitution score of two amino acids in matrix.
     * 
     * @param a first amino acid
     * @param b second amino acid
     * @return score
     */
    public int score (char a, char b) {
        int r = AA_CODES.indexOf(a);
        int c = AA_CODES.indexOf(b);
        
        if (r < 0) {
            r = 22;
        }
        if (c < 0) {
            c = 22;
        }
        
        return matrix[r][c];
    }
    
}
