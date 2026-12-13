package id.apex.hardcore.utils;

import org.bukkit.ChatColor;

/**
 * Utility class untuk formatting pesan dan color codes.
 */
public class MessageUtils {

    /**
     * Translate color codes menggunakan & prefix.
     */
    public static String colorize(String message) {
        if (message == null) return "";
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    /**
     * Format waktu dari detik ke format mm:ss
     */
    public static String formatTime(int seconds) {
        if (seconds <= 0) return "0:00";
        int mins = seconds / 60;
        int secs = seconds % 60;
        return mins + ":" + String.format("%02d", secs);
    }

    /**
     * Replace placeholder dan colorize.
     */
    public static String formatMessage(String message, String... replacements) {
        if (message == null) return "";
        String result = message;
        for (int i = 0; i < replacements.length - 1; i += 2) {
            result = result.replace(replacements[i], replacements[i + 1]);
        }
        return colorize(result);
    }
}

