package cz.caver.workspace.impl;

import cz.caver.workspace.migration.MigrationException;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class ObsoleteWorkspaceException extends MigrationException {
    
    public ObsoleteWorkspaceException(Date serializedTimestamp, Date workspaceTimestamp) {
        super(getMessage(serializedTimestamp, workspaceTimestamp));
    }
    
    private static String getMessage(Date serializedTimestamp, Date workspaceTimestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");
        StringBuilder sb = new StringBuilder();
        sb.append("Trying to deserialize data serialized using newer workspace. ");
        sb.append("Data timestamp: ");
        sb.append(sdf.format(serializedTimestamp));
        sb.append(", workspace timestamp: ");
        sb.append(sdf.format(workspaceTimestamp));
        // Return message
        return sb.toString();
    }
    
}
