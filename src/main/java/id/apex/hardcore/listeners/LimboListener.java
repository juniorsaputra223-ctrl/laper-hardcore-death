package id.apex.hardcore.listeners;

import id.apex.hardcore.ApexHardcore;
import id.apex.hardcore.utils.MessageUtils;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;

import java.util.List;

/**
 * Listener pembatasan aksi saat pemain dalam sinematik kematian atau sedang di Kehampaan (Limbo).
 */
public class LimboListener implements Listener {

    private final ApexHardcore plugin;

    public LimboListener(ApexHardcore plugin) {
        this.plugin = plugin;
    }

    private boolean isFreelyPlaying(Player player) {
        if (player == null) return true;
        if (player.getGameMode() == org.bukkit.GameMode.SURVIVAL || player.getGameMode() == org.bukkit.GameMode.CREATIVE) {
            World limboWorld = plugin.getLimboManager().getLimboWorld();
            if (limboWorld == null || !player.getWorld().equals(limboWorld)) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockBreak(BlockBreakEvent event) {
        if (isFreelyPlaying(event.getPlayer())) return;
        if (plugin.getLimboManager().isRestricted(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (isFreelyPlaying(event.getPlayer())) return;
        if (plugin.getLimboManager().isRestricted(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (isFreelyPlaying(event.getPlayer())) return;
        if (plugin.getLimboManager().isRestricted(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (isFreelyPlaying(event.getPlayer())) return;
        if (plugin.getLimboManager().isRestricted(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent event) {
        if (isFreelyPlaying(event.getPlayer())) return;
        if (plugin.getLimboManager().isRestricted(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player) {
            Player player = (Player) event.getEntity();
            if (isFreelyPlaying(player)) return;
            if (plugin.getLimboManager().isRestricted(player)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player) {
            Player player = (Player) event.getEntity();
            if (isFreelyPlaying(player)) return;
            if (plugin.getLimboManager().isRestricted(player)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player) {
            Player damager = (Player) event.getDamager();
            if (!isFreelyPlaying(damager) && plugin.getLimboManager().isRestricted(damager)) {
                event.setCancelled(true);
            }
        }
        if (event.getEntity() instanceof Player) {
            Player victim = (Player) event.getEntity();
            if (!isFreelyPlaying(victim) && plugin.getLimboManager().isRestricted(victim)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player) {
            Player victim = (Player) event.getEntity();
            if (isFreelyPlaying(victim)) return;
            if (plugin.getLimboManager().isRestricted(victim)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player) {
            Player player = (Player) event.getTarget();
            if (isFreelyPlaying(player)) return;
            if (plugin.getLimboManager().isRestricted(player)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE) {
            id.apex.hardcore.cinematic.CinematicSession session = plugin.getLimboManager().getSession(player.getUniqueId());
            if (session != null) {
                // Selalu izinkan jika sesi sinematik sedang aktif agar kamera tidak terblokir
                return;
            }
        }
    }

    /**
     * Cegah Ender Dragon, Ender Crystal, dan mob lain spawn di dunia Kehampaan.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntitySpawn(EntitySpawnEvent event) {
        World limboWorld = plugin.getLimboManager().getLimboWorld();
        if (limboWorld != null && event.getLocation().getWorld().equals(limboWorld)) {
            if (event.getEntity() instanceof EnderDragon || event.getEntity() instanceof EnderCrystal) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        World limboWorld = plugin.getLimboManager().getLimboWorld();
        if (limboWorld != null && event.getLocation().getWorld().equals(limboWorld)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        World limboWorld = plugin.getLimboManager().getLimboWorld();
        if (limboWorld != null && player.getWorld().equals(limboWorld)) {
            plugin.getLimboManager().cleanupDragon();
            try {
                org.bukkit.boss.DragonBattle battle = limboWorld.getEnderDragonBattle();
                if (battle != null && battle.getBossBar() != null) {
                    battle.getBossBar().setVisible(false);
                    battle.getBossBar().removePlayer(player);
                }
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Cegah jatuh ke void di dunia Kehampaan.
     */
    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        World limboWorld = plugin.getLimboManager().getLimboWorld();

        if (limboWorld != null && player.getWorld().equals(limboWorld)) {
            if (player.getLocation().getY() < 50.0) {
                Location safe = new Location(limboWorld, 0.5, 100.0, 0.5, player.getLocation().getYaw(), player.getLocation().getPitch());
                player.teleport(safe);
            }
        }
    }

    /**
     * Isolasi chat arwah di Kehampaan:
     * "Chat di sini hanya terdengar oleh sesama arwah."
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player sender = event.getPlayer();
        boolean senderInLimbo = plugin.getLimboManager().isInLimbo(sender.getUniqueId()) ||
                plugin.getLimboManager().isBeingPulled(sender.getUniqueId());

        if (senderInLimbo) {
            event.setFormat(MessageUtils.colorize("&5⟨&d♡ &bᴀʀᴡᴀʜ&5⟩ &7%s&8: &f%s"));
            event.getRecipients().removeIf(recipient ->
                    !plugin.getLimboManager().isInLimbo(recipient.getUniqueId()) &&
                            !recipient.hasPermission("apexhardcore.admin") &&
                            !recipient.hasPermission("faint.admin"));
        } else {
            event.getRecipients().removeIf(recipient ->
                    plugin.getLimboManager().isInLimbo(recipient.getUniqueId()));
        }
    }

    /**
     * Pembatasan command di Kehampaan.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (isFreelyPlaying(player)) return;
        if (!plugin.getLimboManager().isRestricted(player)) return;

        if (player.hasPermission("faint.bypass") || player.hasPermission("apexhardcore.bypass")) {
            return;
        }

        String msg = event.getMessage().substring(1).trim().toLowerCase();
        String[] parts = msg.split("\\s+", 2);
        String cmd = parts[0];

        // Biarkan OP memakai perintah pemulihan langsung atau melalui alias /apex.
        if (player.isOp() && isSetLifeCommand(parts)) {
            return;
        }

        List<String> allowed = plugin.getLimboManager().allowedCommands();
        if (allowed != null) {
            for (String a : allowed) {
                if (cmd.equalsIgnoreCase(a.toLowerCase())) {
                    return;
                }
            }
        }

        event.setCancelled(true);
        player.sendMessage(MessageUtils.colorize("&c&l✕ &cᴋᴀᴍᴜ ᴛɪᴅᴀᴋ ʙɪꜱᴀ ᴍᴇɴɢɢᴜɴᴀᴋᴀɴ ᴄᴏᴍᴍᴀɴᴅ ɪɴɪ ꜱᴀᴀᴛ ꜱᴇᴅᴀɴɢ ᴅᴀʟᴀᴍ ᴋᴇᴀᴅᴀᴀɴ ᴍᴀᴛɪ!"));
    }

    private boolean isSetLifeCommand(String[] parts) {
        if (parts.length == 0) return false;
        if (parts[0].equals("setlife")) return true;
        if (!parts[0].equals("apex") && !parts[0].equals("ahc") && !parts[0].equals("apexhardcore")) {
            return false;
        }
        if (parts.length < 2) return false;
        String subcommand = parts[1].split("\\s+", 2)[0];
        return subcommand.equals("setlife") || subcommand.equals("revive");
    }
}
