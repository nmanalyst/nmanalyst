package com.caversoft.console.command;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Class defining a choose synax.
 * Regex debugger: {@link https://www.debuggex.com/}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Syntax {

    public enum RE {

        ALL,
        PATH,
        IDENTIFIER, IDENTIFIER_OR_INTERVAL, IDENTIFIER_OR_INTERVAL_OR_ALL,
        ATOM, ATOMS,
        RESIDUE, RESIDUES,
        CHAIN,
        STRUCTURE, STRUCTURE_IDENTIFIER,
        SELECTION, SELECTION_IDENTIFIER,
        TUNNEL, TUNNELS, TUNNEL_IDENTIFIER,
        TUNNEL_SET, TUNNEL_SET_IDENTIFIER,
        VARIABLE, VARIABLES,
        RESET,
        COLOR,
        INTEGER,
        STRING,
        NAME,
        ADD, REMOVE, CLEAR, ACTIVATE,
        PORE_AXIS,
        POINT_3D
        
    }
    
    private static final Map<RE, String[]> rewrite = new HashMap<>();
    
    private List<String> regexes;
    private Map<String, List<Option>> options;
    private List<String> usages;
    
    private List<Parameter> currentParams;
    private StringBuilder currentUsage;

    static {
        String chain = "[A-Z0-9]+";
        String identifier = "(" + chain + ":)?" + "[0-9]+";
        String interval = identifier + "-" + identifier;
        
        rewrite.put(RE.ALL, new String[] { CommandHelper.ALL, CommandHelper.ALL });
        rewrite.put(RE.PATH, new String[] { "\\.|\\.\\.|~|~?[a-zA-Z0-9:/\\\\_\\.\\-]+|\"~?[a-zA-Z0-9:/\\\\_\\s\\.\\-]+\"", "path" });
        
        rewrite.put(RE.IDENTIFIER, new String[] { "("+identifier+"|"+chain+")", "identifier" });
        rewrite.put(RE.IDENTIFIER_OR_INTERVAL, new String[] { "("+identifier+"|"+interval+"|"+chain+")", "identifier|interval" });
        rewrite.put(RE.IDENTIFIER_OR_INTERVAL_OR_ALL, new String[] { "("+identifier+"|"+interval+"|"+chain+"|all)", "identifier|interval|all" });
        
        rewrite.put(RE.ATOM, new String[] { CommandHelper.ATOM, CommandHelper.ATOM });
        rewrite.put(RE.ATOMS, new String[] { CommandHelper.ATOMS, CommandHelper.ATOMS });
        rewrite.put(RE.RESIDUE, new String[] { CommandHelper.RESIDUE, CommandHelper.RESIDUE });
        rewrite.put(RE.RESIDUES, new String[] { CommandHelper.RESIDUES, CommandHelper.RESIDUES });
        rewrite.put(RE.CHAIN, new String[] { CommandHelper.CHAIN, CommandHelper.CHAIN });
        rewrite.put(RE.STRUCTURE, new String[] { CommandHelper.STRUCTURE, CommandHelper.STRUCTURE });
        rewrite.put(RE.STRUCTURE_IDENTIFIER, new String[] { "\\S+|\".+\"", "structure_name" });
        rewrite.put(RE.SELECTION, new String[] { CommandHelper.SELECTION, CommandHelper.SELECTION });
        rewrite.put(RE.SELECTION_IDENTIFIER, new String[] { "\\S+|\".+\"", "selection_name" });
        rewrite.put(RE.TUNNEL, new String[] { CommandHelper.TUNNEL, CommandHelper.TUNNEL });
        rewrite.put(RE.TUNNELS, new String[] { CommandHelper.TUNNELS, CommandHelper.TUNNELS });
        rewrite.put(RE.TUNNEL_IDENTIFIER, new String[] { "\\S+|\".+\"", "tunnel_identifier" });
        rewrite.put(RE.TUNNEL_SET, new String[] { CommandHelper.TUNNEL_SET, CommandHelper.TUNNEL_SET });
        rewrite.put(RE.TUNNEL_SET_IDENTIFIER, new String[] { "\\S+|\".+\"", "tunnel_set_identifier" });
        rewrite.put(RE.COLOR, new String[] { "[a-f0-9#\\]\\[,\\s]+", "color" });
        rewrite.put(RE.INTEGER, new String[] { "[0-9]+", "any_number" });
        rewrite.put(RE.STRING, new String[] { "\".+\"", "\"any_text\"" });
        rewrite.put(RE.RESET, new String[] { CommandHelper.RESET, CommandHelper.RESET });
        rewrite.put(RE.VARIABLE, new String[] { "[a-z_\\.]+", "variable_name" });
        rewrite.put(RE.VARIABLES, new String[] { CommandHelper.VARIABLES, CommandHelper.VARIABLES });
        rewrite.put(RE.NAME, new String[] { ".+", "name" });
        rewrite.put(RE.ADD, new String[] { CommandHelper.ADD, CommandHelper.ADD });
        rewrite.put(RE.REMOVE, new String[] { CommandHelper.REMOVE, CommandHelper.REMOVE });
        rewrite.put(RE.CLEAR, new String[] { CommandHelper.CLEAR, CommandHelper.CLEAR });
        rewrite.put(RE.ACTIVATE, new String[] { CommandHelper.ACTIVATE, CommandHelper.ACTIVATE });
        rewrite.put(RE.PORE_AXIS, new String[] { CommandHelper.PORE_AXIS, CommandHelper.PORE_AXIS });
        
        String number = "-?\\d+(?:\\.\\d+)?";
        rewrite.put(RE.POINT_3D, new String[] { "\\[\\s*"+number+"\\s*,\\s*"+number+"\\s*,\\s*"+number+"s*\\]", "point" });
    }
    
    public Syntax() {
        regexes = new ArrayList<>();
        usages = new ArrayList<>();
        options = new LinkedHashMap<>();
        
        currentUsage = new StringBuilder();
        currentParams = new ArrayList<>();
    }

    public List<String> getRegexes() {
        return regexes;
    }
    
    public Map<String, List<Option>> getOptions() {
        return options;
    }
    
    public boolean hasOptions() {
        return !options.isEmpty();
    }
    
    public List<String> getUsages() {
        return usages;
    }

    /**
     * Validate choose against regular expressions.
     * 
     * @param command
     * 
     * @return true if valid, false otherwise
     */
    public boolean validate(String command) {
        for (String re : regexes) {
            if (command.matches(re)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Append single value.
     * 
     * @param required
     * @param name
     * @param regex
     * 
     * @return this syntax object, fluent API
     */
    public Syntax append(boolean required, String name, String regex) {
        currentUsage.append(required ? "" : "[").append(name).append(required ? " " : "] ");
        currentParams.add(new Parameter(regex, required));
        return this;
    }

    /**
     * Append multiple values.
     */
    private void append(String[] names, String[] regexes, boolean required) {
        // create usage
        currentUsage.append(required ? "" : "[");
        for (int i = 0; i < names.length; i++) {
            currentUsage.append(names[i]);
            if (i + 1 < names.length) {
                currentUsage.append("|");
            }
        }
        currentUsage.append(required ? " " : "] ");

        // create regular expression
        StringBuilder regex = new StringBuilder();
        for (int i = 0; i < regexes.length; i++) {
            regex.append(regexes[i]);
            if (i + 1 < regexes.length) {
                regex.append("|");
            }
        }
        currentParams.add(new Parameter(regex.toString(), required));
    }

    public Syntax parameter(boolean required, String identifier) {
        return append(required, identifier, identifier);
    }

    public Syntax parameter(boolean required, RE identifier) {
        return append(required, rewrite.get(identifier)[1], rewrite.get(identifier)[0]);
    }

    public Syntax parameter(boolean required, String name, RE identifier) {
        return append(required, name, rewrite.get(identifier)[0]);
    }

    public Syntax choose(boolean required, String name, String... identifiers) {
        String[] names = new String[]{
            name
        };
        append(names, identifiers, required);
        return this;
    }
    
    public Syntax choose(boolean required, RE... identifiers) {
        String[] names = new String[identifiers.length];
        String[] regexes = new String[identifiers.length];
        for (int i = 0; i < identifiers.length; i++) {
            names[i] = rewrite.get(identifiers[i])[1];
            regexes[i] = rewrite.get(identifiers[i])[0];
        }
        append(names, regexes, required);
        return this;
    }

    public Syntax multiple(boolean required, boolean coma, RE identifier) {
        String re = rewrite.get(identifier)[0];
        String idef = rewrite.get(identifier)[1];
        return append(required,
                idef + (coma ? ", " : " ") + "[" + idef + "]" + (coma ? ", " : " ") + "[" + idef + "]" + (coma ? ", " : " ") + "...",
                "(?:" + re + ")(?:" + (coma ? "\\s*,\\s*(?:" : "\\s+(?:") + re + "))*");
    }

    public Syntax option(String name, String identifier, String comment) {
        return option(name, new String[] { identifier }, new String[] { comment });
    }
    
    public Syntax option(String name, String[] identifiers, String[] comments) {
        String[] opts = new String[identifiers.length];
        for (int i = 0; i < identifiers.length; i++) {
            opts[i] = "-" + identifiers[i];
            addOption(name, opts[i], comments[i]);
        }
        return choose(false, name, opts);
    }
    
    public Syntax option(String name, RE value, String comment) {
        addOption(name, rewrite.get(value)[1], comment);
        return append(false, "-" + name + " " + rewrite.get(value)[1], "-" + name + "\\s+" + rewrite.get(value)[0]);
    }

    private void addOption(String name, String value, String comment) {
        List<Option> opts = options.get(name);
        if (opts == null) {
            opts = new ArrayList<>();
            options.put(name, opts);
        }
        opts.add(new Option(value, comment));
    }
    
    public Syntax build() {
        return build("");
    }

    public Syntax build(String comment) {
        if (currentUsage.length() > 0) {
            usages.add(currentUsage.toString().trim() + (comment.trim().isEmpty() ? "" : "\n\t\t >>> " + comment));
        }
        
        StringBuilder regex = new StringBuilder();
        for (Parameter param : currentParams) {
            regex.append("(?:")
                    .append("(?:").append(param.regex).append(")") // each regex has to be enclosed in a group
                    .append("(?:\\s+|\\z))"); // white space or end of input
            if (!param.required) {
                regex.append("?");
            }
        }
        regexes.add(regex.toString());
        
        // reset
        currentUsage.setLength(0);
        currentParams.clear();
        
        return this;
    }
    
    public static class Option {
        
        private String value;
        private String comment;

        public Option(String value, String comment) {
            this.value = value;
            this.comment = comment;
        }

        public String getValue() {
            return value;
        }

        public String getComment() {
            return comment;
        }
        
    }
    
    private static class Parameter {
        
        String regex;
        boolean required;

        public Parameter(String regex, boolean required) {
            this.regex = regex;
            this.required = required;
        }
        
    }
    
}