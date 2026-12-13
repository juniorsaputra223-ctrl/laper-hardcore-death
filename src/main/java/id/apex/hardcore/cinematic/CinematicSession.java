package id.apex.hardcore.cinematic;

import id.apex.hardcore.ApexHardcore;
import id.apex.hardcore.managers.LimboManager;
import id.apex.hardcore.utils.MessageUtils;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.lang.reflect.Method;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Sesi Sinematik Kematian (FAINT) dan Kebangkitan (REVIVE) persis seperti FaintSystem:
 * - Kamera halus ArmorStand yang mengitari tubuh (orbit raytraced tanpa tembus dinding)
 * - Efek kedipan kelopak mata hitam (BlockDisplay top & bottom) dengan interpolasi smoothstep
 * - Karakter tubuh rebahan (Mannequin 1.21 profile / ArmorStand fallback)
 * - Partikel Jiwa Terangkat (Lingkaran partikel cyan tanah, pusaran putih naik, dan hologram tanah)
 * - Partikel sihir emas dan kilau putih saat jiwa bergerak
 * - Pemain masuk mode SPECTATOR ke kamera (TIDAK ADA GUI vanilla "Leave Bed")
 */
public class CinematicSession {

    public enum Type {
        FAINT,
        REVIVE
    }

    private final ApexHardcore plugin;
    private final LimboManager manager;
    private final Player player;
    private final Type type;
    private final Location base;
    private final World world;

    private Entity body;
    private ArmorStand cam;
    private BlockDisplay top;
    private BlockDisplay bottom;

    private BukkitTask task;
    private int tick = 0;
    private float startPitch;
    private double startAng;
    private float startYaw;
    private float lastBodyYaw;

    public CinematicSession(ApexHardcore plugin, LimboManager manager, Player player, Type type, Location base) {
        this.plugin = plugin;
        this.manager = manager;
        this.player = player;
        this.type = type;
        this.base = base.clone();
        this.world = base.getWorld();
    }

    public Player getPlayer() {
        return player;
    }

    public Type getType() {
        return type;
    }

    public float getReviveYaw() {
        return lastBodyYaw;
    }

    public Location getBase() {
        return base;
    }

    public ArmorStand getCam() {
        return cam;
    }

