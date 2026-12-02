package it.onlynelchilling.donutshop.integration;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

final class FakeEconomy {

    private final Map<UUID, Double> balances = new ConcurrentHashMap<>();
    private final AtomicInteger withdrawCalls = new AtomicInteger();
    private final Economy proxy;
    private volatile String failWithdrawWith;
    private volatile String withdrawThreadName;

    FakeEconomy() {
        InvocationHandler handler = (ignored, method, args) -> switch (method.getName()) {
            case "has" -> balanceOf((OfflinePlayer) args[0]) >= (double) args[1];
            case "getBalance" -> balanceOf((OfflinePlayer) args[0]);
            case "withdrawPlayer" -> withdraw((OfflinePlayer) args[0], (double) args[1]);
            case "depositPlayer" -> deposit((OfflinePlayer) args[0], (double) args[1]);
            case "format" -> "$" + args[0];
            case "isEnabled" -> true;
            case "getName" -> "FakeEconomy";
            case "hasAccount" -> true;
            default -> defaultValue(method.getReturnType());
        };
        this.proxy = (Economy) Proxy.newProxyInstance(
                Economy.class.getClassLoader(), new Class<?>[]{Economy.class}, handler);
    }

    Economy economy() {
        return proxy;
    }

    void setBalance(UUID id, double value) {
        balances.put(id, value);
    }

    double balance(UUID id) {
        return balances.getOrDefault(id, 0.0);
    }

    int withdrawCalls() {
        return withdrawCalls.get();
    }

    String withdrawThreadName() {
        return withdrawThreadName;
    }

    void failWithdrawWith(String message) {
        this.failWithdrawWith = message;
    }

    private double balanceOf(OfflinePlayer player) {
        return balances.getOrDefault(player.getUniqueId(), 0.0);
    }

    private EconomyResponse withdraw(OfflinePlayer player, double amount) {
        withdrawCalls.incrementAndGet();
        withdrawThreadName = Thread.currentThread().getName();
        if (failWithdrawWith != null) {
            return new EconomyResponse(0, balanceOf(player), EconomyResponse.ResponseType.FAILURE, failWithdrawWith);
        }
        double updated = balances.merge(player.getUniqueId(), -amount, Double::sum);
        return new EconomyResponse(amount, updated, EconomyResponse.ResponseType.SUCCESS, null);
    }

    private EconomyResponse deposit(OfflinePlayer player, double amount) {
        double updated = balances.merge(player.getUniqueId(), amount, Double::sum);
        return new EconomyResponse(amount, updated, EconomyResponse.ResponseType.SUCCESS, null);
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == double.class) return 0.0;
        return null;
    }
}
