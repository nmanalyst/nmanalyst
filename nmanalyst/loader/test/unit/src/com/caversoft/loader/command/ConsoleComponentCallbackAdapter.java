package com.caversoft.loader.command;

import com.caversoft.color.Color;
import com.caversoft.console.gui.ConsoleCallbackComponent;
import java.util.function.Consumer;

/**
 * Adapts {@link ConsoleCallbackComponent} in order to enable @{code finish}
 * implementation only.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ConsoleComponentCallbackAdapter implements ConsoleCallbackComponent {

    private Consumer<String> finished;

    public ConsoleComponentCallbackAdapter(Consumer<String> finished) {
        this.finished = finished;
    }
    
    @Override
    public void finish(String result, Color color) {
        finished.accept(result);
    }

    @Override
    public void print(String line, Color color) {
        // not supported
    }

    @Override
    public void println(String line, Color color) {
        // not supported
    }

    @Override
    public void println(String line, Color color, boolean withoutPrompt) {
        // not supported
    }
    
}
