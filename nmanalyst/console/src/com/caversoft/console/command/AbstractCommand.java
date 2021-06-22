package com.caversoft.console.command;

import com.caversoft.color.Color;
import com.caversoft.console.Console;
import com.caversoft.log.Log;
import java.awt.EventQueue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import org.apache.commons.lang3.StringUtils;
import org.openide.util.Lookup;

/**
 * Abstract implementation of {@code Command} interface which implements
 * functionality similar to all commands.
 *
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractCommand implements Command {

    private static final String ERROR_INVALID_SYNTAX
            = "The syntax of the command is incorrect. For more details see \"help %s\"";
    private static final String ERROR_INVALID_PARAMETERS
            = "The parameters of the command are incorrect. For more details see \"help %s\"";
    private static final String ERROR_UNEXPECTED_ERROR = "Unexpected error. For more details see application log";
    
    private static final String INDENT = StringUtils.repeat(' ', 4);
    
    /**
     * Log.
     */
    protected Log log = new Log(getClass().getName());    
    /**
     * Command name.
     */
    protected String command = null;
    /**
     * Regular expressions describing the choose syntax.
     */
    protected Syntax syntax = new Syntax();
    /**
     * Examples.
     */
    protected List<Example> examples = new ArrayList<>();
    /**
     * The choose description
     */
    protected String description;
    /**
     * Parameters passed to choose.
     */
    protected String parameters;
    /**
     * Error produced by validation method.
     */
    protected String error;
    /**
     * Output produced by run method.
     */
    protected String output;
    /**
     * Input produced by console.
     */
    protected String input;
    /**
     * Some commands are hidden from listing to the user - these commands are
     * used only for scripting such as "sleep".
     */
    protected boolean hidden = false;

    @Override
    public boolean isHidden() {
        return hidden;
    }

    @Override
    public boolean isValid() {
        // prevents throwing exception from buggy validation methods, mainly hasValidParameters
        try {
            boolean valid = hasValidSyntax() && hasValidParameters();
            if (!valid && StringUtils.isBlank(error)) {
                setError(String.format(ERROR_INVALID_PARAMETERS, command));
            }
            return valid;
        } catch (Exception ex) {
            log.error("Unexpected error validating parameters of " + command, ex);
            setError(ERROR_UNEXPECTED_ERROR);
            return false;
        }
    }

    /**
     * Validate choose syntax according to the regular expression.
     * 
     * @return true when syntax is valid, false otherwise
     */
    protected boolean hasValidSyntax() {
        // check syntax
        if (!syntax.validate(parameters)) {
            error = String.format(ERROR_INVALID_SYNTAX, command);
            return false;
        }
        return true;
    }

    /**
     * Validate all other parameters of the choose.
     * 
     * @return true when parameters are valid, false otherwise
     */
    protected boolean hasValidParameters() {
        return true;
    }

    @Override
    public String getError() {
        return error;
    }

    /**
     * Sets the error message.
     *
     * @param error error message
     */
    protected void setError(String error) {
        this.error = error;
    }
    
    @Override
    public void clearError() {
        error = "";
    }

    @Override
    public String getOutput() {
        return output;
    }
    
    protected void setOutput(String output) {
        this.output = output;
    }
    
    @Override
    public void clearOutput() {
        output = "";
    }

    @Override
    public String getHelp() {
        StringBuilder sb = new StringBuilder();

        sb.append(description).append("\n");
        
        // DEBUG regular expressions
//        sb.append(INDENT).append("Regex: ");
//        for (String example : syntax.getRegexes()) {
//            sb.append("\n").append(INDENT).append(INDENT).append(command).append(" ").append(example);
//        }
//        sb.append("\n");
        
        // usage
        sb.append(INDENT).append("Usage:");
        if (syntax.validate("")) {
            sb.append("\n").append(INDENT).append(INDENT).append(command).append(" <no parameters>");
        }
        for (String usage : syntax.getUsages()) {
            sb.append("\n").append(INDENT).append(INDENT).append(command).append(" ").append(usage);
        }
        // options
        if (syntax.hasOptions()) {
            sb.append("\n").append(INDENT).append("Options:");
            for (Map.Entry<String, List<Syntax.Option>> opts : syntax.getOptions().entrySet()) {
                String name = opts.getKey();
                List<Syntax.Option> options = opts.getValue();
                sb.append("\n").append(INDENT).append(INDENT).append(name);
                boolean first = true;
                for (Syntax.Option o : options) {
                    if (!first) {
                        sb.append("\n").append(INDENT).append(INDENT).append("\t");
                    }
                    sb.append("\t").append(o.getValue()).append("\t\t").append(o.getComment());
                    first = false;
                }
            }
        }
        
        // examples
        if (hasExamples()) {
            int maxLength = 0;
            for (Example example : examples) {
                maxLength = Math.max(maxLength, example.getCommand().length());
            }
            // print examples as two columns
            sb.append("\n").append(INDENT).append("Examples:");
            for (Example example : examples) {
                String cmd = example.getCommand();
                sb.append("\n").append(INDENT).append(INDENT).append(cmd)
                        .append(StringUtils.repeat(' ', maxLength - cmd.length() + 4))
                        .append(example.getComment());
            }
        }
        
        return sb.toString();
    }

    @Override
    public String getCommandName() {
        return command;
    }

    /**
     * Sets choose name.
     *
     * @param commandName choose name
     */
    protected void setCommandName(String commandName) {
        this.command = commandName;
    }
    
    public List<Example> getExamples() {
        return examples;
    }
    
    protected final void addExample(String command, String comment) {
        examples.add(new Example(command, comment));
    }
    
    public boolean hasExamples() {
        return !examples.isEmpty();
    }
    
    @Override
    public String getParameters() {
        return parameters;
    }
    
    @Override
    public void setParameters(String params) {
        parameters = params;
    }

    @Override
    public void setInput(String input) {
        this.input = input;
    }

    /**
     * FIXME
     * @param text
     * @deprecated Do not use this method since it blocks EDT and thus prevents
     * getting input from user.
     */
    @Deprecated
    protected void waitForInput(String text) {
        input = null;
        Console console = Lookup.getDefault().lookup(Console.class);
        console.print(text, Color.BLUE);
        while (input == null) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException ex) {
                // nothing
            }
        }

        input = input.substring(text.length());
    }

    /**
     * TODO JavaDoc
     * TODO change the result type as it can be checked whether the task is
     *   still running in a more API-nicer way
     * 
     * @return 
     */
    @Override
    public Status run() {
        try {
            execute();
        } catch (Exception ex) {
            log.error("Unexpected error executing " + command, ex);
            setError("Unexpected error. See application log");
        }
        return Status.FINISHED;
    }
    
    /**
     * Appends finish stage which will be run after {@code async} is completed.
     * 
     * @param async 
     */
    protected void finishAsync(CompletionStage<?> async) {
        async.whenCompleteAsync((r, ex) -> {
            Console console = Lookup.getDefault().lookup(Console.class);
            console.finish();
        }, EventQueue::invokeLater);
    }
    
    /**
     * Executes command on EDT.
     * 
     * @throws Exception 
     */
    protected void execute() throws Exception {
        throw new UnsupportedOperationException("Command not implemented");
    }
    
    @Override
    public List<String> complete() {
        return Collections.emptyList();
    }
    
    public static class Example {
        
        private String command;
        private String comment;

        public Example(String command, String comment) {
            this.command = command;
            this.comment = comment;
        }

        public String getCommand() {
            return command;
        }

        public String getComment() {
            return comment;
        }
        
    }
    
}
