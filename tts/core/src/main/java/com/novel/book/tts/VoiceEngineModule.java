package com.novel.book.tts;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public record VoiceEngineModule(
        String id, String name, String format, int sampleRate,
        List<String> libraries, List<String> modelFiles, boolean usesCommonData
) {
    public VoiceEngineModule {
        libraries = Collections.unmodifiableList(new ArrayList<>(libraries));
        modelFiles = Collections.unmodifiableList(new ArrayList<>(modelFiles));
    }

    public Enum<?> runtimeType(ClassLoader loader) throws ClassNotFoundException {
        return runtimeTypeFromClass(loadEngineEnum(loader));
    }

    public Enum<?> runtimeType(ClassLoader loader, String engineEnumClassName) throws ClassNotFoundException {
        return runtimeTypeFromClass(loader.loadClass(engineEnumClassName));
    }

    private Enum<?> runtimeTypeFromClass(Class<?> type) {
        Object[] constants = type.getEnumConstants();
        if (constants != null) {
            String enumName = id.toUpperCase(Locale.ROOT);
            for (Object constant : constants) {
                Enum<?> value = (Enum<?>) constant;
                if (enumName.equals(value.name())) return value;
            }
        }
        throw new IllegalStateException("NovelBook runtime is missing engine " + name);
    }

    private static Class<?> loadEngineEnum(ClassLoader loader) throws ClassNotFoundException {
        try {
            Class<?> v127 = loader.loadClass("ap");
            if (v127.isEnum()) return v127;
        } catch (ClassNotFoundException ignored) {
            // Fall back to NovelBook 1.3.2 DEX profile.
        }
        return loader.loadClass("cp");
    }

    public Object createEngine(ClassLoader loader, Enum<?> type) throws ReflectiveOperationException {
        Class<?> enumClass = type.getDeclaringClass();
        if ("ap".equals(enumClass.getName())) {
            return createEngine(loader, type, "use", "h");
        }
        return createEngine(loader, type, "amd", "z");
    }

    public Object createEngine(
            ClassLoader loader,
            Enum<?> type,
            String factoryClassName,
            String factoryMethodName
    ) throws ReflectiveOperationException {
        Class<?> enumClass = type.getDeclaringClass();
        Class<?> factoryClass = loader.loadClass(factoryClassName);
        Method method = findFactoryMethod(factoryClass, factoryMethodName, enumClass);
        method.setAccessible(true);
        if (Modifier.isStatic(method.getModifiers())) {
            return method.invoke(null, type);
        }
        Object receiver = resolveSingletonReceiver(factoryClass);
        return method.invoke(receiver, type);
    }

    private static Method findFactoryMethod(
            Class<?> factoryClass,
            String methodName,
            Class<?> enumClass
    ) throws NoSuchMethodException {
        try {
            return factoryClass.getMethod(methodName, enumClass);
        } catch (NoSuchMethodException ignored) {
            return factoryClass.getDeclaredMethod(methodName, enumClass);
        }
    }

    private static Object resolveSingletonReceiver(Class<?> factoryClass) throws ReflectiveOperationException {
        for (Field field : factoryClass.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && factoryClass.isAssignableFrom(field.getType())) {
                field.setAccessible(true);
                Object instance = field.get(null);
                if (instance != null) return instance;
            }
        }
        var ctor = factoryClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        return ctor.newInstance();
    }

    public boolean accepts(String declaredFormat) {
        return format.equalsIgnoreCase(declaredFormat);
    }

    public boolean hasModelFiles(File directory) {
        if (!new File(directory, "config.json").isFile()) return false;
        if (!modelFiles.isEmpty()) {
            return modelFiles.stream().allMatch(path -> isNonEmptyFile(new File(directory, path)));
        }
        File[] weights = directory.listFiles(file ->
                isNonEmptyFile(file) && file.getName().endsWith("." + format));
        return weights != null && weights.length != 0;
    }

    private static boolean isNonEmptyFile(File file) {
        return file.isFile() && file.length() > 0;
    }
}
