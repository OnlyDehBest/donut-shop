package it.onlynelchilling.donutshop.command;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Default;
import co.aikar.commands.annotation.Subcommand;
import it.onlynelchilling.donutshop.DonutShop;
import it.onlynelchilling.donutshop.service.ReloadService;
import it.onlynelchilling.donutshop.gui.ShopGui;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@CommandAlias("shop")
public class ShopCommand extends BaseCommand {

    private final ReloadService reloadService;

    public ShopCommand() {
        this(DonutShop.getInstance().getReloadService());
    }

    public ShopCommand(ReloadService reloadService) {
        this.reloadService = reloadService;
    }

    @Default
    public void onShop(Player player) {
        ShopGui.open(player);
    }

    @Subcommand("reload")
    @CommandPermission("donutshop.reload")
    public void onReload(CommandSender sender) {
        reloadService.reload(sender);
    }
}
