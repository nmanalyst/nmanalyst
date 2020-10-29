package com.caversoft.loader.gui.dynamics;

import java.io.File;
import java.util.stream.IntStream;
import javax.swing.ListModel;

/**
 * Support class wrapping common properties code for visual panels.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class DynamicsPropertiesSupport {
    
    public static final String TOPOLOGY = "topology";
    public static final String TRAJECTORIES = "trajectories";
    
    private static final String EMPTY_INFO = "Select files(s)";
    private static final String VALID_INFO = "";
    private static final String TOPOLOGY_ERROR = "Specified topology is not a file or is not readable.";
    private static final String TRAJECTORIES_INFO = "Select trajectory file(s).";
    
    private String topology;
    private String oldToplogy;
    private String[] trajectories;
    private String[] oldTrajectories;
    private String message;
    
    public DynamicsPropertiesSupport() {
        topology = "";
        oldToplogy = "";
        trajectories = new String[0];
        oldTrajectories = new String[0];
        message = EMPTY_INFO;
    }

    public String getTopology() {
        return topology;
    }

    public void setTopology(String topology) {
        oldToplogy = this.topology;
        this.topology = topology;
    }
    
    public String getOldToplogy() {
        return oldToplogy;
    }

    public String[] getTrajectories() {
        return trajectories;
    }

    public void setTrajectories(ListModel<String> model) {
        String[] newTrajectories = IntStream.range(0, model.getSize())
                .mapToObj(model::getElementAt)
                .toArray(String[]::new);
        
        oldTrajectories = trajectories;
        trajectories = newTrajectories;
    }
    
    public String[] getOldTrajectories() {
        return oldTrajectories;
    }

    public String getMessage() {
        return message;
    }
    
    public boolean isEmpty() {
        return topology.isEmpty() || trajectories.length == 0;
    }
    
    public boolean isValid() {
        if (isEmpty()) {
            message = EMPTY_INFO;
            return false;
        }
        
        File topologyFile = new File(topology);
        
        boolean topologyValid = topologyFile.isFile() && topologyFile.canRead();
        boolean trajectoriesValid = trajectories.length > 0;

        // set validation message
        if (!topologyValid) {
            message = TOPOLOGY_ERROR;
        } else if (!trajectoriesValid) {
            message = TRAJECTORIES_INFO;
        } else {
            message = VALID_INFO;
        }
        
        return topologyValid && trajectoriesValid;
    }
    
}
