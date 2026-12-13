package id.apex.hardcore.listeners;

import id.apex.hardcore.ApexHardcore;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Listener kematian persis FaintSystem:
 * Mencegat damage mematikan agar player tidak mati beneran (tidak muncul layar 'Spectate World' / 'Respawn'),
 * dan langsung memulai sinematik faint di tempat kematian asli (bukan di awal spawn).
 */
public class DeathListener implements Listener {

    private final ApexHardcore plugin;

    public DeathListener(ApexHardcore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Player player = (Player) event.getEntity();

        // Jika sedang dalam sinematik atau ruang tunggu, batalkan semua damage
        if (plugin.getLimboManager().isRestricted(player)) {
            event.setCancelled(true);
            return;
        }

        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }

        double finalDamage = event.getDamage();
        try {
            finalDamage = event.getFinalDamage();
        } catch (Throwable ignored) {}

        if (player.getHealth() - finalDamage > 0.0) {
            return;
        }

        // Jika player memegang Totem of Undying, biarkan totem aktif
        if (hasTotem(player)) {
            return;
        }

        Location deathLoc = player.getLocation().clone();
        if (deathLoc.getY() < -50) {
            int safeY = deathLoc.getWorld() != null ? deathLoc.getWorld().getHighestBlockYAt(deathLoc) : 64;
            deathLoc.setY(Math.max(safeY + 1, 64));
        }

        // Cegah kematian vanilla sepenuhnya
        event.setCancelled(true);
        event.setDamage(0);

        // Simpan pending death location agar saat ditarik tepat di lokasi mati
        plugin.getLimboManager().setPendingDeathLocation(player.getUniqueId(), deathLoc);

        // Mulai sinematik faint tepat di tempat kematian player
        Bukkit.getScheduler().runTask(plugin, () -> plugin.getLimboManager().startFaint(player, deathLoc));
    }

    private boolean hasTotem(Player player) {
        try {
            ItemStack main = player.getInventory().getItemInMainHand();
            if (main != null && main.getType() == Material.TOTEM_OF_UNDYING) return true;
            ItemStack off = player.getInventory().getItemInOffHand();
            return off != null && off.getType() == Material.TOTEM_OF_UNDYING;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setDeathMessage(null);

        if (plugin.getLimboManager().isRestricted(player)) {
            return;
        }

        // Tangkap lokasi kematian asli sebelum respawn
        Location deathLoc = player.getLocation().clone();
        if (deathLoc.getY() < -50) {
            int safeY = deathLoc.getWorld() != null ? deathLoc.getWorld().getHighestBlockYAt(deathLoc) : 64;
            deathLoc.setY(Math.max(safeY + 1, 64));
        }

        plugin.getLimboManager().setPendingDeathLocation(player.getUniqueId(), deathLoc);

        // Respawn otomatis & bawa kembali ke tempat kematian, lalu mulai penarikan jiwa di sana
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isDead()) {
                player.spigot().respawn();
            }
            player.teleport(deathLoc);
            plugin.getLimboManager().startFaint(player, deathLoc);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();

        // Jika player sudah di limbo world
        if (plugin.getLimboManager().isInLimbo(player.getUniqueId())) {
            if (plugin.getLimboManager().getLimboWorld() != null) {
                event.setRespawnLocation(
                        new Location(plugin.getLimboManager().getLimboWorld(), 0.5, 100, 0.5));
            }
            return;
        }

        // Jika sedang ditarik jiwanya / baru mati, respawn di lokasi kematian, BUKAN awal spawn!
        Location deathLoc = plugin.getLimboManager().getPendingDeathLocation(player.getUniqueId());
        if (deathLoc != null) {
            event.setRespawnLocation(deathLoc);
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        plugin.getLimboManager().onJoin(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        plugin.getLimboManager().onQuit(event.getPlayer());
    }
}
