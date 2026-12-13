package id.apex.hardcore.managers;

import id.apex.hardcore.ApexHardcore;
import id.apex.hardcore.cinematic.CinematicSession;
import id.apex.hardcore.generators.VoidChunkGenerator;
import id.apex.hardcore.utils.MessageUtils;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Pengelola Kematian Sinematik & Dimensi Kehampaan (Limbo) ApexHardcore:
 * - Sinematik Kematian di Overworld: Jiwa Terangkat, Kamera Orbit, Kedipan Mata, dll.
 * - Dimensi Kehampaan Asli Apex: Dunia Void (The End sky magenta), BossBar countdown,
 *   floating di kehampaan, chat sesama arwah, partikel END_ROD, dan kebangkitan otomatis.
 */
public class LimboManager {

    // Tabel interpolasi kelopak mata kedip (FAINT)
    public static final float[][] FAINT_LIDS = new float[][]{
            {0.0f, 1.0f},
            {30.0f, 1.0f},
            {35.0f, 0.0f},
            {38.0f, 0.0f},
            {44.0f, 1.0f},
            {56.0f, 1.0f},
            {61.0f, 0.0f},
            {64.0f, 0.0f},
            {70.0f, 1.0f},
            {82.0f, 1.0f},
            {94.0f, 0.0f},
            {112.0f, 0.0f},
            {122.0f, 1.0f},
            {206.0f, 1.0f},
            {218.0f, 0.0f},
            {224.0f, 0.0f}
    };

    public static final float[][] REVIVE_LIDS = new float[][]{
            {0.0f, 0.0f},
            {8.0f, 0.0f},
            {24.0f, 1.0f},
            {150.0f, 1.0f},
            {162.0f, 0.0f},
            {170.0f, 0.0f}
    };

    private final ApexHardcore plugin;
    private World limboWorld;

    private final Map<UUID, CinematicSession> sessions = new ConcurrentHashMap<>();
    private final Set<UUID> playersInLimbo = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<UUID, BukkitRunnable> activeTimers = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> bossBars = new ConcurrentHashMap<>();
    private final Map<UUID, ArmorStand> arwahStands = new ConcurrentHashMap<>();
    private final Map<UUID, Location> deathLocations = new ConcurrentHashMap<>();
    private final Map<UUID, Location> pendingDeathLocations = new ConcurrentHashMap<>();

    public LimboManager(ApexHardcore plugin) {
        this.plugin = plugin;
    }

    /**
     * Inisialisasi dunia kehampaan dan sistem saat plugin aktif.
     */
    public void start() {
        createLimboWorld();
    }

    /**
     * Membuat atau memuat dunia Kehampaan (Void World).
     */
    public void createLimboWorld() {
        String worldName = plugin.getConfig().getString("limbo-world-name", "kehampaan");
        limboWorld = Bukkit.getWorld(worldName);

        if (limboWorld != null) {
            plugin.getLogger().info("Dunia Kehampaan '" + worldName + "' sudah tersedia.");
            configureLimboWorld();
            return;
        }

        plugin.getLogger().info("Membuat dunia Kehampaan '" + worldName + "'...");
        WorldCreator creator = new WorldCreator(worldName);
        creator.generator(new VoidChunkGenerator());
        creator.type(WorldType.FLAT);
        creator.environment(World.Environment.THE_END); // Memberikan langit magenta/ungu
        creator.generateStructures(false);

        limboWorld = creator.createWorld();
        if (limboWorld != null) {
            configureLimboWorld();
            plugin.getLogger().info("Dunia Kehampaan berhasil dibuat!");
        } else {
            plugin.getLogger().severe("GAGAL membuat dunia Kehampaan!");
        }
    }

    private void configureLimboWorld() {
        if (limboWorld == null) return;
        limboWorld.setDifficulty(Difficulty.PEACEFUL);
        limboWorld.setSpawnFlags(false, false);
        limboWorld.setPVP(false);
        limboWorld.setStorm(false);
        limboWorld.setThundering(false);
        limboWorld.setWeatherDuration(Integer.MAX_VALUE);
        limboWorld.setTime(18000);
        try {
            limboWorld.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
            limboWorld.setGameRule(GameRule.DO_MOB_SPAWNING, false);
            limboWorld.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            limboWorld.setGameRule(GameRule.DO_FIRE_TICK, false);
            limboWorld.setGameRule(GameRule.MOB_GRIEFING, false);
            limboWorld.setGameRule(GameRule.KEEP_INVENTORY, true);
        } catch (Throwable ignored) {}

        // Bersihkan dan cegah Ender Dragon serta BossBar-nya
        cleanupDragon();
        Bukkit.getScheduler().runTaskTimer(plugin, this::cleanupDragon, 20L, 20L);
    }

