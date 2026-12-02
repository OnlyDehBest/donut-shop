package it.onlynelchilling.donutshop.service;

import it.onlynelchilling.donutshop.DonutShop;
import it.onlynelchilling.donutshop.config.MessagesConfig;
import it.onlynelchilling.donutshop.gui.CategoryGui;
import it.onlynelchilling.donutshop.gui.GuiHolder;
import it.onlynelchilling.donutshop.gui.ShopGui;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public final class ReloadService {

    private final DonutShop plugin;
    private final PluginExecutors executors;
    private final AtomicBoolean reloadRunning = new AtomicBoolean();

    public ReloadService(DonutShop plugin, PluginExecutors executors) {
        this.plugin = plugin;
        this.executors = executors;
    }

    public void reload(CommandSender sender) {
        if (!reloadRunning.compareAndSet(false, true)) {
            plugin.getMessagesConfig().sendPrefixed(sender, "reload-in-progress");
            return;
        }

        CompletableFuture
                .supplyAsync(this::readFromDisk, executors.fileIo())
                .thenAcceptAsync(categoryFiles -> applyOnMainThread(sender, categoryFiles), executors.mainThread())
                .whenComplete((ignored, error) -> {
                    reloadRunning.set(false);
                    if (error != null) {
                        reportFailure(sender, error);
                    }
                });
    }

    private Map<String, YamlConfiguration> readFromDisk() {
        plugin.getMainConfig().reloadFiles();
        plugin.getMessagesConfig().reloadFiles();
        plugin.getSoundConfig().reloadFiles();
        return plugin.getShopConfig().readCategoryFiles();
    }

    private void applyOnMainThread(CommandSender sender, Map<String, YamlConfiguration> categoryFiles) {
        plugin.getMainConfig().rebuild();
        plugin.getMessagesConfig().rebuild();
        plugin.getSoundConfig().rebuild();
        plugin.getShopConfig().apply(categoryFiles);

        ShopGui.invalidate();
        CategoryGui.invalidateAll();
        closeShopInventories();

        plugin.getMessagesConfig().sendPrefixed(sender, "shop-reloaded");
    }

    private void closeShopInventories() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Inventory top = player.getOpenInventory().getTopInventory();
            if (top != null && top.getHolder(false) instanceof GuiHolder) {
                player.closeInventory();
            }
        }
    }

    private void reportFailure(CommandSender sender, Throwable error) {
        plugin.getLogger().log(Level.SEVERE, "Reload failed", error);
        executors.mainThread().execute(() -> {
            MessagesConfig messages = plugin.getMessagesConfig();
            messages.sendPrefixed(sender, "reload-failed");
        });
    }
}
