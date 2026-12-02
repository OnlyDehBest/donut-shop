package me.clip.placeholderapi;

import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class PlaceholderAPI {

    public static final Map<String, String> VALUES = new ConcurrentHashMap<>();

    private PlaceholderAPI() {
    }

    public static String setPlaceholders(Player player, String text) {
        return setPlaceholders((OfflinePlayer) player, text);
    }

    public static String setPlaceholders(OfflinePlayer player, String text) {
        String value = VALUES.get(text);
        return value != null ? value : text;
    }
}
