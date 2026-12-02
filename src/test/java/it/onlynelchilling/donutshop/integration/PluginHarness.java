package it.onlynelchilling.donutshop.integration;

import it.onlynelchilling.donutshop.DonutShop;
import it.onlynelchilling.donutshop.gui.GuiHolder;
import it.onlynelchilling.donutshop.gui.GuiKeys;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.ServicePriority;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

final class PluginHarness {

    final ServerMock server;
    final FakeEconomy economy;
    final DonutShop plugin;
    private boolean closed;

    final List<String> executedCommands = new CopyOnWriteArrayList<>();
    volatile boolean shardTakeSucceeds = true;

    PluginHarness() {
        this(true);
    }

    PluginHarness(boolean withVaultEconomy) {
        this.server = MockBukkit.mock(new PaperServerMock());
        this.economy = new FakeEconomy();
        var vault = MockBukkit.createMockPlugin("Vault");
        if (withVaultEconomy) {
            server.getServicesManager().register(Economy.class, economy.economy(), vault, ServicePriority.Normal);
        }
        this.plugin = loadPlugin();
    }

    void installPlaceholderApiAndCommands() {
        MockBukkit.createMockPlugin("PlaceholderAPI");
        registerRecordingCommand("shard", true);
        registerRecordingCommand("crates", false);
        registerRecordingCommand("giveall", false);
    }

    private void registerRecordingCommand(String name, boolean honorsShardFlag) {
        Command command = new Command(name) {
            @Override
            public boolean execute(CommandSender sender, String label, String[] args) {
                executedCommands.add(name + " " + String.join(" ", args));
                return !honorsShardFlag || shardTakeSucceeds;
            }
        };
        server.getCommandMap().register("test", command);
    }

    DonutShop loadPlugin() {
        try {
            return MockBukkit.load(DonutShop.class);
        } catch (RuntimeException | Error failure) {
            MockBukkit.unmock();
            throw failure;
        }
    }

    PlayerMock newPlayer(double balance) {
        PlayerMock player = server.addPlayer();
        economy.setBalance(player.getUniqueId(), balance);
        return player;
    }

    void awaitTicks(BooleanSupplier condition) {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("condition not met within 5s");
            }
            server.getScheduler().performOneTick();
            Thread.onSpinWait();
        }
    }

    void tick(int count) {
        for (int index = 0; index < count; index++) {
            server.getScheduler().performOneTick();
        }
    }

    int scheduledTasks() {
        return ((CountingScheduler) server.getScheduler()).scheduled();
    }

    int repeatingTasks() {
        return ((CountingScheduler) server.getScheduler()).repeating();
    }

    InventoryClickEvent click(PlayerMock player, int slot) {
        return player.simulateInventoryClick(player.getOpenInventory(), slot);
    }

    InventoryClickEvent click(PlayerMock player, ClickType type, int slot) {
        return player.simulateInventoryClick(player.getOpenInventory(), type, slot);
    }

    Inventory top(PlayerMock player) {
        return player.getOpenInventory().getTopInventory();
    }

    GuiHolder holder(PlayerMock player) {
        Inventory top = top(player);
        return top != null && top.getHolder(false) instanceof GuiHolder guiHolder ? guiHolder : null;
    }

    int slotOf(PlayerMock player, String action) {
        return slotOf(player, action, null);
    }

    int slotOf(PlayerMock player, String action, String categoryId) {
        Inventory inventory = top(player);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || !stack.hasItemMeta()) {
                continue;
            }
            var data = stack.getItemMeta().getPersistentDataContainer();
            String stackAction = data.get(GuiKeys.ACTION, PersistentDataType.STRING);
            if (!action.equals(stackAction)) {
                continue;
            }
            String stackCategory = data.get(GuiKeys.CATEGORY_ID, PersistentDataType.STRING);
            if (categoryId == null || categoryId.equals(stackCategory)) {
                return slot;
            }
        }
        return -1;
    }

    int slotOfItemIndex(PlayerMock player, int itemIndex) {
        Inventory inventory = top(player);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || !stack.hasItemMeta()) {
                continue;
            }
            Integer index = stack.getItemMeta().getPersistentDataContainer()
                    .get(GuiKeys.ITEM_INDEX, PersistentDataType.INTEGER);
            if (index != null && index == itemIndex) {
                return slot;
            }
        }
        return -1;
    }

    int count(PlayerMock player, Material material) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && stack.getType() == material) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    String messages(PlayerMock player) {
        StringBuilder all = new StringBuilder();
        String message;
        while ((message = player.nextMessage()) != null) {
            all.append(message).append('\n');
        }
        return all.toString();
    }

    List<String> threadNames() {
        List<String> names = new ArrayList<>();
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            names.add(thread.getName());
        }
        return names;
    }

    void writeDataFile(String relativePath, String content) {
        try {
            File file = new File(plugin.getDataFolder(), relativePath);
            Files.writeString(file.toPath(), content);
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    String readDataFile(String relativePath) {
        try {
            return Files.readString(new File(plugin.getDataFolder(), relativePath).toPath());
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    boolean dataFileExists(String relativePath) {
        return new File(plugin.getDataFolder(), relativePath).exists();
    }

    PlayerMock reloadAsAdmin() {
        PlayerMock admin = newPlayer(0);
        admin.setOp(true);
        server.execute("shop", admin, "reload");
        return admin;
    }

    String awaitMessage(PlayerMock player, String fragment) {
        StringBuilder seen = new StringBuilder();
        awaitTicks(() -> {
            seen.append(messages(player));
            return seen.toString().toLowerCase().contains(fragment.toLowerCase());
        });
        return seen.toString();
    }

    void reloadAndWait() {
        PlayerMock admin = reloadAsAdmin();
        awaitMessage(admin, "reloaded");
    }

    static String itemsYaml(String material, int count, double price) {
        StringBuilder yaml = new StringBuilder("items:\n");
        for (int index = 0; index < count; index++) {
            yaml.append("  - material: ").append(material).append('\n')
                    .append("    display-name: \"Item ").append(index).append("\"\n")
                    .append("    amount: 1\n")
                    .append("    price: ").append(price).append('\n')
                    .append("    max-stack: 64\n");
        }
        return yaml.toString();
    }

    void close() {
        if (!closed) {
            closed = true;
            MockBukkit.unmock();
        }
    }
}
