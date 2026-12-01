package com.johnymuffin.beta.discordauth;

import com.legacyminecraft.poseidon.event.profile.PlayerProfileIdChangedEvent;
import com.legacyminecraft.poseidon.event.profile.PlayerProfileNameChangedEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.UUID;
import java.util.logging.Level;

/**
 * Migrates Discord links when a player's name or UUID changes. Changes are
 * batched and saved once on the next tick.
 */
public class ProfileMigrationListener implements Listener {

    private final DiscordAuthentication plugin;

    private boolean flushScheduled;
    private int renamed;
    private int rekeyed;
    private int skipped;

    public ProfileMigrationListener(DiscordAuthentication plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProfileNameChanged(PlayerProfileNameChangedEvent event) {
        if (plugin.getData().renameLinkedUser(event.getProfile().getUniqueId(), event.getNewName())) {
            renamed++;
            scheduleFlush();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProfileIdChanged(PlayerProfileIdChangedEvent event) {
        UUID oldId = event.getOldId();
        UUID newId = event.getNewId();
        DiscordAuthDatafile data = plugin.getData();
        if (oldId.equals(newId) || !data.isUUIDAlreadyLinked(oldId)) return;

        if (data.isUUIDAlreadyLinked(newId)) {
            plugin.logger(Level.WARNING, "Not migrating Discord link of " + event.getProfile().getName()
                    + " from " + oldId + " to " + newId + ": the new UUID is already linked");
            skipped++;
            scheduleFlush();
            return;
        }

        data.rekeyLinkedUser(oldId, newId);
        rekeyed++;
        scheduleFlush();
    }

    private void scheduleFlush() {
        if (flushScheduled) return;
        flushScheduled = true;
        plugin.getServer().getScheduler().scheduleSyncDelayedTask(plugin, this::flush, 1L);
    }

    private void flush() {
        flushScheduled = false;
        if (renamed > 0 || rekeyed > 0) {
            plugin.getData().saveConfig();
        }
        plugin.logger(Level.INFO, "Profile migration: " + renamed + " renamed, "
                + rekeyed + " re-keyed, " + skipped + " skipped");
        renamed = 0;
        rekeyed = 0;
        skipped = 0;
    }
}
