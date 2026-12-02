package it.onlynelchilling.donutshop.service;

import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

public final class PluginExecutors {

    private static final long SHUTDOWN_WAIT_SECONDS = 5L;

    private final ExecutorService economy;
    private final ExecutorService fileIo;
    private final Executor mainThread;

    public PluginExecutors(JavaPlugin plugin) {
        this.economy = Executors.newSingleThreadExecutor(namedDaemon("DonutShop-Economy"));
        this.fileIo = Executors.newSingleThreadExecutor(namedDaemon("DonutShop-FileIO"));
        this.mainThread = task -> {
            try {
                plugin.getServer().getScheduler().runTask(plugin, task);
            } catch (IllegalPluginAccessException exception) {
                task.run();
            }
        };
    }

    public Executor economy() {
        return economy;
    }

    public Executor fileIo() {
        return fileIo;
    }

    public Executor mainThread() {
        return mainThread;
    }

    public void shutdown() {
        economy.shutdown();
        fileIo.shutdown();
        awaitTermination(economy);
        awaitTermination(fileIo);
    }

    private static void awaitTermination(ExecutorService executor) {
        try {
            if (!executor.awaitTermination(SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private static ThreadFactory namedDaemon(String name) {
        return task -> {
            Thread thread = new Thread(task, name);
            thread.setDaemon(true);
            return thread;
        };
    }
}