    public void start() {
        Location spawnLoc = base.clone();
        Location camStartLoc;

        if (type == Type.FAINT) {
            startPitch = player.getLocation().getPitch();
            startYaw = base.getYaw();
            camStartLoc = base.clone().add(0, 1.62, 0);
            spawnLoc.add(0, -0.6, 0); // Posisikan tubuh mayat tidur pas di atas permukaan tanah
        } else {
            startYaw = ThreadLocalRandom.current().nextFloat() * 360.0f;
            startAng = ThreadLocalRandom.current().nextDouble(Math.PI * 2.0);
            spawnLoc.add(0, 9.0, 0);
            spawnLoc.setYaw(startYaw);
            camStartLoc = spawnLoc.clone().add(4.5, 1.2, 0);
        }

        lastBodyYaw = startYaw;

        // 1. Spawn Body (Mannequin Paper 1.21 profile atau Fallback)
        body = spawnBody(spawnLoc);
        if (type == Type.REVIVE) {
            // Karakter tetap tegak selama animasi kebangkitan.
            setBodyPose(body, Pose.STANDING);
        }

        // 2. Spawn Camera (Invisible ArmorStand Marker)
        cam = world.spawn(camStartLoc, ArmorStand.class, stand -> {
            stand.setMarker(true);
            stand.setVisible(false);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setSilent(true);
            stand.setPersistent(false);
        });

        // 3. Spawn Eyelids (Black Concrete BlockDisplay)
        top = spawnLid(camStartLoc);
        bottom = spawnLid(camStartLoc);

        cam.addPassenger(top);
        cam.addPassenger(bottom);

        // Tampilkan eyelids hanya kepada player
        player.showEntity(plugin, top);
        player.showEntity(plugin, bottom);

        // Posisi awal kelopak mata
        setLid(type == Type.FAINT ? 1.0f : 0.0f);

        if (type == Type.FAINT) {
            // Sembunyikan body dari player di detik-detik awal sampai kamera menjauh
            player.hideEntity(plugin, body);

            // Title Kematian persis gambar (KAMU MATI - Jiwamu ditarik ke kehampaan)
            String deathTitle = plugin.getConfig().getString("messages.death-title", "&4&l☠ &c&lᴋᴀᴍᴜ ᴍᴀᴛɪ &4&l☠");
            String deathSubtitle = plugin.getConfig().getString("messages.death-subtitle", "&d⟡ &7ᴊɪᴡᴀᴍᴜ ᴅɪᴛᴀʀɪᴋ ᴋᴇ &5ᴋᴇʜᴀᴍᴘᴀᴀɴ&7... &d⟡");

            player.sendTitle(MessageUtils.colorize(deathTitle), MessageUtils.colorize(deathSubtitle), 10, 80, 20);
            world.playSound(base, Sound.ENTITY_PLAYER_HURT, 1.0f, 0.8f);
        }

        playCinematicAudio();

        // Jalankan loop sinematik setiap 1 tick
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::run, 1L, 1L);
    }

    private void playCinematicAudio() {
        if (!plugin.getConfig().getBoolean("cinematic-audio.enabled", true)) return;
        String sound = plugin.getConfig().getString("cinematic-audio.sound", "apexhardcore:death_theme");
        if (sound == null || sound.trim().isEmpty()) return;
        float volume = (float) plugin.getConfig().getDouble("cinematic-audio.volume", 1.0);
        player.playSound(base, sound, volume, 1.0f);
    }

    private Entity spawnBody(Location loc) {
        // Coba spawn Mannequin (fitur resmi Paper 1.21+ yang dipakai FaintSystem)
        try {
            Class<?> mannequinClass = Class.forName("org.bukkit.entity.Mannequin");
            Entity entity = world.spawn(loc, (Class<? extends Entity>) mannequinClass, e -> {
                try {
                    Method getProfileMethod = player.getClass().getMethod("getPlayerProfile");
                    Object profile = getProfileMethod.invoke(player);
                    Class<?> resProfileClass = Class.forName("io.papermc.paper.datacomponent.item.ResolvableProfile");
                    Method resMethod = resProfileClass.getMethod("resolvableProfile", profile.getClass().getInterfaces()[0]);
                    Object resProfile = resMethod.invoke(null, profile);
                    Method setProfileMethod = e.getClass().getMethod("setProfile", resProfileClass);
                    setProfileMethod.invoke(e, resProfile);
                } catch (Throwable ignored) {}

                try {
                    e.getClass().getMethod("setCustomNameVisible", boolean.class).invoke(e, false);
                    e.getClass().getMethod("setImmovable", boolean.class).invoke(e, true);
                    e.getClass().getMethod("setInvulnerable", boolean.class).invoke(e, true);
                    e.getClass().getMethod("setSilent", boolean.class).invoke(e, true);
                    e.getClass().getMethod("setGravity", boolean.class).invoke(e, false);
                    e.getClass().getMethod("setPersistent", boolean.class).invoke(e, false);
                    e.getClass().getMethod("setPose", Pose.class, boolean.class).invoke(e, Pose.SLEEPING, true);
                } catch (Throwable ignored) {}
            });
            setBodyPose(entity, Pose.SLEEPING);
            return entity;
        } catch (Throwable fallback) {
            // ArmorStand mayat tidur (sleeping pose)
            return world.spawn(loc, ArmorStand.class, stand -> {
                stand.setVisible(true);
                stand.setArms(true);
                stand.setBasePlate(false);
                stand.setGravity(false);
                stand.setMarker(true);
                stand.setInvulnerable(true);
                stand.setSilent(true);
                stand.setPersistent(false);

                // Pose Mayat Tidur Terbaring (EulerAngle pitch 270 derajat / horizontal di tanah)
                stand.setHeadPose(new EulerAngle(Math.toRadians(276), 0, 0));
                stand.setBodyPose(new EulerAngle(Math.toRadians(271), 0, 0));
                stand.setLeftArmPose(new EulerAngle(Math.toRadians(272), 0, 0));
                stand.setRightArmPose(new EulerAngle(Math.toRadians(272), 0, 0));
                stand.setLeftLegPose(new EulerAngle(Math.toRadians(270), 0, 0));
                stand.setRightLegPose(new EulerAngle(Math.toRadians(270), 0, 0));

                ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta sm = (SkullMeta) skull.getItemMeta();
                if (sm != null) {
                    sm.setOwningPlayer(player);
                    skull.setItemMeta(sm);
                }
                stand.getEquipment().setHelmet(skull);

                // Pasang armor pemain
                if (player.getEquipment() != null) {
                    ItemStack chest = player.getEquipment().getChestplate();
                    stand.getEquipment().setChestplate(chest != null && chest.getType() != Material.AIR ? chest.clone() : new ItemStack(Material.LEATHER_CHESTPLATE));
                    ItemStack leg = player.getEquipment().getLeggings();
                    stand.getEquipment().setLeggings(leg != null && leg.getType() != Material.AIR ? leg.clone() : new ItemStack(Material.LEATHER_LEGGINGS));
                    ItemStack boot = player.getEquipment().getBoots();
                    stand.getEquipment().setBoots(boot != null && boot.getType() != Material.AIR ? boot.clone() : new ItemStack(Material.LEATHER_BOOTS));
                }
            });
        }
    }

    private void setBodyPose(Entity targetBody, Pose pose) {
        if (targetBody == null) return;
        if (targetBody instanceof ArmorStand) {
            ArmorStand stand = (ArmorStand) targetBody;
            if (pose == Pose.SLEEPING || pose == Pose.SWIMMING || pose == Pose.FALL_FLYING) {
                // Rotasi pose tidur terlentang horizontal
                stand.setHeadPose(new EulerAngle(Math.toRadians(276), 0, 0));
                stand.setBodyPose(new EulerAngle(Math.toRadians(271), 0, 0));
                stand.setLeftArmPose(new EulerAngle(Math.toRadians(272), 0, 0));
                stand.setRightArmPose(new EulerAngle(Math.toRadians(272), 0, 0));
                stand.setLeftLegPose(new EulerAngle(Math.toRadians(270), 0, 0));
                stand.setRightLegPose(new EulerAngle(Math.toRadians(270), 0, 0));
            } else if (pose == Pose.STANDING) {
                stand.setHeadPose(new EulerAngle(0, 0, 0));
                stand.setBodyPose(new EulerAngle(0, 0, 0));
                stand.setLeftArmPose(new EulerAngle(0, 0, 0));
                stand.setRightArmPose(new EulerAngle(0, 0, 0));
                stand.setLeftLegPose(new EulerAngle(0, 0, 0));
                stand.setRightLegPose(new EulerAngle(0, 0, 0));
            }
            return;
        }
        try {
            targetBody.getClass().getMethod("setPose", Pose.class, boolean.class).invoke(targetBody, pose, true);
            return;
        } catch (Throwable ignored) {}
        try {
            targetBody.getClass().getMethod("setPose", Pose.class).invoke(targetBody, pose);
        } catch (Throwable ignored) {}
    }

    private BlockDisplay spawnLid(Location loc) {
        return world.spawn(loc, BlockDisplay.class, display -> {
            display.setBlock(Material.BLACK_CONCRETE.createBlockData());
            display.setBillboard(Display.Billboard.CENTER);
            display.setBrightness(new Display.Brightness(15, 15));
            display.setInterpolationDuration(2);
            display.setInterpolationDelay(0);
            display.setPersistent(false);
            try {
                display.getClass().getMethod("setVisibleByDefault", boolean.class).invoke(display, false);
            } catch (Throwable ignored) {}
        });
    }

    public void setLid(float openness) {
        float offset = 0.95f * openness;
        top.setTransformation(new Transformation(
                new Vector3f(-3.0f, offset - 0.02f, -0.5f),
                new AxisAngle4f(),
                new Vector3f(6.0f, 1.2f, 0.02f),
                new AxisAngle4f()
        ));
        bottom.setTransformation(new Transformation(
                new Vector3f(-3.0f, -offset - 1.18f, -0.5f),
                new AxisAngle4f(),
                new Vector3f(6.0f, 1.2f, 0.02f),
                new AxisAngle4f()
        ));
    }

    public void moveCam(Location loc) {
        Location dest = loc.clone();
        dest.setY(dest.getY() - cam.getEyeHeight());
        try {
            Class<?> flagClass = Class.forName("io.papermc.paper.entity.TeleportFlag$EntityState");
            Object flag = Enum.valueOf((Class<Enum>) flagClass, "RETAIN_PASSENGERS");
            Object flagArray = java.lang.reflect.Array.newInstance(Class.forName("io.papermc.paper.entity.TeleportFlag"), 1);
            java.lang.reflect.Array.set(flagArray, 0, flag);
            cam.getClass().getMethod("teleport", Location.class, flagArray.getClass()).invoke(cam, dest, flagArray);
        } catch (Throwable t) {
            cam.teleport(dest);
        }

        if (player.isOnline() && player.getGameMode() == GameMode.SPECTATOR) {
            player.teleport(dest);
        }
    }

    public void orbit(Location center, double angle, double dist, double height) {
        Vector dir = new Vector(Math.cos(angle), 0, Math.sin(angle));
        Location camBase = center.clone().add(0, height, 0);

        RayTraceResult hit = world.rayTraceBlocks(camBase, dir, dist, FluidCollisionMode.NEVER, true);
        double actualDist = dist;
        if (hit != null && hit.getHitPosition() != null) {
            actualDist = Math.max(1.2, hit.getHitPosition().distance(camBase.toVector()) - 0.3);
        }

        Location camLoc = camBase.clone().add(dir.clone().multiply(actualDist));
        Vector toCenter = center.toVector().subtract(camLoc.toVector());
        if (toCenter.lengthSquared() > 0.001) {
            camLoc.setDirection(toCenter);
        }
        moveCam(camLoc);
    }

    private static final Particle FIREWORK_PARTICLE;
    static {
        Particle p;
        try {
            p = Particle.valueOf("FIREWORKS_SPARK");
        } catch (Throwable t) {
            try {
                p = Particle.valueOf("FIREWORK");
            } catch (Throwable t2) {
                p = Particle.END_ROD;
            }
        }
        FIREWORK_PARTICLE = p;
    }

    private void spawnFx(Particle particle, double x, double y, double z, int count, double ox, double oy, double oz, double speed) {
        try {
            world.spawnParticle(particle, x, y, z, count, ox, oy, oz, speed);
        } catch (Throwable ignored) {}
        if (player.isOnline()) {
            try {
                player.spawnParticle(particle, x, y, z, count, ox, oy, oz, speed);
            } catch (Throwable ignored) {}
        }
    }

    private void spawnFx(Particle particle, Location loc, int count, double ox, double oy, double oz, double speed) {
        try {
            world.spawnParticle(particle, loc, count, ox, oy, oz, speed);
        } catch (Throwable ignored) {}
        if (player.isOnline()) {
            try {
                player.spawnParticle(particle, loc, count, ox, oy, oz, speed);
            } catch (Throwable ignored) {}
        }
    }

    private void spawnGoldDust(Location loc, int count, double ox, double oy, double oz, double speed, float size) {
        Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(255, 218, 112), size);
        try {
            world.spawnParticle(Particle.REDSTONE, loc, count, ox, oy, oz, speed, gold);
        } catch (Throwable ignored) {}
        if (player.isOnline()) {
            try {
                player.spawnParticle(Particle.REDSTONE, loc, count, ox, oy, oz, speed, gold);
            } catch (Throwable ignored) {}
        }
    }

    public void glitter(Location center, int t, double r, double h) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        // 3 Helical Streams
        for (int i = 0; i < 3; i++) {
            double angle = t * 0.22 + (i * Math.PI * 2.0 / 3.0);
            double yOff = ((t * 0.04 + (i / 3.0)) % 1.0) * h - (h * 0.35);
            double px = center.getX() + Math.cos(angle) * r;
            double py = center.getY() + yOff;
            double pz = center.getZ() + Math.sin(angle) * r;
            spawnFx(Particle.END_ROD, px, py, pz, 2, 0.02, 0.02, 0.02, 0.01);
            spawnFx(Particle.SCULK_SOUL, px, py, pz, 1, 0.01, 0.01, 0.01, 0.01);
        }

        // Percikan Kembang Api & Totem Emas
        if (t % 3 == 0) {
            spawnFx(FIREWORK_PARTICLE,
                    center.getX() + rng.nextDouble(-0.7, 0.7),
                    center.getY() + rng.nextDouble(-0.6, h * 0.6),
                    center.getZ() + rng.nextDouble(-0.7, 0.7),
                    2, 0.1, 0.1, 0.1, 0.02);
            spawnFx(Particle.SCULK_SOUL,
                    center.getX() + rng.nextDouble(-0.6, 0.6),
                    center.getY() + rng.nextDouble(-0.5, h * 0.5),
                    center.getZ() + rng.nextDouble(-0.6, 0.6),
                    2, 0.05, 0.05, 0.05, 0.02);
        }
    }

    private void run() {
        if (!player.isOnline()) {
            manager.abortSession(player);
            cleanup();
            return;
        }

        // Pastikan player dalam mode spectator untuk kamera sinematik
        if (player.getGameMode() != GameMode.SPECTATOR) {
            player.setGameMode(GameMode.SPECTATOR);
        }

        // Kunci pandangan spectator ke kamera ArmorStand tanpa crash
        if (cam != null && cam.isValid()) {
            try {
                if (tick == 2 || (tick > 2 && (player.getSpectatorTarget() == null || !cam.equals(player.getSpectatorTarget())))) {
                    player.setSpectatorTarget(cam);
                }
            } catch (Throwable ignored) {}
        }

        try {
            if (type == Type.FAINT) {
                tickFaint();
            } else {
                tickRevive();
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("Error in cinematic tick " + tick + ": " + t.getMessage());
        }

        tick++;
    }

    private void tickFaint() {
        // Interpolasi kelopak mata (kedipan mata dari FaintSystem)
        setLid(LimboManager.interp(LimboManager.FAINT_LIDS, tick));

        if (tick < 100) {
            double d = LimboManager.ease(tick / 24.0);
            double camY = base.getY() + 1.62 + (-1.34 * d);
            float pitch = (float) (startPitch + (-72.0f - startPitch) * d);

            Location camLoc = new Location(world, base.getX(), camY, base.getZ(), base.getYaw(), pitch);
            moveCam(camLoc);

            if (tick == 8) {
                setBodyPose(body, manager.faintPose());
            }

            // Suara detak jantung yang melambat saat terbaring
            if (tick == 10 || tick == 35 || tick == 60 || tick == 85) {
                float hPitch = Math.max(0.45f, 0.8f - (tick * 0.004f));
                world.playSound(base, Sound.ENTITY_WARDEN_HEARTBEAT, 1.2f, hPitch);
            }

            // Kilau jiwa cyan dan putih di atas tubuh terkapar
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            if (tick % 2 == 0) {
                spawnFx(Particle.SCULK_SOUL,
                        base.getX() + rng.nextDouble(-0.6, 0.6), base.getY() + 0.15 + rng.nextDouble(0, 0.3),
                        base.getZ() + rng.nextDouble(-0.6, 0.6), 2, 0.02, 0.02, 0.02, 0.01);
                spawnFx(Particle.END_ROD,
                        base.getX() + rng.nextDouble(-0.4, 0.4), base.getY() + 0.2,
                        base.getZ() + rng.nextDouble(-0.4, 0.4), 1, 0, 0.03, 0, 0.01);
            }
            // Lingkaran mulai terbentuk perlahan sebelum jiwa terangkat
            if (tick > 70) {
                double ringAlpha = (tick - 70) / 30.0;
                int ringPoints = (int)(ringAlpha * 10);
                for (int i = 0; i < ringPoints; i++) {
                    double ang = (i * Math.PI * 2.0 / Math.max(1, ringPoints)) + (tick * 0.04);
                    double radius = 1.4 + ringAlpha * 0.6;
                    double rx = base.getX() + Math.cos(ang) * radius;
                    double rz = base.getZ() + Math.sin(ang) * radius;
                    spawnFx(Particle.SCULK_SOUL, rx, base.getY() + 0.08, rz, 1, 0.01, 0.01, 0.01, 0.003);
                }
            }
            return;
        }

        // Tepat di Tick 100: Jiwa Mulai Terangkat
        if (tick == 100) {
            player.showEntity(plugin, body);
            startAng = ThreadLocalRandom.current().nextDouble(Math.PI * 2.0);
            world.playSound(base, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.4f);
            world.playSound(base, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.0f, 0.8f);
            spawnFx(Particle.FLASH, base.clone().add(0, 0.5, 0), 2, 0, 0, 0, 0);
            spawnFx(Particle.SONIC_BOOM, base.clone().add(0, 0.3, 0), 1, 0, 0, 0, 0);
            // Shockwave ledakan awal di tanah
            for (int i = 0; i < 20; i++) {
                double ang = i * Math.PI * 2.0 / 20.0;
                double vx = Math.cos(ang) * 0.4;
                double vz = Math.sin(ang) * 0.4;
                spawnFx(Particle.END_ROD, base.getX(), base.getY() + 0.3, base.getZ(), 0, vx, 0.12, vz, 0.8);
            }
            spawnFx(Particle.END_ROD, base.clone().add(0, 0.5, 0), 25, 0.6, 0.4, 0.6, 0.08);
        }

        if (tick == 120 || tick == 150 || tick == 180) {
            world.playSound(base, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.3f, 1.0f + ((tick - 100) / 120.0f));
        }

        double progress = (tick - 100) / 124.0;
        double startY = (body instanceof ArmorStand) ? base.getY() - 0.6 : base.getY();
        double bodyY = startY + 4.5 * LimboManager.ease(progress);
        lastBodyYaw = (float) (startYaw + progress * 200.0);

        Location bodyLoc = new Location(world, base.getX(), bodyY, base.getZ(), lastBodyYaw, 0.0f);
        body.teleport(bodyLoc);
        setBodyPose(body, Pose.SLEEPING);

        Location center = bodyLoc.clone().add(0, 0.5, 0);

        // Partikel dengan variasi warna dan kecepatan mengikuti tubuh ke atas.
        emitRisingSoulTrail(center, tick);

        // 1. Cincin cyan di tanah - 2 ring berputar berlawanan
        for (int i = 0; i < 20; i++) {
            double ang = (i * Math.PI * 2.0 / 20.0) + (tick * 0.07);
            double radius = 2.0;
            double rx = base.getX() + Math.cos(ang) * radius;
            double rz = base.getZ() + Math.sin(ang) * radius;
            spawnFx(Particle.SCULK_SOUL, rx, base.getY() + 0.08, rz, 1, 0.01, 0.02, 0.01, 0.005);
            if (i % 3 == 0) {
                spawnFx(Particle.END_ROD, rx, base.getY() + 0.1, rz, 1, 0.01, 0.015, 0.01, 0.003);
            }
        }
        // Ring dalam berputar berlawanan
        for (int i = 0; i < 10; i++) {
            double ang = (i * Math.PI * 2.0 / 10.0) - (tick * 0.09);
            double radius = 1.1;
            double rx = base.getX() + Math.cos(ang) * radius;
            double rz = base.getZ() + Math.sin(ang) * radius;
            spawnFx(Particle.END_ROD, rx, base.getY() + 0.12, rz, 1, 0, 0.01, 0, 0);
            if (i % 3 == 0) {
                spawnGoldDust(new Location(world, rx, base.getY() + 0.14, rz), 1, 0.02, 0.02, 0.02, 0.008, 0.75f);
            }
        }

        // 2. Tornado Vortex - spiral dari tanah ke tubuh
        double vortexHeight = bodyY - base.getY() + 1.0;
        for (int layer = 0; layer < 6; layer++) {
            double layerProgress = layer / 6.0;
            double py = base.getY() + 0.2 + layerProgress * vortexHeight;
            double vortexRadius = 1.4 * (1.0 - layerProgress * 0.5);
            double spiralAng = tick * 0.15 + layerProgress * Math.PI * 3.0;

            for (int arm = 0; arm < 2; arm++) {
                double armAng = spiralAng + (arm * Math.PI);
                double px = base.getX() + Math.cos(armAng) * vortexRadius;
                double pz = base.getZ() + Math.sin(armAng) * vortexRadius;
                spawnFx(Particle.END_ROD, px, py, pz, 1, 0.03, 0.06, 0.03, 0.015);
                if (layer % 2 == 0) {
                    spawnFx(Particle.SCULK_SOUL, px, py, pz, 1, 0.02, 0.04, 0.02, 0.01);
                }
            }
        }

        // Pilar cahaya pusat dari tanah ke tubuh
        for (double py = base.getY() + 0.2; py < bodyY; py += 0.6) {
            spawnFx(Particle.END_ROD, base.getX(), py, base.getZ(), 1, 0.05, 0.05, 0.05, 0.005);
        }

        // 3. Efek Heliks Glitter di Sekeliling Tubuh yang Terangkat
        glitter(center, tick, 0.9, 2.2);

        // 4. Sayap Jiwa Astral di Punggung Arwah
        if (tick % 2 == 0) {
            double wingAng = lastBodyYaw * Math.PI / 180.0 + Math.PI;
            double backX = base.getX() - Math.sin(wingAng) * 0.25;
            double backZ = base.getZ() + Math.cos(wingAng) * 0.25;
            spawnFx(Particle.SCULK_SOUL, backX, bodyY + 1.0, backZ, 3, 0.3, 0.2, 0.3, 0.01);
            spawnFx(Particle.END_ROD, backX, bodyY + 1.0, backZ, 2, 0.2, 0.2, 0.2, 0.01);
        }

        // 5. Transisi Menembus Kehampaan (Tick 205 - 224)
        if (tick == 205) {
            world.playSound(base, Sound.BLOCK_PORTAL_TRAVEL, 1.2f, 1.3f);
        }
        if (tick >= 205) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            spawnFx(Particle.REVERSE_PORTAL,
                    base.getX() + rng.nextDouble(-1.0, 1.0),
                    bodyY + rng.nextDouble(0, 1.6),
                    base.getZ() + rng.nextDouble(-1.0, 1.0),
                    5, 0.15, 0.15, 0.15, 0.05);
        }

        orbit(center, startAng + progress * Math.PI * 2.0, 4.2, 0.9 + 0.8 * Math.sin(progress * Math.PI));

        // Action bar persentase jiwa terangkat
        int percent = Math.min(100, (int) (progress * 100.0));
        String ab = plugin.getConfig().getString("messages.soul-lift-actionbar", "&3✦ &b&lᴊɪᴡᴀ &e&lᴛᴇʀᴀɴɢᴋᴀᴛ &3✦ &8(&f%percent%%&8)")
                .replace("%percent%", String.valueOf(percent));
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(MessageUtils.colorize(ab)));

        if (tick >= 224) {
            manager.finishFaint(this);
        }
    }

    private void emitRisingSoulTrail(Location center, int frame) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Particle[] palette = new Particle[]{
                Particle.END_ROD,
                Particle.SCULK_SOUL,
                Particle.REVERSE_PORTAL,
                FIREWORK_PARTICLE
        };

        // Pusaran lembut mengelilingi tubuh (cukup 10 titik agar bersih dan tidak lag)
        for (int i = 0; i < 10; i++) {
            double angle = frame * 0.16 + i * (Math.PI * 2.0 / 10.0);
            double radius = 0.45;
            double yOffset = 0.2 + 0.8 * Math.sin(frame * 0.08 + i);
            double x = center.getX() + Math.cos(angle) * radius;
            double y = center.getY() + yOffset;
            double z = center.getZ() + Math.sin(angle) * radius;
            Particle particle = palette[(frame / 3 + i) % palette.length];

            double vx = Math.cos(angle) * 0.02;
            double vy = 0.08;
            double vz = Math.sin(angle) * 0.02;
            spawnFx(particle, x, y, z, 0, vx, vy, vz, 0.25);
        }

        // Letupan halus sesekali
        if (frame % 6 == 0) {
            spawnFx(Particle.END_ROD, center, 3, 0.25, 0.4, 0.25, 0.03);
            spawnFx(Particle.SCULK_SOUL, center, 2, 0.2, 0.3, 0.2, 0.02);
        }
    }

    private void tickRevive() {
        setLid(LimboManager.interp(LimboManager.REVIVE_LIDS, tick));

        String actionBar = plugin.getConfig().getString("messages.revive-actionbar", "&3✦ &b&lKEMBALI KE DUNIA &3✦");
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR,
                TextComponent.fromLegacyText(MessageUtils.colorize(actionBar)));

        if (tick == 22) {
            String title = plugin.getConfig().getString("messages.revive-title", "&a&l✦ &2&lᴀɴᴅᴀ ᴛᴇʟᴀʜ ʜɪᴅᴜᴘ ᴋᴇᴍʙᴀʟɪ &a&l✦");
            String subtitle = plugin.getConfig().getString("messages.revive-subtitle", "&a⟡ &fꜱᴇʟᴀᴍᴀᴛ ᴅᴀᴛᴀɴɢ ᴋᴇᴍʙᴀʟɪ &a⟡");
            player.sendTitle(MessageUtils.colorize(title), MessageUtils.colorize(subtitle), 10, 80, 10);
            world.playSound(base, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.6f);
            world.playSound(base, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.0f, 1.2f);
            spawnFx(Particle.FLASH, base.getX(), base.getY() + 9.5, base.getZ(), 1, 0, 0, 0, 0);
        }

        double progress = Math.min(1.0, tick / 140.0);
        double bodyY = base.getY() + 9.0 * (1.0 - LimboManager.ease(progress));
        lastBodyYaw = (float) (startYaw + tick * 1.2);

        Location bodyLoc = new Location(world, base.getX(), bodyY, base.getZ(), lastBodyYaw, 0.0f);
        body.teleport(bodyLoc);

        Location center = bodyLoc.clone().add(0, 0.9, 0);

        // Jejak sihir halus mengelilingi karakter saat turun
        emitRisingSoulTrail(center, tick);

        // 1. Pilar cahaya vertikal bersih dari langit ke tanah
        for (double py = base.getY(); py <= base.getY() + 9.5; py += 0.8) {
            spawnFx(Particle.END_ROD, base.getX(), py, base.getZ(), 1, 0.02, 0, 0.02, 0.002);
        }

        // 2. Cincin sihir cyan di tanah
        for (int i = 0; i < 14; i++) {
            double ang = (i * Math.PI * 2.0 / 14.0) + (tick * 0.06);
            double rx = base.getX() + Math.cos(ang) * 1.8;
            double rz = base.getZ() + Math.sin(ang) * 1.8;
            Particle ringParticle = (i % 2 == 0) ? Particle.SCULK_SOUL : Particle.END_ROD;
            spawnFx(ringParticle, rx, base.getY() + 0.1, rz, 1, 0.01, 0.02, 0.01, 0.005);
        }

        // 3. Efek Glitter halus mengitari tubuh yang melayang turun
        if (tick < 140) {
            glitter(center, tick, 0.8, 2.0);
            if (tick % 20 == 0) {
                world.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 0.8f + (tick / 200.0f));
            }
        }

        // 4. Pendaratan Touchdown di Tick 140
        if (tick == 140) {
            // Shockwave cincin tanah bersih
            for (int i = 0; i < 18; i++) {
                double ang = i * Math.PI * 2.0 / 18.0;
                double vx = Math.cos(ang) * 0.5;
                double vz = Math.sin(ang) * 0.5;
                spawnFx(Particle.SCULK_SOUL, base.getX(), base.getY() + 0.2, base.getZ(), 0, vx, 0.08, vz, 0.7);
                spawnFx(FIREWORK_PARTICLE, base.getX(), base.getY() + 0.2, base.getZ(), 0, vx * 0.5, 0.08, vz * 0.5, 0.5);
            }
            spawnFx(Particle.FLASH, base.getX(), base.getY() + 0.5, base.getZ(), 1, 0, 0, 0, 0);
            spawnFx(FIREWORK_PARTICLE, center, 20, 0.4, 0.6, 0.4, 0.08);
            spawnFx(Particle.END_ROD, center, 25, 0.4, 0.6, 0.4, 0.06);
            spawnFx(Particle.SCULK_SOUL, center, 15, 0.35, 0.5, 0.35, 0.05);

            world.playSound(center, Sound.ITEM_TOTEM_USE, 1.0f, 1.2f);
            world.playSound(center, Sound.BLOCK_BEACON_POWER_SELECT, 1.2f, 1.5f);
            setBodyPose(body, Pose.STANDING);
        }

        // 5. Kilau halus setelah mendarat (Tick 141 - 170)
        if (tick > 140) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            if (tick % 2 == 0) {
                spawnFx(Particle.SCULK_SOUL,
                        base.getX() + rng.nextDouble(-0.5, 0.5),
                        base.getY() + 0.2 + rng.nextDouble(0, 1.5),
                        base.getZ() + rng.nextDouble(-0.5, 0.5), 1, 0.03, 0.03, 0.03, 0.01);
            }
            if (tick % 6 == 0) {
                spawnFx(Particle.HEART,
                        base.getX() + rng.nextDouble(-0.4, 0.4),
                        base.getY() + 1.2 + rng.nextDouble(0, 0.6),
                        base.getZ() + rng.nextDouble(-0.4, 0.4),
                        1, 0, 0, 0, 0);
            }
        }

        orbit(center, startAng + (tick / 170.0) * Math.PI * 1.6, 4.5, 0.9 + 0.5 * Math.sin((tick / 170.0) * Math.PI));

        if (tick >= 170) {
            manager.finishRevive(this);
        }
    }

    public void cleanup() {
        if (task != null) {
            try {
                task.cancel();
            } catch (Exception ignored) {}
        }

        if (player.isOnline()) {
            try {
                if (player.getGameMode() == GameMode.SPECTATOR) {
                    player.setSpectatorTarget(null);
                }
            } catch (Throwable ignored) {}
        }

        Entity[] entities = new Entity[]{top, bottom, cam, body};
        for (Entity e : entities) {
            if (e != null && e.isValid()) {
                e.remove();
            }
        }
    }
}
