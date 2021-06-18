package com.caversoft.console.command;

import com.caversoft.console.Console;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import org.apache.commons.io.FilenameUtils;
import org.openide.util.Lookup;
import org.openide.util.Utilities;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CommandHelper {

    public static final String ALL = "all";
    public static final String RESET = "reset";
    public static final String ATOM = "atom";
    public static final String ATOMS = "atoms";
    public static final String RESIDUE = "residue";
    public static final String RESIDUES = "residues";
    public static final String CHAIN = "chain";
    public static final String STRUCTURE = "structure";
    public static final String SELECTION = "selection";
    public static final String TUNNEL = "tunnel";
    public static final String TUNNELS = "tunnels";
    public static final String TUNNEL_SET = "tunnel_set";
    public static final String VARIABLES = "variables";
    public static final String ADD = "add";
    public static final String REMOVE = "remove";
    public static final String ACTIVATE = "activate";
    public static final String CLEAR = "clear";
    public static final String PORE_AXIS = "axis";
    // errors
    public static final String ERROR_NO_STRUCTURE = "No structure was found";
    public static final String ERROR_NO_SELECTION = "No selection was found";
    public static final String ERROR_NO_TUNNEL = "No tunnel was found";
    public static final String ERROR_NO_TUNNEL_SET = "No tunnel set was found";
    public static final String ERROR_WRONG_COLOR_FORMAT = "The color format is incorrect. See \"help color\" for more details";
    public static final String ERROR_FILE_NOT_FOUND = "No such file, or file not readable";

    public static Vector3f parsePoint(String str) {
        if (str.contains("=")) {
            String comps[] = str.toLowerCase().replace(" ", "").split(",");

            float x = 0;
            float y = 0;
            float z = 0;

            for (int i = 0; i < comps.length; i++) {
                if (comps[i].startsWith("x=")) {
                    x = Float.parseFloat(comps[i].replace("x=", ""));
                } else if (comps[i].startsWith("y=")) {
                    y = Float.parseFloat(comps[i].replace("y=", ""));
                } else if (comps[i].startsWith("z=")) {
                    z = Float.parseFloat(comps[i].replace("z=", ""));
                }
            }

            return new Vector3f(x, y, z);
        } else if (str.startsWith("[") && str.endsWith("]") && str.contains(",")) {
            // floats [0.2, 0.6, 0]
            String comps[] = str.replace("[", "").replace("]", "").replace(" ", "").split(",");
            
            float x = Float.parseFloat(comps[0]);
            float y = Float.parseFloat(comps[1]);
            float z = Float.parseFloat(comps[2]);
            
            return new Vector3f(x, y, z);
        }

        return null;
    }

    public static String[] splitInputLine(String line) {
        // possible patterns: word 
        //                    "multiple words but one argument" 
        //                    param1, param2, param3
        // among them are whitechars
        List<String> result = new ArrayList<>();

        // TODO: currently only one space is taken into account!!!

        // ensure that there is maximum of one whitespace at each position
        line = line.trim();
        line = line.replaceAll("\\s+", " ").trim();
        line = line.replace(" ,", ",").replace(", ", ",");
        line = line.replace(" =", "=").replace("= ", "=");

        StringBuilder arg = new StringBuilder();
        boolean isInParenthesis = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);

            if (ch == '\"') {
                if (arg.length() > 0) {
                    result.add(arg.toString());
                    arg.setLength(0);
                }
                isInParenthesis = !isInParenthesis;
                continue;
            }

            if (isInParenthesis) {
                arg.append(ch);
            } else if (Character.isWhitespace(ch)) {
                if (arg.length() > 0) {
                    result.add(arg.toString());
                    arg.setLength(0);
                }
            } else {
                arg.append(ch);
            }
        }

        if (arg.length() > 0) {
            result.add(arg.toString());
        }

        return result.toArray(new String[] {});
    }

    public static String[] splitList(String list) {
        return list.split(",");
    }
    
    public static boolean checkIntervals(List<String> matches, StringBuilder err) {
        for (String match : matches) {
            // check intervals
            if (match.contains("-")) {
                match = match.replace(" ", "");
                String[] fromIdefs = match.substring(0, match.indexOf('-')).split(":");
                String[] toIdefs = match.substring(match.indexOf('-') + 1).split(":");
                // parse chain identifiers and sequence numbers
                if (fromIdefs.length > 1 && toIdefs.length > 1) {
                    if (!fromIdefs[0].equalsIgnoreCase(toIdefs[0])) {
                        err.append("Invalid interval ").append(match);
                        return false;
                    }
                } else if (toIdefs.length > 1) {
                    err.append("Invalid interval ").append(match);
                    return false;
                }
            }
        }
        
        return true;
    }
    
    /**
     * Parses {@code str} to {@code File} object. The parsed path is expanded
     * if it starts with '~' (tilde) and the underlying OS is Linux/Unix.
     * 
     * @param str
     * @return 
     */
    public static File parseFilePath(String str) {
        str = expandHome(str);
        return new File(str);
    }

    private static String expandHome(String path) {
        if (path == null || path.isEmpty()) {
            return path;
        }
        if (Utilities.isUnix()) {
            String prefix = FilenameUtils.getPrefix(path);
            if (!prefix.isEmpty() && prefix.charAt(0) == '~') {
                String home;
                int prefixLen = prefix.length();
                if (prefixLen > 2) {
                    // other user
                    home = "/home/" + prefix.substring(1, prefixLen - 1);
                } else {
                    // current user
                    home = System.getProperty("user.home");
                }
                return FilenameUtils.concat(home,
                        prefixLen < path.length() ? path.substring(prefixLen) : "");
            }
        }
        return path;
    }

    /**
     * Creates {@code File} object for given path. If path is relative, then it
     * is relative according to consoles working directory.
     *
     * @param path path to file
     * @return {@code File} object for given path
     */
    public static File createFile(String path) {
        Console console = Lookup.getDefault().lookup(Console.class);
        if (path.startsWith("~")) {
            return new File(expandHome(path));
        } else if (path.startsWith("/") || path.toLowerCase().matches("^.:(.*)")) {
            return new File(FilenameUtils.separatorsToSystem(path));
        } else {
            return new File(console.getWorkingDir(), FilenameUtils.separatorsToSystem(path));
        }
    }
    
}
