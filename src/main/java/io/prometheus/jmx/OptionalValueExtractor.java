// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx;

import java.lang.reflect.InvocationTargetException;
import java.util.logging.Level;
import java.lang.reflect.Method;
import java.util.logging.Logger;

public class OptionalValueExtractor
{
    private static final Logger LOGGER;
    private static final String OPTIONAL_CLASS_NAME = "java.util.Optional";
    private static final Class<?> OPTIONAL_CLASS;
    private static final Method OR_ELSE_METHOD;
    
    private static Class<?> findOptionalClass() {
        Class<?> optionalClass = null;
        try {
            optionalClass = Class.forName("java.util.Optional");
        }
        catch (final ClassNotFoundException e) {
            OptionalValueExtractor.LOGGER.log(Level.FINE, "{0}: class not found (not running on Java 8+)", "java.util.Optional");
        }
        if (optionalClass != null) {
            OptionalValueExtractor.LOGGER.log(Level.FINE, "{0} will be supported", "java.util.Optional");
        }
        return optionalClass;
    }
    
    private static Method findOrElseMethod() {
        if (OptionalValueExtractor.OPTIONAL_CLASS != null) {
            try {
                return OptionalValueExtractor.OPTIONAL_CLASS.getMethod("orElse", Object.class);
            }
            catch (final NoSuchMethodException e) {
                OptionalValueExtractor.LOGGER.log(Level.WARNING, "{0}.orElse(Object): method not found!", "java.util.Optional");
            }
        }
        return null;
    }
    
    public boolean isOptional(final Object o) {
        return o != null && OptionalValueExtractor.OPTIONAL_CLASS == o.getClass() && OptionalValueExtractor.OR_ELSE_METHOD != null;
    }
    
    public Object getOptionalValueOrNull(final Object o) {
        try {
            return OptionalValueExtractor.OR_ELSE_METHOD.invoke(o, null);
        }
        catch (final IllegalAccessException e) {
            OptionalValueExtractor.LOGGER.log(Level.FINE, "IllegalAccessException calling orElse(null) on {0}", o);
        }
        catch (final IllegalArgumentException e2) {
            OptionalValueExtractor.LOGGER.log(Level.FINE, "IllegalArgumentException calling orElse(null) on {0}", o);
        }
        catch (final InvocationTargetException e3) {
            OptionalValueExtractor.LOGGER.log(Level.FINE, "InvocationTargetException calling orElse(null) on {0}", o);
        }
        return null;
    }
    
    static {
        LOGGER = Logger.getLogger(OptionalValueExtractor.class.getName());
        OPTIONAL_CLASS = findOptionalClass();
        OR_ELSE_METHOD = findOrElseMethod();
    }
}
