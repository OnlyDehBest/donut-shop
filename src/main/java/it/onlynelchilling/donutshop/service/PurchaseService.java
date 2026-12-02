package it.onlynelchilling.donutshop.service;

import it.onlynelchilling.donutshop.DonutShop;
import it.onlynelchilling.donutshop.config.CustomEconomy;
import it.onlynelchilling.donutshop.config.MainConfig;
import it.onlynelchilling.donutshop.config.MessagesConfig;
import it.onlynelchilling.donutshop.config.ShopItem;
import it.onlynelchilling.donutshop.config.SoundConfig;
import it.onlynelchilling.donutshop.shop.LocalizedNumberParser;
import it.onlynelchilling.donutshop.shop.PlaceholderHook;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.logging.Level;

public final class PurchaseService {

    private enum EconomyOutcome { SUCCESS, INSUFFICIENT_FUNDS, TRANSACTION_ERROR }

    private record EconomyResult(EconomyOutcome outcome, String formattedPrice) {

        static EconomyResult success(String formattedPrice) {
            return new EconomyResult(EconomyOutcome.SUCCESS, formattedPrice);
        }

        static EconomyResult of(EconomyOutcome outcome) {
            return new EconomyResult(outcome, null);
        }
    }

    private record PurchaseRequest(Player player, ShopItem item, int amount, double totalPrice, Runnable onFinished) {
    }

    private final DonutShop plugin;
    private final PluginExecutors executors;
    private final Set<UUID> purchasesInFlight = ConcurrentHashMap.newKeySet();

    public PurchaseService(DonutShop plugin, PluginExecutors executors) {
        this.plugin = plugin;
        this.executors = executors;
    }

