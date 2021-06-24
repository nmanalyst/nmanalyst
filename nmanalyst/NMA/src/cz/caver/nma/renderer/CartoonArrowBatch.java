/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;


import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import java.nio.FloatBuffer;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.batch.AbstractBatch;
import java.util.Map;
import javax.vecmath.Vector3f;

public class CartoonArrowBatch extends AbstractBatch {

    private final FloatBuffer positionsBuffer;
    private final FloatBuffer yDirBuffer;
    private int facetsCount;
    
    private Map<Integer, List<WaterArrowData>> waterArrows;
    private Map<Integer, List<Vector3f>> waterArrowsDirections;

    public CartoonArrowBatch(int batchCapacity) {
        super(batchCapacity);
        positionsBuffer = FloatBuffer.allocate(batchCapacity * 4 * 3); // 4 body, 3 suradnice
        yDirBuffer = FloatBuffer.allocate(batchCapacity * 4 * 3);
        colors = FloatBuffer.allocate(batchCapacity * 4 * 3);
        super.clearBatch();
    }

    public void setFacetsCount(int facetsCount) {
        this.facetsCount = facetsCount;
    }

    public void preprocess(Map<Integer, List<WaterArrowData>> waterArrows) {
        this.waterArrows = waterArrows;
    }

    private void pushDataToBuffers(Vector3f position, Vector3f yDir, Color color) {
        positionsBuffer.put(position.x);
        positionsBuffer.put(position.y);
        positionsBuffer.put(position.z);
        if (yDir != null) {
            yDirBuffer.put(yDir.x);
            yDirBuffer.put(yDir.y);
            yDirBuffer.put(yDir.z);
        }
        if (color != null) {
            colors.put(color.getR());
            colors.put(color.getG());
            colors.put(color.getB());
        }
    }

    public void incrementCurrentBatchSize(int index, int arrow) {       
        super.incrementCurrentBatchSize();

        for (int i = index; i < index + 4; i++) {
            pushDataToBuffers(waterArrows.get(arrow).get(i).getPosition(), new Vector3f(1.0f,1.0f,0.0f), waterArrows.get(arrow).get(i).getColor());
        }              
    }
    
    public int getArrowsCount() {
        return waterArrows.keySet().size();
    }
    
    public int getArrowElementsCount(int arrow) {
        return waterArrows.get(arrow).size();
    }

    @Override
    public void renderBatch(GL2GL3 gl) {
        positionsBuffer.rewind();
        yDirBuffer.rewind();
        colors.rewind();

        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "positions");
        gl.glUniform3fv(unifLoc, getCurrentBatchSize() * 4, positionsBuffer);

        unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "yDirections");
        gl.glUniform3fv(unifLoc, getCurrentBatchSize() * 4, yDirBuffer);

        int locationC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "colors");
        gl.glUniform3fv(locationC, getCurrentBatchSize() * 4, colors);
        
        gl.glDrawElements(GL.GL_TRIANGLES, getCurrentBatchSize() * facetsCount * 3, GL.GL_UNSIGNED_INT, 0);
                     
        positionsBuffer.clear();
        yDirBuffer.clear();
        colors.clear();
        positionsBuffer.rewind();
        yDirBuffer.rewind();
        colors.rewind();
        clearBatch();
    }     
}
