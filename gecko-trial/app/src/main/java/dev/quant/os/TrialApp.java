package dev.quant.os;

import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.util.Log;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** Only for Android 8 and 9, which never ask EngineLoader for a class loader. */
public final class TrialApp extends Application {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        if (!BuildConfig.PACKED || Build.VERSION.SDK_INT >= 29) return;
        try {
            File dir = EngineFiles.folder(base.getApplicationInfo().dataDir);
            dir.mkdirs();
            Object paths = field(getClassLoader(), "pathList");
            List<File> all = new ArrayList<>();
            all.add(dir);
            for (Object f : (List<?>) field(paths, "nativeLibraryDirectories")) all.add((File) f);
            for (Object f : (List<?>) field(paths, "systemNativeLibraryDirectories")) all.add((File) f);
            Method make = paths.getClass().getDeclaredMethod("makePathElements", List.class);
            make.setAccessible(true);
            Field elements = paths.getClass().getDeclaredField("nativeLibraryPathElements");
            elements.setAccessible(true);
            elements.set(paths, make.invoke(null, all));
        } catch (Exception e) {
            Log.e("QuantTrial", "engine folder could not be added", e);
        }
    }

    private static Object field(Object owner, String name) throws Exception {
        for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(owner);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }
}