    /**
     * Menghapus Ender Dragon dan Ender Crystal serta menyembunyikan Dragon BossBar di Kehampaan.
     */
    public void cleanupDragon() {
        if (limboWorld == null) return;

        // 1. Matikan via NMS ServerLevel (disable dragonFight sepenuhnya)
        disableDragonFightNMS(limboWorld);

        // 2. Matikan via Bukkit DragonBattle API
        try {
            org.bukkit.boss.DragonBattle battle = limboWorld.getEnderDragonBattle();
            if (battle != null) {
                if (battle.getBossBar() != null) {
                    battle.getBossBar().setVisible(false);
                    battle.getBossBar().removeAll();
                    for (Player p : limboWorld.getPlayers()) {
                        battle.getBossBar().removePlayer(p);
                    }
                }
                if (battle.getEnderDragon() != null) {
                    battle.getEnderDragon().remove();
                }
                battle.setPreviouslyKilled(true);
                try {
                    battle.setRespawnPhase(org.bukkit.boss.DragonBattle.RespawnPhase.NONE);
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}

        // 3. Hapus semua entity naga dan crystal
        for (org.bukkit.entity.Entity e : limboWorld.getEntities()) {
            if (e instanceof org.bukkit.entity.EnderDragon || e instanceof org.bukkit.entity.EnderCrystal) {
                e.remove();
            }
        }
    }

    private void disableDragonFightNMS(World world) {
        try {
            java.lang.reflect.Method getHandle = world.getClass().getMethod("getHandle");
            Object serverLevel = getHandle.invoke(world);
            Class<?> levelClass = serverLevel.getClass();

            while (levelClass != null && levelClass != Object.class) {
                for (java.lang.reflect.Field field : levelClass.getDeclaredFields()) {
                    if (field.getType().getSimpleName().contains("DragonFight") || 
                        field.getName().toLowerCase().contains("dragonfight")) {
                        field.setAccessible(true);
                        Object fight = field.get(serverLevel);
                        if (fight != null) {
                            for (java.lang.reflect.Field fightField : fight.getClass().getDeclaredFields()) {
                                if (fightField.getType().getSimpleName().contains("BossEvent") || 
                                    fightField.getType().getSimpleName().contains("BossBar")) {
                                    fightField.setAccessible(true);
                                    Object bossEvent = fightField.get(fight);
                                    if (bossEvent != null) {
                                        try {
                                            java.lang.reflect.Method setVisible = bossEvent.getClass().getMethod("setVisible", boolean.class);
                                            setVisible.invoke(bossEvent, false);
                                        } catch (Throwable ignored) {}
                                        try {
                                            java.lang.reflect.Method removeAll = bossEvent.getClass().getMethod("removeAllPlayers");
                                            removeAll.invoke(bossEvent);
                                        } catch (Throwable ignored) {}
                                    }
                                }
                            }
                            field.set(serverLevel, null);
                        }
                    }
                }
                levelClass = levelClass.getSuperclass();
            }
        } catch (Throwable ignored) {}
    }

    public World getLimboWorld() {
        return limboWorld;
    }

    public Pose faintPose() {
        String p = plugin.getConfig().getString("faint-pose", "SLEEPING");
        try {
            return Pose.valueOf(p);
        } catch (Throwable t) {
            return Pose.SLEEPING;
        }
    }

    public List<String> allowedCommands() {
        return plugin.getConfig().getStringList("allowed-commands");
    }

    public List<String> deadPlayerNames() {
        List<String> list = new ArrayList<>();
        for (UUID u : playersInLimbo) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) list.add(p.getName());
        }
        for (UUID u : sessions.keySet()) {
            Player p = Bukkit.getPlayer(u);
            if (p != null && !list.contains(p.getName())) list.add(p.getName());
        }
        return list;
    }

