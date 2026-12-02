package it.onlynelchilling.donutshop.integration;

import it.onlynelchilling.donutshop.config.Category;
import it.onlynelchilling.donutshop.config.ShopItem;
import it.onlynelchilling.donutshop.gui.CategoryGui;
import it.onlynelchilling.donutshop.gui.GuiKeys;
import it.onlynelchilling.donutshop.gui.ShopGui;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ReloadAndConfigTest {

    private PluginHarness harness;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        harness = new PluginHarness();
        player = harness.newPlayer(1000);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void reloadClosesOpenShopMenusAndConfirmsToTheSender() {
        ShopGui.open(player);
        assertNotNull(harness.holder(player));

        PlayerMock admin = harness.reloadAsAdmin();
        String messages = harness.awaitMessage(admin, "reloaded");

        assertTrue(messages.toLowerCase().contains("reloaded"));
        assertNull(harness.holder(player), "open shop menus must be closed so stale indexes cannot buy the wrong item");
    }

    @Test
    void secondReloadWhileOneIsRunningIsRejected() {
        PlayerMock admin = harness.newPlayer(0);
        admin.setOp(true);

        harness.server.execute("shop", admin, "reload");
        harness.server.execute("shop", admin, "reload");
        String messages = harness.awaitMessage(admin, "reloaded");

        assertTrue(messages.toLowerCase().contains("already running"), messages);
    }

    @Test
    void reloadWithoutPermissionDoesNothing() {
        harness.server.execute("shop", player, "reload");
        harness.tick(5);

        assertFalse(harness.messages(player).toLowerCase().contains("reloaded"));
    }

    @Test
    void reloadPicksUpEditedItemsAndSkipsInvalidOnes() {
        String yaml = """
                items:
                  - material: POTATO
                    display-name: "Good"
                    amount: 1
                    price: 10.0
                  - material: POTATO
                    display-name: "Negative price"
                    amount: 1
                    price: -5.0
                  - material: POTATO
                    display-name: "Zero amount"
                    amount: 0
                    price: 5.0
                  - material: POTATO
                    display-name: "Nan price"
                    amount: 1
                    price: .nan
                  - material: NOT_A_MATERIAL
                    display-name: "Unknown"
                    price: 5.0
                  - material: AIR
                    display-name: "Air"
                    price: 5.0
                  - material: WATER
                    display-name: "Not an item"
                    price: 5.0
                  - display-name: "No material"
                    price: 5.0
                  - material: CARROT
                    display-name: "Also good"
                    amount: 4
                    price: 8.0
                    max-stack: 16
                """;
        harness.writeDataFile("categories/food.yml", yaml);
        harness.reloadAndWait();

        Category food = harness.plugin.getShopConfig().getCategories().get("food");
        assertEquals(2, food.items().size());
        ShopItem carrot = food.items().get(1);
        assertEquals(Material.CARROT, carrot.material());
        assertEquals(4, carrot.amount());
        assertEquals(16, carrot.maxStack());
    }

    @Test
    void categoryFilesAreLoadedInAlphabeticalOrder() {
        Object[] ids = harness.plugin.getShopConfig().getCategories().keySet().toArray();

        assertEquals("end", ids[0]);
        assertEquals("food", ids[1]);
        assertEquals("gear", ids[2]);
        assertEquals("nether", ids[3]);
        assertEquals("shard", ids[4]);
    }

    @Test
    void disabledCategoryDisappearsFromTheMainMenu() {
        String config = harness.readDataFile("config.yml");
        int endSection = config.indexOf("  end:");
        int enabledAt = config.indexOf("enabled: true", endSection);
        String changed = config.substring(0, enabledAt) + "enabled: false" + config.substring(enabledAt + "enabled: true".length());
        harness.writeDataFile("config.yml", changed);
        harness.reloadAndWait();

        ShopGui.open(player);

        assertNull(harness.plugin.getShopConfig().getCategories().get("end"));
        assertEquals(-1, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "end"));
        assertTrue(harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food") >= 0);
    }

    @Test
    void outOfRangeSlotsAndRowsNeverBreakTheMenus() {
        String config = harness.readDataFile("config.yml");
        int endSection = config.indexOf("  end:");
        String head = config.substring(0, endSection);
        String tail = config.substring(endSection)
                .replaceFirst("slot: 12", "slot: 99")
                .replaceFirst("rows: 3", "rows: 0");
        harness.writeDataFile("config.yml", head + tail);
        harness.reloadAndWait();

        ShopGui.open(player);
        Category end = harness.plugin.getShopConfig().getCategories().get("end");
        CategoryGui.open(player, end, 5);

        assertEquals(-1, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "end"), "icon outside the menu is skipped");
        assertEquals(1, end.rows());
        assertEquals(9, harness.top(player).getSize());
        assertEquals(1, end.totalPages());
    }

    @Test
    void unreadableMessagesFileIsBackedUpAndDefaultsAreRestored() {
        harness.writeDataFile("messages.yml", "{{{ not: valid: yaml [");
        harness.reloadAndWait();

        assertTrue(harness.dataFileExists("messages.yml.broken"));
        assertTrue(harness.readDataFile("messages.yml.broken").contains("not: valid"));
        assertTrue(harness.readDataFile("messages.yml").contains("insufficient-funds"));
        assertFalse(harness.plugin.getMessagesConfig().isEmpty("insufficient-funds"));
    }

    @Test
    void newKeysAreMergedIntoOlderConfigFilesOnReload() {
        String messages = harness.readDataFile("messages.yml")
                .replaceAll("(?m)^reload-in-progress:.*\\n", "")
                .replaceAll("(?m)^reload-failed:.*\\n", "");
        String config = harness.readDataFile("config.yml").replaceAll("(?m)^async-economy:.*\\n", "");
        harness.writeDataFile("messages.yml", messages);
        harness.writeDataFile("config.yml", config);
        assertFalse(harness.readDataFile("messages.yml").contains("reload-failed"));

        harness.reloadAndWait();

        assertTrue(harness.readDataFile("messages.yml").contains("reload-failed"));
        assertTrue(harness.readDataFile("messages.yml").contains("reload-in-progress"));
        assertTrue(harness.readDataFile("config.yml").contains("async-economy"));
        assertTrue(harness.plugin.getMainConfig().isAsyncEconomy());
    }

    @Test
    void userCustomisationsSurviveTheMerge() {
        String messages = harness.readDataFile("messages.yml")
                .replace("<red>Insufficient funds!", "<red>Non hai abbastanza soldi!")
                .replaceAll("(?m)^reload-failed:.*\\n", "");
        harness.writeDataFile("messages.yml", messages);

        harness.reloadAndWait();

        String merged = harness.readDataFile("messages.yml");
        assertTrue(merged.contains("Non hai abbastanza soldi!"));
        assertTrue(merged.contains("reload-failed"));
        PlayerMock other = harness.newPlayer(0);
        harness.plugin.getMessagesConfig().sendPrefixed(other, "insufficient-funds");
        assertTrue(harness.messages(other).contains("Non hai abbastanza soldi!"));
    }

    @Test
    void prefixRendersHexAndLegacyWithoutLeakingMarkup() {
        String plain = PlainTextComponentSerializer.plainText()
                .serialize(harness.plugin.getMessagesConfig().getPrefixed("shop-reloaded"));

        assertFalse(plain.contains("&"), plain);
        assertFalse(plain.contains("<"), plain);
        assertFalse(plain.contains("#4498DB"), plain);
        assertTrue(plain.contains("➟"), plain);
        assertTrue(plain.toLowerCase().contains("reloaded"), plain);
    }

    @Test
    void mainMenuTitleAndIconsAreRenderedFromTheConfig() {
        ShopGui.open(player);

        var icon = harness.top(player).getItem(harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food"));
        String name = PlainTextComponentSerializer.plainText().serialize(icon.getItemMeta().displayName());

        assertEquals(Material.COOKED_BEEF, icon.getType(), "food icon type comes from config.yml: " + name);
    }
}
