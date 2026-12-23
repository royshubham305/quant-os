package dev.quant.os;

import android.annotation.TargetApi;
import android.app.AppComponentFactory;
import android.content.pm.ApplicationInfo;

import java.io.File;

import dalvik.system.PathClassLoader;

/**
 * Android 10 and up asks this class for the app's class loader in every
 * process, which is the official place to add a library folder. The folder has
 * to exist by now, even when it is still empty, or Android ignores it.
 */
@TargetApi(29)
public final class EngineLoader extends AppComponentFactory {
    @Override
    public ClassLoader instantiateClassLoader(ClassLoader cl, ApplicationInfo info) {
        if (!BuildConfig.PACKED) return cl;
        File dir = EngineFiles.folder(info.dataDir);
        dir.mkdirs();
        return new PathClassLoader(info.sourceDir,
                dir + File.pathSeparator + info.nativeLibraryDir, cl.getParent());
    }
}
