package it.onlynelchilling.donutshop.service;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.IllegalPluginAccessException;

import java.util.Queue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public final class PluginExecutors {

    private static final Runnable STOP_SIGNAL = () -> { };
    private static final long WORKER_JOIN_MILLIS = 5_000L;

    private final JavaPlugin plugin;
    private final BlockingQueue<Runnable> workerQueue = new LinkedBlockingQueue<>();
    private final Queue<Runnable> mainThreadQueue = new ConcurrentLinkedQueue<>();
    private final Thread worker;
    private final AtomicBoolean drainScheduled = new AtomicBoolean();
    private final Executor background;
    private final Executor mainThread;
    private volatile boolean acceptingBackground = true;
    private volatile boolean acceptingMainThread = true;

    public PluginExecutors(JavaPlugin plugin) {
        this.plugin = plugin;
        this.background = job -> {
            if (acceptingBackground) {
                workerQueue.add(job);
            } else {
                runGuarded(job);
            }
        };
        this.mainThread = job -> {
            if (acceptingMainThread) {
                mainThreadQueue.add(job);
                scheduleDrain();
            } else {
                runGuarded(job);
            }
        };
        this.worker = new Thread(this::runWorkerLoop, "DonutShop-Worker");
        this.worker.setDaemon(true);
        this.worker.start();
    }

    public Executor economy() {
        return background;
    }

    public Executor fileIo() {
        return background;
    }

    public Executor mainThread() {
        return mainThread;
    }

    public void shutdown() {
        acceptingBackground = false;
        workerQueue.add(STOP_SIGNAL);
        joinWorker();
        drainMainThreadQueue();
        acceptingMainThread = false;
        drainMainThreadQueue();
    }

    private void joinWorker() {
        try {
            worker.join(WORKER_JOIN_MILLIS);
            if (worker.isAlive()) {
                worker.interrupt();
            }
        } catch (InterruptedException exception) {
            worker.interrupt();
            Thread.currentThread().interrupt();
        }
    }

    private void runWorkerLoop() {
        while (true) {
            Runnable job;
            try {
                job = workerQueue.take();
            } catch (InterruptedException exception) {
                return;
            }
            if (job == STOP_SIGNAL) {
                return;
            }
            runGuarded(job);
        }
    }

    private void scheduleDrain() {
        if (!drainScheduled.compareAndSet(false, true)) {
            return;
        }
        try {
            plugin.getServer().getScheduler().runTask(plugin, this::drainOnMainThread);
        } catch (IllegalPluginAccessException exception) {
            drainScheduled.set(false);
        }
    }

    private void drainOnMainThread() {
        drainMainThreadQueue();
        drainScheduled.set(false);
        if (!mainThreadQueue.isEmpty()) {
            scheduleDrain();
        }
    }

    private void drainMainThreadQueue() {
        int pending = mainThreadQueue.size();
        for (int index = 0; index < pending; index++) {
            Runnable job = mainThreadQueue.poll();
            if (job == null) {
                return;
            }
            runGuarded(job);
        }
    }

    private void runGuarded(Runnable job) {
        try {
            job.run();
        } catch (Throwable error) {
            plugin.getLogger().log(Level.SEVERE, "DonutShop job failed", error);
        }
    }
}
