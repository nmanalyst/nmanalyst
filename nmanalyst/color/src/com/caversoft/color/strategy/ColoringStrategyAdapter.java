package com.caversoft.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * This class enables to adapt a coloring strategy.
 * <p>
 * As an example of usage, see SelectionAtomColoringStrategy.
 * 
 * @param <S> adapted coloring strategy type
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class ColoringStrategyAdapter<S extends ColoringStrategy> implements ColoringStrategy {
    
    protected S delegate;

    public ColoringStrategyAdapter(S delegate) {
        this.delegate = delegate;
    }

    @Override
    public String getName() {
        return delegate.getName();
    }

    @Override
    public Set<ColoringGroup> getGroups() {
        return delegate.getGroups();
    }
    
    @Override
    public ColoringType getType() {
        return delegate.getType();
    }

    @Override
    public boolean isDefault() {
        return delegate.isDefault();
    }

    @Override
    public Color getColor(int index, ColorProfile colorProfile) {
        return delegate.getColor(index, colorProfile);
    }

    @Override
    public void setColor(int index, Color color, ColorProfile colorProfile) {
        delegate.setColor(index, color, colorProfile);
    }

    @Override
    public void setColorScheme(ColorScheme colorScheme, ColorProfile colorProfile) {
        delegate.setColorScheme(colorScheme, colorProfile);
    }

    @Override
    public Map<Integer, Color> init() {
        return Collections.emptyMap();
    }

    @Override
    public void prepare() {
        delegate.prepare();
    }

    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable, ColorProfile profile) {
        return delegate.getPresentElements(colorable, profile);
    }

    @Override
    public Color getElementColor(int elementId, ColorProfile profile) {
        return delegate.getElementColor(elementId, profile);
    }

    @Override
    public void setElementColor(int elementId, Color color, ColorProfile profile) {
        delegate.setElementColor(elementId, color, profile);
    }
    
    @Override
    public Map<Integer, Color> exportColors(Colorable colorable, ColorProfile profile) {
        return delegate.exportColors(colorable, profile);
    }
    
    @Override
    public String getElementDescription(int elementId, Colorable colorable) {
        return delegate.getElementDescription(elementId, colorable);
    }

    @Override
    public Comparator<Integer> getElementComparator() {
        return delegate.getElementComparator();
    }

    @Override
    public <T> T getParameter(ColoringStrategyParameter<T> parameter, ColorProfile colorProfile) {
        return delegate.getParameter(parameter, colorProfile);
    }

    @Override
    public void setParameter(ColoringStrategyParameter<?> parameter, ColorProfile colorProfile, Object value) {
        delegate.setParameter(parameter, colorProfile, value);
    }
    
    @Override
    public List<ColoringStrategyParameter<?>> getParameters() {
        return delegate.getParameters();
    }

    @Override
    public Optional<String> getWarning(Colorable colorable) {
        return delegate.getWarning(colorable);
    }
    
    @Override
    public String toString() {
        return delegate.toString();
    }
    
}
