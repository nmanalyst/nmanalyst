package com.caversoft.console.gui;

import com.caversoft.color.Color;

/**
 *
 * @author xbyska
 */
public interface ConsoleCallbackComponent {

    /**
     * Callback function called after a command is finished.
     *
     * @param result command result
     */
    public void finish(String result, Color color);

    /**
     * Prints new line with given string to the console.
     *
     * @param line line to print
     */
    public void print(String line, Color color);

    public void println(String line, Color color);

    public void println(String line, Color color, boolean withoutPrompt);
}