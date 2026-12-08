package org.natity.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaPlayer;

/** 提示音：assets/sounds，可在设置里关闭 */
public class Sound {

    private static MediaPlayer player;

    public static boolean enabled(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getBoolean("sound", true);
    }

    public static void setEnabled(Context c, boolean on) {
        c.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .edit().putBoolean("sound", on).apply();
    }

    public static void play(Context c, String name) {
        if (!enabled(c)) return;
        try {
            if (player != null) { player.release(); player = null; }
            android.content.res.AssetFileDescriptor afd =
                    c.getAssets().openFd("sounds/" + name + ".wav");
            player = new MediaPlayer();
            player.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            player.prepare();
            player.start();
            player.setOnCompletionListener(mp -> { mp.release(); });
        } catch (Exception ignored) {}
    }
}