    public void purchase(Player player, ShopItem item, int requestedAmount, Runnable onFinished) {
        if (!purchasesInFlight.add(player.getUniqueId())) {
            onFinished.run();
            return;
        }

        PurchaseRequest request = null;
        try {
            request = buildRequest(player, item, requestedAmount, onFinished);
            if (request != null) {
                start(request);
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Purchase failed for " + player.getName(), exception);
            if (request != null) {
                reject(request, "transaction-error");
            } else {
                finish(player, onFinished);
            }
        }
    }

    private PurchaseRequest buildRequest(Player player, ShopItem item, int requestedAmount, Runnable onFinished) {
        int amount = Math.max(1, Math.min(requestedAmount, item.maxStack()));
        double totalPrice = item.price() / item.amount() * amount;
        PurchaseRequest request = new PurchaseRequest(player, item, amount, totalPrice, onFinished);

        if (!Double.isFinite(totalPrice) || totalPrice < 0.0) {
            plugin.getLogger().severe("Refusing purchase of " + item.material() + " for "
                    + player.getName() + ": invalid total price " + totalPrice);
            reject(request, "transaction-error");
            return null;
        }

        if (!isCommandItem(item) && !InventorySpaceChecker.canHold(player, item.material(), amount)) {
            reject(request, "inventory-full");
            return null;
        }
        return request;
    }

    private void start(PurchaseRequest request) {
        CustomEconomy custom = plugin.getMainConfig().getCustomEconomy(request.item().economy());
        if (custom != null) {
            purchaseWithCustomEconomy(request, custom);
        } else {
            purchaseWithVault(request);
        }
    }

    private void purchaseWithCustomEconomy(PurchaseRequest request, CustomEconomy custom) {
        Player player = request.player();
        MainConfig config = plugin.getMainConfig();

        if (custom.takeCommand() == null || custom.takeCommand().isEmpty()) {
            plugin.getLogger().severe("Cannot process '" + custom.id() + "' purchase for "
                    + player.getName() + ": take-command is not configured");
            reject(request, "transaction-error");
            return;
        }

        double balance = readCustomBalance(player, custom);
        if (balance < 0) {
            reject(request, "transaction-error");
            return;
        }

        if (config.isDebug()) {
            plugin.getLogger().info("[debug] " + player.getName() + " purchase check: economy='" + custom.id()
                    + "' balance=" + balance + " totalPrice=" + request.totalPrice()
                    + " (amount=" + request.amount() + ")");
        }

        if (balance < request.totalPrice()) {
            reject(request, "insufficient-funds");
            return;
        }

        String takeCommand = custom.takeCommand()
                .replace("%player%", player.getName())
                .replace("%amount%", String.valueOf(Math.round(request.totalPrice())));
        if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), takeCommand)) {
            reject(request, "transaction-error");
            return;
        }

        deliver(request, custom.formatPrice(request.totalPrice()));
        finish(player, request.onFinished());
    }

    private void purchaseWithVault(PurchaseRequest request) {
        Economy economy = plugin.getVaultHook().getEconomy();
        boolean asyncEconomy = plugin.getMainConfig().isAsyncEconomy();
        Executor economyExecutor = asyncEconomy ? executors.economy() : Runnable::run;
        Executor completionExecutor = asyncEconomy ? executors.mainThread() : Runnable::run;

        CompletableFuture
                .supplyAsync(() -> withdraw(economy, request), economyExecutor)
                .exceptionally(error -> {
                    plugin.getLogger().log(Level.SEVERE, "Economy error for " + request.player().getName(), error);
                    return EconomyResult.of(EconomyOutcome.TRANSACTION_ERROR);
                })
                .thenAcceptAsync(result -> completeVaultPurchase(request, economy, result), completionExecutor);
    }

    private EconomyResult withdraw(Economy economy, PurchaseRequest request) {
        Player player = request.player();
        if (!economy.has(player, request.totalPrice())) {
            return EconomyResult.of(EconomyOutcome.INSUFFICIENT_FUNDS);
        }
        EconomyResponse response = economy.withdrawPlayer(player, request.totalPrice());
        if (!response.transactionSuccess()) {
            return EconomyResult.of(EconomyOutcome.TRANSACTION_ERROR);
        }
        return EconomyResult.success(economy.format(request.totalPrice()));
    }

    private void completeVaultPurchase(PurchaseRequest request, Economy economy, EconomyResult result) {
        Player player = request.player();
        try {
            switch (result.outcome()) {
                case SUCCESS -> {
                    if (player.isOnline()) {
                        deliver(request, result.formattedPrice());
                    } else {
                        refund(economy, request);
                    }
                }
                case INSUFFICIENT_FUNDS -> notifyFailure(request, "insufficient-funds");
                case TRANSACTION_ERROR -> notifyFailure(request, "transaction-error");
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Failed to complete purchase for " + player.getName(), exception);
            if (result.outcome() == EconomyOutcome.SUCCESS) {
                refund(economy, request);
            }
        } finally {
            finish(player, request.onFinished());
        }
    }

    private void refund(Economy economy, PurchaseRequest request) {
        executors.economy().execute(() -> {
            EconomyResponse response = economy.depositPlayer(request.player(), request.totalPrice());
            if (!response.transactionSuccess()) {
                plugin.getLogger().severe("Could not refund " + request.totalPrice() + " to "
                        + request.player().getName() + " after a failed delivery: " + response.errorMessage);
            }
        });
    }

    private void deliver(PurchaseRequest request, String formattedPrice) {
        Player player = request.player();
        ShopItem item = request.item();
        int amount = request.amount();

        if (isCommandItem(item)) {
            runCommands(player, item, amount);
        } else {
            giveItems(player, item, amount);
        }

        plugin.getMessagesConfig().sendPrefixed(player, "purchase-success",
                Placeholder.unparsed("amount", String.valueOf(amount)),
                Placeholder.component("item", item.displayName()),
                Placeholder.unparsed("price", formattedPrice));
        plugin.getSoundConfig().play(player, "confirm-purchase");

        if (plugin.getMainConfig().isPrintConsole()) {
            plugin.getLogger().info(player.getName() + " purchased " + amount + "x "
                    + item.material().name() + " for " + formattedPrice);
        }
    }

    private void runCommands(Player player, ShopItem item, int amount) {
        int repetitions = amount / Math.max(1, item.amount());
        for (int repetition = 0; repetition < repetitions; repetition++) {
            for (String command : item.commands()) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.replace("%player%", player.getName()));
            }
        }
    }

    private void giveItems(Player player, ShopItem item, int amount) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(new ItemStack(item.material(), amount));
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    private void reject(PurchaseRequest request, String messageKey) {
        notifyFailure(request, messageKey);
        finish(request.player(), request.onFinished());
    }

    private void notifyFailure(PurchaseRequest request, String messageKey) {
        MessagesConfig messages = plugin.getMessagesConfig();
        SoundConfig sounds = plugin.getSoundConfig();
        messages.sendPrefixed(request.player(), messageKey);
        sounds.play(request.player(), "purchase-error");
    }

    private void finish(Player player, Runnable onFinished) {
        purchasesInFlight.remove(player.getUniqueId());
        try {
            onFinished.run();
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Post-purchase callback failed for " + player.getName(), exception);
        }
    }

    private boolean isCommandItem(ShopItem item) {
        List<String> commands = item.commands();
        return commands != null && !commands.isEmpty();
    }

    private double readCustomBalance(Player player, CustomEconomy economy) {
        String placeholder = economy.balancePlaceholder();
        if (placeholder == null || placeholder.isEmpty()) {
            plugin.getLogger().severe("Cannot read '" + economy.id()
                    + "' balance: balance-placeholder is empty in config.yml");
            return -1;
        }
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
            plugin.getLogger().severe("Cannot read '" + economy.id()
                    + "' balance: PlaceholderAPI is not installed");
            return -1;
        }

        String result = PlaceholderHook.parse(player, placeholder);
        if (plugin.getMainConfig().isDebug()) {
            plugin.getLogger().info("[debug] placeholder '" + placeholder + "' for " + player.getName()
                    + " resolved to: '" + result + "'");
        }
        if (result.isEmpty() || result.equals(placeholder) || result.contains("%")) {
            plugin.getLogger().warning("Placeholder '" + placeholder + "' for economy '" + economy.id()
                    + "' was not resolved (got '" + result + "'). "
                    + "Check that the expansion providing it is installed and the name is correct.");
            return -1;
        }

        OptionalDouble parsed = LocalizedNumberParser.parse(result);
        if (parsed.isEmpty()) {
            plugin.getLogger().warning("Placeholder '" + placeholder + "' (economy '" + economy.id()
                    + "') returned a non-numeric value: '" + result + "'");
            return -1;
        }
        return parsed.getAsDouble();
    }
}
