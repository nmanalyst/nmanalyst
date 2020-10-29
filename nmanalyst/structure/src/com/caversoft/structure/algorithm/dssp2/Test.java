package com.caversoft.structure.algorithm.dssp2;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.LineNumberReader;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Test {
    
    private static void testDSSP2(File input, File result) {
        System.out.println("test started");
        try (InputStream in = new FileInputStream(input)) {
            // compute DSSP
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            DSSP2.dssp(in, out);
            // compare with ground truth (DSSP2 C++)
            byte[] bytes = out.toByteArray();
            LineNumberReader my = new LineNumberReader(new InputStreamReader(new ByteArrayInputStream(bytes)));
            try (LineNumberReader dssp = new LineNumberReader(new InputStreamReader(new FileInputStream(result)))) {
                String myLine = my.readLine();
                String dsspLine = dssp.readLine();
                while (myLine != null && dsspLine != null) {
                    myLine = myLine.substring(0, 35).concat(myLine.substring(38));
                    dsspLine = dsspLine.substring(0, 35).concat(dsspLine.substring(38));
                    if (!myLine.equals(dsspLine)) {
                        System.err.println(myLine);
                        System.err.println(dsspLine);
                    }
                    // read next line
                    myLine = my.readLine();
                    dsspLine = dssp.readLine();
                }
                if ((myLine == null && dsspLine != null) || (myLine != null && dsspLine == null)) {
                    System.err.println("different line count");
                }
                
            }
        } catch (DSSPException | IOException ex) {
            ex.printStackTrace(System.err);
        }
        System.out.println("test completed");
    }
    
    public static void main(String[] args) {
        Test.testDSSP2(
                new File("C:\\Users\\Adam\\caver\\1cqw.pdb"),
                new File("C:\\Users\\Adam\\caver\\dssp\\1cqw.dssp"));
    }
    
}
