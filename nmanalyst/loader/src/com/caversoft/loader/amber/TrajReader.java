package com.caversoft.loader.amber;

import com.caversoft.loader.io.BufferedLineReader;
import com.caversoft.loader.io.LineInput;
import com.caversoft.structure.io.AtomPositionsInput;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * 
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class TrajReader implements AtomPositionsInput, AutoCloseable {

    protected static final int LENGTH_F8_3 = 8;
    
    protected InputStream in;
    protected LineInput li;
    protected int atomCount;
    protected boolean commentSkipped = false;
    protected String line;

    public TrajReader(InputStream in, int atomCount) {
        this(in, new BufferedLineReader(new InputStreamReader(in)), atomCount);
    }
    
    protected TrajReader(InputStream in, LineInput li, int atomCount) {
        this.in = in;
        this.li = li;
        this.atomCount = atomCount;
    }
    
    @Override
    public List<Vector3f> readPositions() throws IOException {
        if (!commentSkipped) {
            // skip first line
            li.readLine();
            commentSkipped = true;
        }
        
        // line may be read ahead due to missing periodic box
        if (line == null) {
            line = li.readLine();
        }
        
        int lineIndex = 0;
        float[] coords = new float[3];
        ArrayList<Vector3f> positions = new ArrayList<>();
        for (int i = 0; i < 3 * atomCount; i++) {
            if (line == null) {
                throw new EOFException();
            }
            
            lineIndex = i % 10;
            String coord = line.substring(lineIndex * LENGTH_F8_3, (lineIndex + 1) * LENGTH_F8_3).trim();
            
            int coordIdx = i % 3;
            coords[coordIdx] = Float.parseFloat(coord);
            if (coordIdx == 2) {
                positions.add(new Vector3f(coords[0], coords[1], coords[2]));
            }
            
            if (lineIndex == 9) {
                line = li.readLine();   
            }
        }
        
        // check whether periodic box is present
        if (lineIndex < 9) {
            line = li.readLine();
        }
        if (line != null) {
            if (line.length() == 3 * LENGTH_F8_3) {
                // short line with 3 coordinates means periodic box, skip
                line = null;
            }
        }
        
        return positions;
    }

    @Override
    public void close() throws IOException {
        in.close();
        in = null;
    }
    
}
