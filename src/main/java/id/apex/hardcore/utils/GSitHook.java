package id.apex.hardcore.utils;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/**
 * Integrasi dengan plugin GSit (Pose / Lay System).
 * Meniru pose tidur / lay dari GSit tanpa memicu layar vanilla "Leave Bed".
 */
public class GSitHook {

    private static Boolean gsitAvailable = null;

    public static boolean isGSitAvailable() {
        if (gsitAvailable == null) {
            Plugin p = Bukkit.getPluginManager().getPlugin("GSit");
            gsitAvailable = (p != null && p.isEnabled());
        }
        return gsitAvailable;
    }

    /**
     * Menerapkan pose LAY dari plugin GSit kepada player.
     * Mengembalikan object Pose jika berhasil, atau null.
     */
    public static Object createLayPose(Player player, Location loc) {
        if (!isGSitAvailable()) return null;

        try {
            Class<?> gsitApiClass = Class.forName("dev.geco.gsit.api.GSitAPI");
            Class<?> poseTypeClass = null;

            try {
                poseTypeClass = Class.forName("dev.geco.gsit.model.PoseType");
            } catch (ClassNotFoundException e) {
                try {
                    poseTypeClass = Class.forName("dev.geco.gsit.objects.PoseType");
                } catch (ClassNotFoundException ignored) {}
            }

            if (poseTypeClass == null) return null;

            Object layConstant = null;
            for (Object constant : poseTypeClass.getEnumConstants()) {
                if (constant.toString().equalsIgnoreCase("LAY")) {
                    layConstant = constant;
                    break;
                }
            }
            if (layConstant == null) return null;

            Block block = loc.getBlock();

            // Cari method createPose(Block, Player, PoseType)
            for (Method m : gsitApiClass.getMethods()) {
                if (m.getName().equals("createPose")) {
                    Class<?>[] params = m.getParameterTypes();
                    if (params.length >= 3 &&
                            Block.class.isAssignableFrom(params[0]) &&
                            Player.class.isAssignableFrom(params[1]) &&
                            params[2].isAssignableFrom(poseTypeClass)) {

                        if (params.length == 3) {
                            return m.invoke(null, block, player, layConstant);
                        } else if (params.length == 5) {
                            return m.invoke(null, block, player, layConstant, loc.getYaw(), true);
                        }
                    }
                }
            }
        } catch (Throwable t) {
            try {
                player.performCommand("gsit:lay");
            } catch (Throwable ignored) {}
        }

        return null;
    }

    /**
     * Menghapus pose GSit dari player.
     */
    public static void removeLayPose(Player player, Object poseObj) {
        if (!isGSitAvailable()) return;

        try {
            Class<?> gsitApiClass = Class.forName("dev.geco.gsit.api.GSitAPI");

            if (poseObj != null) {
                for (Method m : gsitApiClass.getMethods()) {
                    if (m.getName().equals("removePose") && m.getParameterCount() == 1
                            && m.getParameterTypes()[0].isAssignableFrom(poseObj.getClass())) {
                        m.invoke(null, poseObj);
                        return;
                    }
                }
            }

            for (Method m : gsitApiClass.getMethods()) {
                if (m.getName().equals("removePose") && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isAssignableFrom(Player.class)) {
                    m.invoke(null, player);
                    return;
                }
            }
        } catch (Throwable t) {
            try {
                player.performCommand("gsit:lay");
            } catch (Throwable ignored) {}
        }
    }
}
