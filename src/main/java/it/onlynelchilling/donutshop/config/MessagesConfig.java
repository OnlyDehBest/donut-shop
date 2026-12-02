package it.onlynelchilling.donutshop.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public class MessagesConfig {

    private final ConfigFile configFile;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final AtomicReference<Snapshot> snapshot = new AtomicReference<>(Snapshot.EMPTY);

    private record Snapshot(Map<String, String> messages, String prefix) {
        static final Snapshot EMPTY = new Snapshot(Map.of(), "");
    }

    public MessagesConfig(JavaPlugin plugin) {
        this.configFile = new ConfigFile(plugin, "messages");
        rebuild();
    }

    public void load() {
        reloadFiles();
        rebuild();
    }

    public void reloadFiles() {
        configFile.reload();
    }

    public void rebuild() {
        var config = configFile.getConfig();
        String rawPrefix = config.getString("prefix");
        String convertedPrefix = rawPrefix == null ? "" : MainConfig.convertLegacy(rawPrefix);

        Map<String, String> messages = new HashMap<>();
        for (String key : config.getKeys(true)) {
            if (config.isString(key)) {
                String raw = config.getString(key);
                if (raw != null && !raw.isEmpty()) {
                    messages.put(key, MainConfig.convertLegacy(raw));
                }
            }
        }

        snapshot.set(new Snapshot(Map.copyOf(messages), convertedPrefix));
    }

    public boolean isEmpty(String key) {
        return !snapshot.get().messages().containsKey(key);
    }

    public Component get(String key, TagResolver... resolvers) {
        String converted = snapshot.get().messages().get(key);
        if (converted == null) return Component.empty();
        return miniMessage.deserialize(converted, resolvers);
    }

    public Component getPrefixed(String key, TagResolver... resolvers) {
        Snapshot current = snapshot.get();
        String converted = current.messages().get(key);
        if (converted == null) return Component.empty();
        String raw = current.prefix().isEmpty() ? converted : current.prefix() + " " + converted;
        return miniMessage.deserialize(raw, resolvers);
    }

    public void send(CommandSender sender, String key, TagResolver... resolvers) {
        if (isEmpty(key)) return;
        sender.sendMessage(get(key, resolvers));
    }

    public void sendPrefixed(CommandSender sender, String key, TagResolver... resolvers) {
        if (isEmpty(key)) return;
        sender.sendMessage(getPrefixed(key, resolvers));
    }
}
