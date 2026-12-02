package it.onlynelchilling.donutshop.shop;

import it.onlynelchilling.donutshop.DonutShop;
import it.onlynelchilling.donutshop.config.ShopItem;
import org.bukkit.entity.Player;

@Deprecated(since = "1.3.0")
public class PurchaseHandler {

    @Deprecated(since = "1.3.0")
    public static void handle(Player player, ShopItem item, int amount) {
        DonutShop.getInstance().getPurchaseService().purchase(player, item, amount, () -> { });
    }
}