    public boolean isRestricted(Player player) {
        if (player == null) return false;
        World currentWorld = player.getWorld();
        if (limboWorld != null && !currentWorld.equals(limboWorld)) {
            // Jika pemain sudah berada di Survival/Creative di dunia normal, mereka bebas bermain!
            if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.CREATIVE) {
                return false;
            }
        }
        UUID uuid = player.getUniqueId();
        if (sessions.containsKey(uuid) || playersInLimbo.contains(uuid)) {
            return true;
        }
        // Kenali kembali pemain Limbo setelah plugin/server restart, saat map runtime kosong.
        return limboWorld != null && currentWorld.equals(limboWorld) &&
                (player.getGameMode() == GameMode.ADVENTURE || player.getGameMode() == GameMode.SPECTATOR);
    }

    public boolean isInLimbo(UUID uuid) {
        return playersInLimbo.contains(uuid);
    }

    public CinematicSession getSession(UUID uuid) {
        return sessions.get(uuid);
    }

    public boolean isBeingPulled(UUID uuid) {
        CinematicSession s = sessions.get(uuid);
        return s != null && s.getType() == CinematicSession.Type.FAINT;
    }

    public boolean isResurrecting(UUID uuid) {
        CinematicSession s = sessions.get(uuid);
        return s != null && s.getType() == CinematicSession.Type.REVIVE;
    }

    public void onJoin(Player player) {
        UUID uuid = player.getUniqueId();
        if (playersInLimbo.contains(uuid)) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    sendToLimbo(player);
                }
            });
        }
    }

    public void onQuit(Player player) {
        UUID uuid = player.getUniqueId();
        CinematicSession s = sessions.remove(uuid);
        if (s != null) {
            s.cleanup();
        }
        cancelTimer(uuid);
        removeBar(uuid);
        ArmorStand stand = arwahStands.remove(uuid);
        if (stand != null && stand.isValid()) {
            stand.remove();
        }
    }

    public void abortSession(Player player) {
        sessions.remove(player.getUniqueId());
    }

    public void setPendingDeathLocation(UUID uuid, Location loc) {
        if (loc != null) {
            pendingDeathLocations.put(uuid, loc);
        }
    }

    public Location getPendingDeathLocation(UUID uuid) {
        return pendingDeathLocations.get(uuid);
    }

    public void clearPendingDeath(UUID uuid) {
        pendingDeathLocations.remove(uuid);
    }

    /**
     * Memulai sinematik kematian (FAINT) di Overworld saat player terkena fatal damage.
     */
    public void startFaint(Player player) {
        startFaint(player, player.getLocation());
    }

    /**
     * Memulai sinematik kematian (FAINT) tepat di lokasi kematian asli (bukan di awal spawn).
     */
    public void startFaint(Player player, Location deathLoc) {
        UUID uuid = player.getUniqueId();
        if (!player.isOnline() || isRestricted(player)) return;

        if (deathLoc == null) {
            deathLoc = player.getLocation().clone();
        } else {
            deathLoc = deathLoc.clone();
        }

        if (deathLoc.getY() < -50) {
            int safeY = deathLoc.getWorld() != null ? deathLoc.getWorld().getHighestBlockYAt(deathLoc) : 64;
            deathLoc.setY(Math.max(safeY + 1, 64));
        }

        deathLocations.put(uuid, deathLoc);
        pendingDeathLocations.put(uuid, deathLoc);

        // Jatuhkan item jika opsi drop-inventory diaktifkan
        if (plugin.getConfig().getBoolean("penalties.drop-inventory", true)) {
            World world = deathLoc.getWorld();
            if (world != null) {
                for (ItemStack item : player.getInventory().getContents()) {
                    if (item != null && item.getType() != Material.AIR) {
                        world.dropItemNaturally(deathLoc, item);
                    }
                }
            }
            player.getInventory().clear();
        }

        if (plugin.getConfig().getBoolean("penalties.clear-exp", true)) {
            player.setExp(0);
            player.setLevel(0);
        }

        player.leaveVehicle();
        player.closeInventory();
        heal(player);
        player.setInvulnerable(true);
        player.setGameMode(GameMode.SPECTATOR);

        // Pastikan player di lokasi kematian
        player.teleport(deathLoc);

        // Buat dan jalankan sesi sinematik (kamera orbit, kelopak mata, pusaran putih, dll)
        CinematicSession session = new CinematicSession(plugin, this, player, CinematicSession.Type.FAINT, deathLoc);
        sessions.put(uuid, session);
        session.start();

        // Broadcast pesan kematian
        String broadcast = plugin.getConfig().getString("messages.death-broadcast", "&4☠ &7%player% &cᴛᴇᴡᴀꜱ. &5ᴊɪᴡᴀɴʏᴀ ᴅɪᴛᴀʀɪᴋ ᴋᴇ &dᴋᴇʜᴀᴍᴘᴀᴀɴ&5...")
            .replace("%player%", player.getName());
        Bukkit.broadcastMessage(MessageUtils.colorize(broadcast));
    }

    /**
     * Dipanggil ketika sinematik FAINT (Jiwa Terangkat) selesai (tick 224).
     * Memindahkan player ke Dimensi Kehampaan (Endless Void) asli plugin Apex!
     */
    public void finishFaint(CinematicSession session) {
        Player player = session.getPlayer();
        UUID uuid = player.getUniqueId();

        session.cleanup();
        sessions.remove(uuid);
        pendingDeathLocations.remove(uuid);

        if (!player.isOnline()) return;

        // Kirim pemain ke dunia Kehampaan Apex
        sendToLimbo(player);
    }

    /**
     * Mengirim player ke Dunia Kehampaan (Void Limbo) dengan sistem Apex.
     */
    public void sendToLimbo(Player player) {
        if (limboWorld == null) {
            createLimboWorld();
        }

        UUID uuid = player.getUniqueId();
        playersInLimbo.add(uuid);

        // Tambah data kematian
        int deathCount = plugin.getDataManager().addDeath(uuid);

        // Hitung waktu tunggu di kehampaan (dalam detik)
        int baseDelay = plugin.getConfig().getInt("respawn-delay", 20);
        int extraPerDeath = plugin.getConfig().getInt("penalties.extra-delay-per-death", 5);
        int maxDelay = plugin.getConfig().getInt("penalties.max-delay", 120);
        int totalDelay = Math.min(baseDelay + (deathCount * extraPerDeath), maxDelay);

        // Teleport ke titik melayang di dunia Kehampaan
        cleanupDragon();
        Location limboSpawn = new Location(limboWorld, 0.5, 100, 0.5);
        player.teleport(limboSpawn);

        // Pastikan BossBar Ender Dragon tidak muncul ke player
        try {
            org.bukkit.boss.DragonBattle battle = limboWorld.getEnderDragonBattle();
            if (battle != null && battle.getBossBar() != null) {
                battle.getBossBar().setVisible(false);
                battle.getBossBar().removePlayer(player);
            }
        } catch (Throwable ignored) {}

        // Mode petualang & bisa terbang di void
        player.setGameMode(GameMode.ADVENTURE);
        player.setAllowFlight(true);
        player.setFlying(true);
        player.setInvulnerable(true);
        heal(player);

        // Efek kebutaan sesaat dan lambat
        int blindnessDuration = plugin.getConfig().getInt("limbo-effects.blindness-duration", 40);
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, blindnessDuration, 0, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, totalDelay * 20 + 60, 2, false, false));

        // Kirim pesan selamat datang di kehampaan
        player.sendMessage("");
        player.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.welcome-limbo", "&3✦ &b&lꜱᴇʟᴀᴍᴀᴛ ᴅᴀᴛᴀɴɢ &d&lᴅɪ ᴇɴᴅʟᴇꜱꜱ ᴠᴏɪᴅ &3✦")));
        player.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.death-count", "&7ᴋᴇᴍᴀᴛɪᴀɴ ᴋᴇ-&c%count% &8• &7ᴡᴀᴋᴛᴜ ᴛᴜɴɢɢᴜ &e%time%")
                .replace("%count%", String.valueOf(deathCount))
                .replace("%time%", MessageUtils.formatTime(totalDelay))));
        player.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.whisper-warning", "&8ᴄʜᴀᴛ ᴅɪ ꜱɪɴɪ ʜᴀɴʏᴀ ᴛᴇʀᴅᴇɴɢᴀʀ ᴏʟᴇʜ ꜱᴇꜱᴀᴍᴀ ᴀʀᴡᴀʜ.")));
        player.sendMessage("");

        // Suara ambient goa di kehampaan
        if (plugin.getConfig().getBoolean("limbo-effects.sounds", true)) {
            try {
                player.playSound(player.getLocation(), Sound.AMBIENT_CAVE, 1.0f, 0.5f);
            } catch (Exception ignored) {}
        }

        // Tampilkan BossBar countdown kebangkitan
        removeBar(uuid);
        String barTitle = MessageUtils.colorize(plugin.getConfig().getString("messages.bossbar-title", "&5✦ &d&lᴋᴇʙᴀɴɢᴋɪᴛᴀɴ &5⟨ &e%time% &5⟩")
                .replace("%time%", MessageUtils.formatTime(totalDelay)));
        BossBar bar = Bukkit.createBossBar(barTitle, BarColor.PURPLE, BarStyle.SOLID);
        bar.addPlayer(player);
        bar.setProgress(1.0);
        bossBars.put(uuid, bar);

        // Spawn Arwah nametag di atas kepala player (persis gambar ♡ Arwah %time%)
        try {
            ArmorStand stand = limboWorld.spawn(player.getLocation(), ArmorStand.class, s -> {
                s.setMarker(true);
                s.setVisible(false);
                s.setGravity(false);
                s.setInvulnerable(true);
                s.setSilent(true);
                s.setPersistent(false);
                String tag = plugin.getConfig().getString("messages.arwah-tag", "&d♡ &bᴀʀᴡᴀʜ &e%time%")
                        .replace("%time%", MessageUtils.formatTime(totalDelay));
                s.setCustomName(MessageUtils.colorize(tag));
                s.setCustomNameVisible(true);
            });
            player.addPassenger(stand);
            arwahStands.put(uuid, stand);
        } catch (Throwable ignored) {}

        // Mulai countdown timer per detik
        startCountdown(player, totalDelay);
    }

    /**
     * Countdown timer respawn di Kehampaan per detik.
     */
    private void startCountdown(Player player, int totalSeconds) {
        UUID uuid = player.getUniqueId();
        cancelTimer(uuid);

        BukkitRunnable timer = new BukkitRunnable() {
            int remaining = totalSeconds;

            @Override
            public void run() {
                if (!player.isOnline() || !playersInLimbo.contains(uuid)) {
                    cancel();
                    activeTimers.remove(uuid);
                    removeBar(uuid);
                    return;
                }

                if (remaining <= 0) {
                    // Waktu habis! Jalankan sinematik kebangkitan FaintSystem
                    cancel();
                    activeTimers.remove(uuid);
                    startRevive(player);
                    return;
                }

                // Update BossBar
                BossBar bar = bossBars.get(uuid);
                if (bar != null) {
                    double progress = Math.max(0.0, Math.min(1.0, (double) remaining / (double) totalSeconds));
                    bar.setProgress(progress);
                    String title = MessageUtils.colorize(plugin.getConfig().getString("messages.bossbar-title", "&5✦ &d&lᴋᴇʙᴀɴɢᴋɪᴛᴀɴ &5⟨ &e%time% &5⟩")
                            .replace("%time%", MessageUtils.formatTime(remaining)));
                    bar.setTitle(title);
                }

                // Pastikan BossBar Ender Dragon tidak pernah muncul ke player
                try {
                    org.bukkit.boss.DragonBattle battle = limboWorld.getEnderDragonBattle();
                    if (battle != null && battle.getBossBar() != null) {
                        battle.getBossBar().setVisible(false);
                        battle.getBossBar().removePlayer(player);
                    }
                } catch (Throwable ignored) {}

                // Update Title layar selama 10 detik pertama, lalu hilangkan
                int elapsed = totalSeconds - remaining;
                int titleDuration = plugin.getConfig().getInt("messages.limbo-title-duration", 10);
                if (elapsed < titleDuration) {
                    String limboTitle = plugin.getConfig().getString("messages.limbo-title", "&3✦ &b&lᴋᴇʜᴀᴍᴘᴀᴀɴ &3✦");
                    String limboSubtitle = plugin.getConfig().getString("messages.limbo-subtitle", "&7ᴋᴀᴍᴜ ᴀᴋᴀɴ ᴋᴇᴍʙᴀʟɪ ᴅᴀʟᴀᴍ &e%time%")
                            .replace("%time%", MessageUtils.formatTime(remaining));
                    player.sendTitle(MessageUtils.colorize(limboTitle), MessageUtils.colorize(limboSubtitle), 0, 25, 5);
                } else if (elapsed == titleDuration) {
                    player.sendTitle("", "", 0, 10, 10);
                    player.resetTitle();
                }

                // Update Arwah nametag di atas kepala player
                ArmorStand stand = arwahStands.get(uuid);
                if (stand != null && stand.isValid()) {
                    String tag = plugin.getConfig().getString("messages.arwah-tag", "&d♡ &bᴀʀᴡᴀʜ &e%time%")
                            .replace("%time%", MessageUtils.formatTime(remaining));
                    stand.setCustomName(MessageUtils.colorize(tag));
                }

                // Update Action bar
                String actionBar = plugin.getConfig().getString("messages.limbo-actionbar", "&5✦ &fᴋᴇᴍʙᴀʟɪ ᴅᴀʟᴀᴍ &e%time% &fᴅᴇᴛɪᴋ &5✦")
                        .replace("%time%", String.valueOf(remaining))
                        .replace("%progress%", MessageUtils.formatTime(remaining));
                player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(MessageUtils.colorize(actionBar)));

                // Efek partikel END_ROD di sekitar pemain melayang
                if (plugin.getConfig().getBoolean("limbo-effects.particles", true)) {
                    try {
                        player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1, 0), 8, 1.5, 1.5, 1.5, 0.02);
                    } catch (Exception ignored) {}
                }

                // Suara ambient goa setiap 5 detik
                if (remaining % 5 == 0 && plugin.getConfig().getBoolean("limbo-effects.sounds", true)) {
                    try {
                        player.playSound(player.getLocation(), Sound.AMBIENT_CAVE, 0.6f, 0.4f);
                    } catch (Exception ignored) {}
                }

                // Efek suara noteblock pling saat mendekati 0
                if (remaining <= 5) {
                    try {
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, remaining == 1 ? 2.0f : 1.0f + (5 - remaining) * 0.2f);
                    } catch (Exception ignored) {}
                }

                remaining--;
            }
        };

        timer.runTaskTimer(plugin, 0L, 20L);
        activeTimers.put(uuid, timer);
    }

    public World reviveWorld() {
        String wName = plugin.getConfig().getString("revive.world", "");
        if (wName != null && !wName.isEmpty()) {
            World w = Bukkit.getWorld(wName);
            if (w != null) return w;
        }
        return Bukkit.getWorlds().get(0);
    }

    private boolean isSafeSurface(World world, int x, int y, int z) {
        // Harus di atas level permukaan laut (sea level = 62 atau 63). Tidak boleh di bawah y = 62 (goa dalam / deepslate / lava).
        if (y < 62 || y > world.getMaxHeight() - 15) {
            return false;
        }

        Block ground = world.getBlockAt(x, y, z);
        Material groundMat = ground.getType();
        if (!groundMat.isSolid()) return false;

        // Tolak tanah goa dalam (deepslate, tuff, sculk, dripstone), cairan, lava, magma, kaktus, api
        if (ground.isLiquid() || 
            groundMat == Material.LAVA || 
            groundMat == Material.WATER ||
            groundMat == Material.MAGMA_BLOCK || 
            groundMat == Material.CACTUS || 
            groundMat == Material.FIRE || 
            groundMat == Material.SOUL_FIRE || 
            groundMat == Material.CAMPFIRE || 
            groundMat == Material.SOUL_CAMPFIRE || 
            groundMat == Material.POWDER_SNOW || 
            groundMat == Material.SWEET_BERRY_BUSH ||
            groundMat.name().contains("DEEPSLATE") ||
            groundMat.name().contains("TUFF") ||
            groundMat.name().contains("SCULK") ||
            groundMat.name().contains("DRIPSTONE") ||
            groundMat == Material.BEDROCK ||
            groundMat == Material.NETHERRACK) {
            return false;
        }

        // Ruang kepala 10 blok ke atas harus plong udara (untuk animasi turun dari langit 9 blok)
        for (int dy = 1; dy <= 10; dy++) {
            Block airBlock = world.getBlockAt(x, y + dy, z);
            if (airBlock.getType().isSolid() || airBlock.isLiquid()) {
                return false;
            }
        }

        // Pastikan TIDAK ADA atap goa / ceiling di atasnya sama sekali
        int highestY = world.getHighestBlockYAt(x, z, HeightMap.WORLD_SURFACE);
        if (highestY > y + 2) {
            return false;
        }

        // Cahaya langit harus tinggi (langit terbuka, bukan dalam goa)
        Block feet = world.getBlockAt(x, y + 1, z);
        if (feet.getLightFromSky() < 12) {
            return false;
        }

        return true;
    }

    public void findSpot(World world, int attemptsLeft, Consumer<Location> callback) {
        if (attemptsLeft <= 0) {
            findFallbackSurfaceSpot(world, callback);
            return;
        }

        double minR = plugin.getConfig().getDouble("revive.min-radius", 200.0);
        double maxR = plugin.getConfig().getDouble("revive.max-radius", 3000.0);
        Location spawn = world.getSpawnLocation();

        ThreadLocalRandom rand = ThreadLocalRandom.current();
        double angle = rand.nextDouble(Math.PI * 2.0);
        double dist = rand.nextDouble(minR, maxR);
        int x = (int) (spawn.getX() + Math.cos(angle) * dist);
        int z = (int) (spawn.getZ() + Math.sin(angle) * dist);

        // Cek batasan world border
        if (!world.getWorldBorder().isInside(new Location(world, x, 64, z))) {
            findSpot(world, attemptsLeft - 1, callback);
            return;
        }

        try {
            java.lang.reflect.Method asyncMethod = world.getClass().getMethod("getChunkAtAsync", int.class, int.class);
            Object futureObj = asyncMethod.invoke(world, x >> 4, z >> 4);
            if (futureObj instanceof java.util.concurrent.CompletableFuture) {
                ((java.util.concurrent.CompletableFuture<?>) futureObj).thenAccept(chunk -> {
                    Bukkit.getScheduler().runTask(plugin, () -> processSpot(world, x, z, attemptsLeft, callback));
                });
                return;
            }
        } catch (Throwable ignored) {}

        Bukkit.getScheduler().runTask(plugin, () -> {
            try {
                world.getChunkAt(x >> 4, z >> 4);
            } catch (Throwable ignored) {}
            processSpot(world, x, z, attemptsLeft, callback);
        });
    }

    private void processSpot(World world, int x, int z, int attemptsLeft, Consumer<Location> callback) {
        int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        // Turunkan jika berada di atas rumput tinggi atau bunga non-solid
        while (y > 60 && !world.getBlockAt(x, y, z).getType().isSolid()) {
            y--;
        }

        if (isSafeSurface(world, x, y, z)) {
            float yaw = ThreadLocalRandom.current().nextFloat() * 360.0f;
            Location spot = new Location(world, x + 0.5, y + 1.0, z + 0.5, yaw, 0.0f);
            callback.accept(spot);
            return;
        }

        // Coba lagi sampai attemptsLeft habis
        if (attemptsLeft > 0) {
            findSpot(world, attemptsLeft - 1, callback);
        } else {
            findFallbackSurfaceSpot(world, callback);
        }
    }

    private void findFallbackSurfaceSpot(World world, Consumer<Location> callback) {
        Location spawn = world.getSpawnLocation();
        int sx = spawn.getBlockX();
        int sz = spawn.getBlockZ();

        for (int r = 0; r <= 100; r += 10) {
            for (int dx = -r; dx <= r; dx += 10) {
                for (int dz = -r; dz <= r; dz += 10) {
                    int x = sx + dx;
                    int z = sz + dz;
                    int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                    while (y > 60 && !world.getBlockAt(x, y, z).getType().isSolid()) {
                        y--;
                    }
                    if (isSafeSurface(world, x, y, z)) {
                        callback.accept(new Location(world, x + 0.5, y + 1.0, z + 0.5, 0.0f, 0.0f));
                        return;
                    }
                }
            }
        }

        // Fallback terakhir: spawn y tertinggi di atas 64
        int y = Math.max(64, world.getHighestBlockYAt(sx, sz, HeightMap.WORLD_SURFACE));
        callback.accept(new Location(world, sx + 0.5, y + 1.0, sz + 0.5, 0.0f, 0.0f));
    }

    /**
     * Memulai proses kebangkitan sinematik persis FaintSystem:
     * - Random RTP (200 - 3000 blok) mencari daratan yang aman
     * - Tubuh turun perlahan dari langit (9 blok di udara)
     * - Partikel glitter berkilauan (END_ROD + FIREWORK) memutari tubuh
     * - Kamera berputar halus mengitari tubuh yang turun
     * - Kelopak mata hitam berkedip (smoothstep BlockDisplay REVIVE_LIDS)
     * - Suara beacon, amethyst chime yang naik nadanya, dan letupan totem saat mendarat di tanah
     */
    public void startRevive(Player player) {
        UUID uuid = player.getUniqueId();
        if (!player.isOnline()) return;

        // Bersihkan dari Kehampaan
        playersInLimbo.remove(uuid);
        cancelTimer(uuid);
        removeBar(uuid);
        ArmorStand arwah = arwahStands.remove(uuid);
        if (arwah != null && arwah.isValid()) {
            arwah.remove();
        }

        // Hapus efek potion
        player.removePotionEffect(PotionEffectType.BLINDNESS);
        player.removePotionEffect(PotionEffectType.SLOW);

        // Jika custom-spawn diaktifkan, gunakan custom spawn
        if (plugin.getConfig().getBoolean("use-custom-spawn", false)) {
            String worldName = plugin.getConfig().getString("custom-spawn.world", "world");
            World w = Bukkit.getWorld(worldName);
            Location respawnLoc = (w != null) ? new Location(w,
                    plugin.getConfig().getDouble("custom-spawn.x", 0),
                    plugin.getConfig().getDouble("custom-spawn.y", 64),
                    plugin.getConfig().getDouble("custom-spawn.z", 0),
                    (float) plugin.getConfig().getDouble("custom-spawn.yaw", 0),
                    (float) plugin.getConfig().getDouble("custom-spawn.pitch", 0))
                    : Bukkit.getWorlds().get(0).getSpawnLocation();

            launchReviveSession(player, respawnLoc);
            return;
        }

        // Cari lokasi RTP acak persis FaintSystem
        findSpot(reviveWorld(), 15, spot -> {
            if (!player.isOnline()) return;
            launchReviveSession(player, spot);
        });
    }

    private void launchReviveSession(Player player, Location spot) {
        UUID uuid = player.getUniqueId();
        // Pastikan player dalam mode SPECTATOR
        player.setGameMode(GameMode.SPECTATOR);
        player.setAllowFlight(true);
        player.setFlying(true);
        heal(player);

        // Teleport langsung ke posisi udara (9 blok di atas tanah) sejajar kamera
        Location airSpot = spot.clone().add(0, 9.0, 0);
        player.teleport(airSpot);

        // Jalankan Sinematik Kebangkitan FaintSystem
        CinematicSession session = new CinematicSession(plugin, this, player, CinematicSession.Type.REVIVE, spot);
        sessions.put(uuid, session);
        session.start();
    }

    /**
     * Dipanggil saat sinematik kebangkitan FaintSystem selesai (tick 170).
     */
    public void finishRevive(CinematicSession session) {
        Player player = session.getPlayer();
        UUID uuid = player.getUniqueId();

        Location groundLoc = session.getBase().clone();
        groundLoc.setYaw(session.getReviveYaw());
        groundLoc.setPitch(0.0f);

        // Hapus dari daftar pembatasan sebelum mengubah status player
        sessions.remove(uuid);
        playersInLimbo.remove(uuid);
        session.cleanup();

        if (!player.isOnline()) return;

        player.teleport(groundLoc);
        player.setGameMode(GameMode.SURVIVAL);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.setInvulnerable(false);
        heal(player);
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 30, 0, false, false, false));
        try {
            groundLoc.getWorld().playSound(groundLoc, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        } catch (Throwable ignored) {}

        // Pesan chat kebangkitan
        player.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.respawn-message", "&a✦ &2&lᴋᴀᴍᴜ ᴛᴇʟᴀʜ ᴋᴇᴍʙᴀʟɪ &fᴅᴀʀɪ &d&lᴋᴇʜᴀᴍᴘᴀᴀɴ&a! ✦")));
    }

    public void respawnFromLimbo(Player player) {
        startRevive(player);
    }

    /**
     * Memaksa player bangkit seketika (admin /setlife atau /apex return).
     */
    public void setLife(CommandSender sender, String targetName) {
        if (!sender.isOp()) {
            sender.sendMessage(MessageUtils.colorize("&c&l✕ &cʜᴀɴʏᴀ ᴏᴘ ʏᴀɴɢ ʙɪꜱᴀ ᴍᴇɴɢɢᴜɴᴀᴋᴀɴ /setlife!"));
            return;
        }

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            sender.sendMessage(MessageUtils.colorize("&cᴘʟᴀʏᴇʀ &e" + targetName + " &cᴛɪᴅᴀᴋ ᴅɪᴛᴇᴍᴜᴋᴀɴ!"));
            return;
        }

        UUID uuid = target.getUniqueId();
        if (!isRestricted(target)) {
            sender.sendMessage(MessageUtils.colorize("&cᴘʟᴀʏᴇʀ &e" + target.getName() + " &cꜱᴇᴅᴀɴɢ ᴛɪᴅᴀᴋ ᴅᴀʟᴀᴍ ᴋᴇᴀᴅᴀᴀɴ ᴍᴀᴛɪ!"));
            return;
        }

        // Jika sedang dalam sinematik faint, hentikan sinematik
        CinematicSession session = sessions.remove(uuid);
        if (session != null) {
            session.cleanup();
        }

        startRevive(target);
        sender.sendMessage(MessageUtils.colorize("&a&l✦ &fᴘʟᴀʏᴇʀ &e" + target.getName() + " &fʙᴇʀʜᴀꜱɪʟ ᴅɪʜɪᴅᴜᴘᴋᴀɴ ᴅᴇɴɢᴀɴ ꜱɪɴᴇᴍᴀᴛɪᴋ ᴋᴇʙᴀɴɢᴋɪᴛᴀɴ!"));
    }

    private void cancelTimer(UUID uuid) {
        BukkitRunnable timer = activeTimers.remove(uuid);
        if (timer != null) {
            try {
                timer.cancel();
            } catch (Exception ignored) {}
        }
    }

    private void removeBar(UUID uuid) {
        BossBar bar = bossBars.remove(uuid);
        if (bar != null) {
            bar.removeAll();
        }
    }

    public static void heal(Player p) {
        try {
            p.setHealth(p.getMaxHealth());
        } catch (Throwable t) {
            p.setHealth(20.0);
        }
        p.setFoodLevel(20);
        p.setSaturation(20.0f);
        p.setFireTicks(0);
        for (PotionEffect effect : p.getActivePotionEffects()) {
            p.removePotionEffect(effect.getType());
        }
    }

    public static double ease(double x) {
        return (x <= 0.0) ? 0.0 : ((x >= 1.0) ? 1.0 : (x * x * (3.0 - 2.0 * x)));
    }

    public static float interp(float[][] table, int tick) {
        if (tick <= (int) table[0][0]) return table[0][1];
        if (tick >= (int) table[table.length - 1][0]) return table[table.length - 1][1];

        for (int i = 0; i < table.length - 1; i++) {
            float t0 = table[i][0];
            float v0 = table[i][1];
            float t1 = table[i + 1][0];
            float v1 = table[i + 1][1];

            if (tick >= (int) t0 && tick <= (int) t1) {
                float progress = (tick - t0) / (t1 - t0);
                return (float) (v0 + (v1 - v0) * ease(progress));
            }
        }
        return table[0][1];
    }

    public void shutdown() {
        for (CinematicSession session : sessions.values()) {
            session.cleanup();
        }
        sessions.clear();

        for (BukkitRunnable timer : activeTimers.values()) {
            try {
                timer.cancel();
            } catch (Exception ignored) {}
        }
        activeTimers.clear();

        for (BossBar bar : bossBars.values()) {
            bar.removeAll();
        }
        bossBars.clear();

        for (ArmorStand stand : arwahStands.values()) {
            if (stand != null && stand.isValid()) {
                stand.remove();
            }
        }
        arwahStands.clear();

        // Respawn semua player di kehampaan sebelum plugin mati
        for (UUID uuid : new HashSet<>(playersInLimbo)) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                respawnFromLimbo(p);
            }
        }
        playersInLimbo.clear();
        deathLocations.clear();
    }
}
