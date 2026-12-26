/*
 * This file is part of DecentHolograms, licensed under the GNU GPL v3.0 License.
 * Copyright (C) DecentSoftware.eu
 *
 * LMili adaptation: implements the upstream PlatformScheduler contract on
 * top of the LMili unified scheduler (via the universal SchedulerAdapter
 * in eu.decentsoftware.holograms.lmili.scheduler). No plugin threads are
 * created on LMili.
 */

package eu.decentsoftware.holograms.platform.bukkit.scheduler;

import eu.decentsoftware.holograms.lmili.scheduler.Cancellable;
import eu.decentsoftware.holograms.lmili.scheduler.SchedulerAdapter;
import eu.decentsoftware.holograms.lmili.scheduler.Schedulers;
import eu.decentsoftware.holograms.platform.api.player.PlatformPlayer;
import eu.decentsoftware.holograms.platform.api.scheduler.PlatformScheduler;
import eu.decentsoftware.holograms.platform.api.scheduler.TaskHandle;
import eu.decentsoftware.holograms.platform.bukkit.player.BukkitPlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * A {@link PlatformScheduler} backed by LMili unified scheduling.
 * Only constructed after platform detection confirms LMili.
 */
public class LMiliPlatformScheduler implements PlatformScheduler {

    private final SchedulerAdapter scheduler;

    public LMiliPlatformScheduler(@NotNull Plugin plugin) {
        Objects.requireNonNull(plugin, "plugin cannot be null");
        this.scheduler = Schedulers.get(plugin);
    }

    @NotNull
    @Override
    public TaskHandle runGlobal(@NotNull Runnable task) {
        Objects.requireNonNull(task, "task cannot be null");
        // Delayed by 0 ticks so the caller still gets a cancellable handle;
        // runs on the unified scheduler, off the region tick threads.
        return handle(scheduler.runDelayed(task, 0L));
    }

    @NotNull
    @Override
    public TaskHandle runGlobalLater(@NotNull Runnable task, long delayTicks) {
        Objects.requireNonNull(task, "task cannot be null");
        return handle(scheduler.runDelayed(task, delayTicks));
    }

    @NotNull
    @Override
    public TaskHandle runGlobalTimer(@NotNull Runnable task, long delayTicks, long periodTicks) {
        Objects.requireNonNull(task, "task cannot be null");
        return handle(scheduler.runRepeating(task, delayTicks, periodTicks));
    }

    @NotNull
    @Override
    public TaskHandle runForPlayer(@NotNull PlatformPlayer player, @NotNull Runnable task) {
        return runForPlayerLater(player, task, 0L);
    }

    @NotNull
    @Override
    public TaskHandle runForPlayerLater(@NotNull PlatformPlayer player, @NotNull Runnable task, long delayTicks) {
        Objects.requireNonNull(player, "player cannot be null");
        Objects.requireNonNull(task, "task cannot be null");
        Player bukkitPlayer = bukkitPlayer(player);
        // Delay on the unified scheduler first, then hop to the thread that
        // owns the player; dropped by the adapter if the player is gone.
        return handle(scheduler.runDelayed(() -> scheduler.runForEntity(bukkitPlayer, task), delayTicks));
    }

    @NotNull
    @Override
    public TaskHandle runAsync(@NotNull Runnable task) {
        Objects.requireNonNull(task, "task cannot be null");
        return handle(scheduler.runAsync(task));
    }

    @NotNull
    @Override
    public TaskHandle runAsyncLater(@NotNull Runnable task, long delayTicks) {
        Objects.requireNonNull(task, "task cannot be null");
        return handle(scheduler.runAsyncDelayed(task, delayTicks));
    }

    @NotNull
    @Override
    public TaskHandle runAsyncTimer(@NotNull Runnable task, long delayTicks, long periodTicks) {
        Objects.requireNonNull(task, "task cannot be null");
        return handle(scheduler.runAsyncRepeating(task, delayTicks, periodTicks));
    }

    private static Player bukkitPlayer(PlatformPlayer player) {
        if (!(player instanceof BukkitPlayer)) {
            throw new IllegalArgumentException("Player must be of type " + BukkitPlayer.class.getName());
        }
        return ((BukkitPlayer) player).getBukkitPlayer();
    }

    private static TaskHandle handle(Cancellable cancellable) {
        return new TaskHandle() {
            @Override
            public void cancel() {
                cancellable.cancel();
            }

            @Override
            public boolean isCancelled() {
                return cancellable.isCancelled();
            }
        };
    }
}
