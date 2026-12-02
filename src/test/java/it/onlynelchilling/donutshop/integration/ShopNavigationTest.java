package it.onlynelchilling.donutshop.integration;

import it.onlynelchilling.donutshop.config.Category;
import it.onlynelchilling.donutshop.gui.GuiHolder;
import it.onlynelchilling.donutshop.gui.GuiKeys;
import it.onlynelchilling.donutshop.gui.ShopGui;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ShopNavigationTest {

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
    void shopCommandOpensMainMenuWithEveryCategoryIcon() {
        harness.server.execute("shop", player);

        GuiHolder holder = harness.holder(player);
        assertNotNull(holder, "main menu should be open");
        assertEquals(27, harness.top(player).getSize());
        for (Category category : harness.plugin.getShopConfig().getCategories().values()) {
            int slot = harness.slotOf(player, GuiKeys.OPEN_CATEGORY, category.id());
            assertEquals(category.slot(), slot, "icon slot of " + category.id());
        }
    }

    @Test
    void everyClickInsideTheGuiIsCancelled() {
        ShopGui.open(player);

        InventoryClickEvent filler = harness.click(player, 0);
        InventoryClickEvent icon = harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food"));

        assertTrue(filler.isCancelled());
        assertTrue(icon.isCancelled());
    }

    @Test
    void clickingACategoryOpensItsPageWithItemsAndBackButton() {
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food"));

        GuiHolder holder = harness.holder(player);
        assertNotNull(holder);
        assertEquals("food", holder.getCategoryId());
        assertEquals(0, holder.getPage());
        assertTrue(harness.slotOf(player, GuiKeys.BACK) >= 0, "back button");
        assertEquals(0, harness.slotOfItemIndex(player, 0) >= 0 ? 0 : -1, "first item rendered");
    }

    @Test
    void backButtonReturnsToTheMainMenu() {
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food"));
        harness.click(player, harness.slotOf(player, GuiKeys.BACK));

        assertNull(harness.holder(player).getCategoryId());
    }

    @Test
    void paginationWalksForwardAndBackward() {
        harness.writeDataFile("categories/end.yml", PluginHarness.itemsYaml("POTATO", 20, 5.0));
        harness.reloadAndWait();
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "end"));
        Category end = harness.plugin.getShopConfig().getCategories().get("end");
        assertEquals(3, end.totalPages());
        assertEquals(-1, harness.slotOf(player, GuiKeys.PREV_PAGE), "no previous button on the first page");

        harness.click(player, harness.slotOf(player, GuiKeys.NEXT_PAGE));
        assertEquals(1, harness.holder(player).getPage());
        assertTrue(harness.slotOf(player, GuiKeys.PREV_PAGE) >= 0);

        harness.click(player, harness.slotOf(player, GuiKeys.PREV_PAGE));
        assertEquals(0, harness.holder(player).getPage());
    }

    @Test
    void lastPageHasNoNextButtonAndShowsTheRemainingItems() {
        harness.writeDataFile("categories/end.yml", PluginHarness.itemsYaml("POTATO", 20, 5.0));
        harness.reloadAndWait();
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "end"));
        harness.click(player, harness.slotOf(player, GuiKeys.NEXT_PAGE));
        harness.click(player, harness.slotOf(player, GuiKeys.NEXT_PAGE));

        assertEquals(2, harness.holder(player).getPage());
        assertEquals(-1, harness.slotOf(player, GuiKeys.NEXT_PAGE));
        assertTrue(harness.slotOfItemIndex(player, 18) >= 0);
        assertTrue(harness.slotOfItemIndex(player, 19) >= 0);
        assertEquals(-1, harness.slotOfItemIndex(player, 20));
    }

    @Test
    void selectingAnItemOpensTheConfirmMenuWithAmountButtons() {
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food"));
        harness.click(player, harness.slotOfItemIndex(player, 0));

        GuiHolder holder = harness.holder(player);
        assertNotNull(holder.getConfirmItem());
        assertEquals(Material.POTATO, holder.getConfirmItem().material());
        assertEquals(36, harness.top(player).getSize());
        assertTrue(harness.slotOf(player, GuiKeys.CONFIRM) >= 0);
        assertTrue(harness.slotOf(player, GuiKeys.CANCEL) >= 0);
        assertTrue(harness.slotOf(player, GuiKeys.SET_MAX) >= 0);
        assertEquals(-1, harness.slotOf(player, GuiKeys.SET_MIN), "no minus buttons at the minimum amount");
    }

    @Test
    void amountButtonsChangeTheSelectedAmountWithinBounds() {
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food"));
        harness.click(player, harness.slotOfItemIndex(player, 0));

        harness.click(player, 15);
        assertEquals(17, harness.holder(player).getSelectedAmount());

        harness.click(player, harness.slotOf(player, GuiKeys.SET_MAX));
        assertEquals(64, harness.holder(player).getSelectedAmount());
        assertEquals(-1, harness.slotOf(player, GuiKeys.SET_MAX), "no plus buttons at the maximum amount");

        harness.click(player, 11);
        assertEquals(48, harness.holder(player).getSelectedAmount());

        harness.click(player, harness.slotOf(player, GuiKeys.SET_MIN));
        assertEquals(1, harness.holder(player).getSelectedAmount());
    }

    @Test
    void cancelReturnsToTheSamePageOfTheCategory() {
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food"));
        harness.click(player, harness.slotOfItemIndex(player, 0));
        harness.click(player, harness.slotOf(player, GuiKeys.CANCEL));

        assertEquals("food", harness.holder(player).getCategoryId());
        assertNull(harness.holder(player).getConfirmItem());
    }

    @Test
    void dropAndDoubleClickDoNotTriggerActions() {
        ShopGui.open(player);
        int foodIcon = harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food");

        harness.click(player, ClickType.DROP, foodIcon);
        harness.click(player, ClickType.DOUBLE_CLICK, foodIcon);
        harness.click(player, ClickType.NUMBER_KEY, foodIcon);

        assertNull(harness.holder(player).getCategoryId(), "still on the main menu");
    }

    @Test
    void bottomInventoryClicksAreCancelledWhileTheGuiIsOpen() {
        ShopGui.open(player);
        player.getInventory().setItem(0, new org.bukkit.inventory.ItemStack(Material.DIRT, 5));

        InventoryClickEvent event = harness.click(player, 27);

        assertTrue(event.isCancelled());
        assertEquals(5, harness.count(player, Material.DIRT));
    }
}
