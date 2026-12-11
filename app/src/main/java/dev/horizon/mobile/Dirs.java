package dev.horizon.mobile;

import android.content.Context;
import java.io.File;

/** Same folder the Rust side uses as HORIZON_HOME (getExternalFilesDir, else the internal one). */
final class Dirs {
    static final String VERSION = "26.3";

    static File home(Context c) {
        File f = c.getExternalFilesDir(null);
        if (f == null) f = c.getFilesDir();
        f.mkdirs();
        return f;
    }
    static File resources(Context c) { return new File(home(c), ".local/horizon-client/" + VERSION); }
    static boolean hasResources(Context c) { return new File(resources(c), "horizon-resources.json").isFile(); }

    /** The prepared zip hosted in the public release; the launcher downloads it in one tap. */
    static String gameFilesUrl() {
        return "https://github.com/sinrumin-cmyk/horizon-android-v15/releases/download/files-"
                + VERSION + "/horizon-" + VERSION + "-files.zip";
    }

    /** SHA-256 of that asset, checked before unpacking. */
    static final String GAME_FILES_SHA256 =
            "3187aecb8bdaa5230fb652abe907b882dfb8765ec821f9e75bfd2667cda10561";
    static File logs(Context c) { return new File(home(c), "logs"); }
    static File crashes(Context c) { return new File(home(c), "crash-reports"); }
    static File javaCrash(Context c) { return new File(logs(c), "java-crash.txt"); }
}
