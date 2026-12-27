package dev.kansamu.pyrion.forge.integration;

import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Safe runtime probes for optional Forge-side APIs.
 *
 * <p>All optional API references stay as class-name strings. Missing mods,
 * missing API jars and linkage failures are converted into a negative probe so
 * the Pyrion base mod can continue loading.</p>
 */
public final class OptionalApiRuntimeProbe {
    private OptionalApiRuntimeProbe() {
    }

    public static boolean isModLoaded(String modId) {
        try {
            return ModList.get().isLoaded(modId);
        } catch (LinkageError | RuntimeException ignored) {
            return false;
        }
    }

    public static boolean hasClass(String className) {
        try {
            Class.forName(className, false, OptionalApiRuntimeProbe.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError | RuntimeException ignored) {
            return false;
        }
    }

    public static boolean hasStaticField(String className, String fieldName) {
        try {
            Field field = loadClass(className).getField(fieldName);
            return java.lang.reflect.Modifier.isStatic(field.getModifiers());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return false;
        }
    }

    public static boolean hasMethod(String className, String methodName, Class<?>... parameterTypes) {
        try {
            Method method = loadClass(className).getMethod(methodName, parameterTypes);
            return method != null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return false;
        }
    }

    private static Class<?> loadClass(String className) throws ClassNotFoundException {
        return Class.forName(className, false, OptionalApiRuntimeProbe.class.getClassLoader());
    }
}
