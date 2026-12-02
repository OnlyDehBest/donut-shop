package it.onlynelchilling.donutshop.integration;

import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.mockbukkit.mockbukkit.scheduler.BukkitSchedulerMock;

import java.util.concurrent.atomic.AtomicInteger;

final class CountingScheduler extends BukkitSchedulerMock {

    private final AtomicInteger scheduled = new AtomicInteger();
    private final AtomicInteger repeating = new AtomicInteger();

    int scheduled() {
        return scheduled.get();
    }

    int repeating() {
        return repeating.get();
    }

    @Override
    public synchronized BukkitTask runTask(Plugin plugin, Runnable task) {
        scheduled.incrementAndGet();
        return super.runTask(plugin, task);
    }

    @Override
    public synchronized BukkitTask runTaskLater(Plugin plugin, Runnable task, long delay) {
        scheduled.incrementAndGet();
        return super.runTaskLater(plugin, task, delay);
    }

    @Override
    public synchronized BukkitTask runTaskAsynchronously(Plugin plugin, Runnable task) {
        scheduled.incrementAndGet();
        return super.runTaskAsynchronously(plugin, task);
    }

    @Override
    public synchronized BukkitTask runTaskTimer(Plugin plugin, Runnable task, long delay, long period) {
        scheduled.incrementAndGet();
        repeating.incrementAndGet();
        return super.runTaskTimer(plugin, task, delay, period);
    }
}
