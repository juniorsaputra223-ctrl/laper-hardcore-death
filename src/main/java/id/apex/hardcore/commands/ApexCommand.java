package id.apex.hardcore.commands;

import id.apex.hardcore.ApexHardcore;
import id.apex.hardcore.utils.MessageUtils;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Command utama:
 * /apexhardcore (/ahc, /apex)
 * /setspawn
 * /setlife <player>
 */
public class ApexCommand implements CommandExecutor, TabCompleter {

    private final ApexHardcore plugin;

    public ApexCommand(ApexHardcore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmdName = command.getName().toLowerCase();

        // 1. Command /setspawndead atau /setspawn
        if (cmdName.equals("setspawndead") || cmdName.equals("setspawn")) {
            if (!sender.hasPermission("apexhardcore.admin") && !sender.hasPermission("faint.admin")) {
                sender.sendMessage(MessageUtils.colorize("&c&l✕ &cᴋᴀᴍᴜ ᴛɪᴅᴀᴋ ᴍᴇᴍɪʟɪᴋɪ ɪᴢɪɴ ᴜɴᴛᴜᴋ ᴄᴏᴍᴍᴀɴᴅ ɪɴɪ!"));
                return true;
            }
            if (!(sender instanceof Player)) {
                sender.sendMessage(MessageUtils.colorize("&c&l✕ &cᴄᴏᴍᴍᴀɴᴅ ɪɴɪ ʜᴀɴʏᴀ ʙɪꜱᴀ ᴅɪɢᴜɴᴀᴋᴀɴ ᴏʟᴇʜ ᴘʟᴀʏᴇʀ ɪɴ-ɢᴀᴍᴇ!"));
                return true;
            }
            Player player = (Player) sender;
            Location loc = player.getLocation();
            plugin.getConfig().set("use-custom-spawn", true);
            plugin.getConfig().set("custom-spawn.world", loc.getWorld().getName());
            plugin.getConfig().set("custom-spawn.x", loc.getX());
            plugin.getConfig().set("custom-spawn.y", loc.getY());
            plugin.getConfig().set("custom-spawn.z", loc.getZ());
            plugin.getConfig().set("custom-spawn.yaw", (double) loc.getYaw());
            plugin.getConfig().set("custom-spawn.pitch", (double) loc.getPitch());
            plugin.saveConfig();
            player.sendMessage(MessageUtils.colorize("&a&l✦ &fᴛɪᴛɪᴋ ʀᴇꜱᴘᴀᴡɴ ᴄᴜꜱᴛᴏᴍ ʙᴇʀʜᴀꜱɪʟ ᴅɪᴀᴛᴜʀ ᴅɪ ʟᴏᴋᴀꜱɪᴍᴜ!"));
            return true;
        }

        // 2. Command /setlife <player>
        if (cmdName.equals("setlife")) {
            if (!sender.isOp()) {
                sender.sendMessage(MessageUtils.colorize("&c&l✕ &cʜᴀɴʏᴀ ᴏᴘ ʏᴀɴɢ ʙɪꜱᴀ ᴍᴇɴɢɢᴜɴᴀᴋᴀɴ /setlife!"));
                return true;
            }
            if (args.length < 1) {
                sender.sendMessage(MessageUtils.colorize("&c&l! &cɢᴜɴᴀᴋᴀɴ: &e/setlife <ɴᴀᴍᴀ_ᴘʟᴀʏᴇʀ>"));
                return true;
            }
            plugin.getLimboManager().setLife(sender, args[0]);
            return true;
        }

        // 3. Command /apexhardcore (/apex, /ahc)
        boolean setLifeAlias = args.length > 0 &&
                (args[0].equalsIgnoreCase("setlife") || args[0].equalsIgnoreCase("revive"));
        boolean hasAdminPermission = sender.hasPermission("apexhardcore.admin") || sender.hasPermission("faint.admin");
        if (!hasAdminPermission && !(setLifeAlias && sender.isOp())) {
            sender.sendMessage(MessageUtils.colorize("&c&l✕ &cᴋᴀᴍᴜ ᴛɪᴅᴀᴋ ᴍᴇᴍɪʟɪᴋɪ ɪᴢɪɴ ᴜɴᴛᴜᴋ ᴍᴇɴɢɢᴜɴᴀᴋᴀɴ ᴄᴏᴍᴍᴀɴᴅ ɪɴɪ!"));
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender, label);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload":
                plugin.reloadPlugin();
                sender.sendMessage(MessageUtils.colorize("&a&l✦ &fᴋᴏɴꜰɪɢᴜʀᴀꜱɪ &b&lᴀᴘᴇxʜᴀʀᴅᴄᴏʀᴇ &fʙᴇʀʜᴀꜱɪʟ ᴅɪ-ʀᴇʟᴏᴀᴅ!"));
                break;

            case "setspawn":
            case "setspawndead":
                if (!(sender instanceof Player)) {
                    sender.sendMessage(MessageUtils.colorize("&c&l✕ &cᴄᴏᴍᴍᴀɴᴅ ɪɴɪ ʜᴀɴʏᴀ ʙɪꜱᴀ ᴅɪɢᴜɴᴀᴋᴀɴ ᴏʟᴇʜ ᴘʟᴀʏᴇʀ!"));
                    return true;
                }
                Player pSpawn = (Player) sender;
                Location loc = pSpawn.getLocation();
                plugin.getConfig().set("use-custom-spawn", true);
                plugin.getConfig().set("custom-spawn.world", loc.getWorld().getName());
                plugin.getConfig().set("custom-spawn.x", loc.getX());
                plugin.getConfig().set("custom-spawn.y", loc.getY());
                plugin.getConfig().set("custom-spawn.z", loc.getZ());
                plugin.getConfig().set("custom-spawn.yaw", (double) loc.getYaw());
                plugin.getConfig().set("custom-spawn.pitch", (double) loc.getPitch());
                plugin.saveConfig();
                pSpawn.sendMessage(MessageUtils.colorize("&a&l✦ &fᴛɪᴛɪᴋ ʀᴇꜱᴘᴀᴡɴ ᴄᴜꜱᴛᴏᴍ ʙᴇʀʜᴀꜱɪʟ ᴅɪᴀᴛᴜʀ ᴅɪ ʟᴏᴋᴀꜱɪᴍᴜ!"));
                break;

            case "setlife":
            case "revive":
                if (!sender.isOp()) {
                    sender.sendMessage(MessageUtils.colorize("&c&l✕ &cʜᴀɴʏᴀ ᴏᴘ ʏᴀɴɢ ʙɪꜱᴀ ᴍᴇɴɢɢᴜɴᴀᴋᴀɴ /setlife!"));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(MessageUtils.colorize("&c&l! &cɢᴜɴᴀᴋᴀɴ: &e/" + label + " setlife <player>"));
                    return true;
                }
                plugin.getLimboManager().setLife(sender, args[1]);
                break;

            case "test":
                if (!(sender instanceof Player)) {
                    sender.sendMessage(MessageUtils.colorize("&c&l✕ &cᴄᴏᴍᴍᴀɴᴅ ɪɴɪ ʜᴀɴʏᴀ ʙɪꜱᴀ ᴅɪɢᴜɴᴀᴋᴀɴ ᴏʟᴇʜ ᴘʟᴀʏᴇʀ!"));
                    return true;
                }
                Player pTest = (Player) sender;
                sender.sendMessage(MessageUtils.colorize("&d&l✦ &fᴍᴇɴᴊᴀʟᴀɴᴋᴀɴ ꜱɪᴍᴜʟᴀꜱɪ ꜱɪɴᴇᴍᴀᴛɪᴋ ᴋᴇᴍᴀᴛɪᴀɴ..."));
                plugin.getLimboManager().startFaint(pTest);
                break;

            case "return":
                if (!(sender instanceof Player)) {
                    sender.sendMessage(MessageUtils.colorize("&c&l✕ &cᴄᴏᴍᴍᴀɴᴅ ɪɴɪ ʜᴀɴʏᴀ ʙɪꜱᴀ ᴅɪɢᴜɴᴀᴋᴀɴ ᴏʟᴇʜ ᴘʟᴀʏᴇʀ!"));
                    return true;
                }
                Player pReturn = (Player) sender;
                if (plugin.getLimboManager().isRestricted(pReturn) || 
                        plugin.getLimboManager().isInLimbo(pReturn.getUniqueId()) ||
                        (plugin.getLimboManager().getLimboWorld() != null && pReturn.getWorld().equals(plugin.getLimboManager().getLimboWorld()))) {
                    sender.sendMessage(MessageUtils.colorize("&a&l✦ &fᴍᴇᴍʙᴀɴɢᴋɪᴛᴋᴀɴ ᴋᴀᴍᴜ ᴋᴇᴍʙᴀʟɪ ᴅᴀʀɪ &d&lᴋᴇʜᴀᴍᴘᴀᴀɴ&f..."));
                    plugin.getLimboManager().respawnFromLimbo(pReturn);
                } else {
                    sender.sendMessage(MessageUtils.colorize("&c&l✕ &cᴋᴀᴍᴜ ᴛɪᴅᴀᴋ ꜱᴇᴅᴀɴɢ ᴅᴀʟᴀᴍ ᴋᴇᴀᴅᴀᴀɴ ᴍᴀᴛɪ!"));
                }
                break;

            case "stats":
                sender.sendMessage(MessageUtils.colorize("&5&l═══ &d&l⟨ &b&lᴀᴘᴇxʜᴀʀᴅᴄᴏʀᴇ ꜱᴛᴀᴛꜱ &d&l⟩ &5&l═══"));
                sender.sendMessage(MessageUtils.colorize("&7ᴠᴇʀꜱɪᴏɴ: &f" + plugin.getDescription().getVersion()));
                sender.sendMessage(MessageUtils.colorize("&7ʟɪᴍʙᴏ ᴡᴏʀʟᴅ: &f" + plugin.getConfig().getString("limbo-world-name", "kehampaan")));
                sender.sendMessage(MessageUtils.colorize("&7ʀᴇꜱᴘᴀᴡɴ ᴅᴇʟᴀʏ: &e" + plugin.getConfig().getInt("respawn-delay", 20) + " &7ᴅᴇᴛɪᴋ"));
                sender.sendMessage(MessageUtils.colorize("&5&l═══════════════════════════════════"));
                break;

            default:
                sendHelp(sender, label);
                break;
        }

        return true;
    }

    private void sendHelp(CommandSender sender, String label) {
        sender.sendMessage(MessageUtils.colorize("&5&l═══ &d&l⟨ &b&lᴀᴘᴇxʜᴀʀᴅᴄᴏʀᴇ ᴄᴏᴍᴍᴀɴᴅꜱ &d&l⟩ &5&l═══"));
        sender.sendMessage(MessageUtils.colorize("&e/" + label + " test &8• &7ꜱɪᴍᴜʟᴀꜱɪ ᴀɴɪᴍᴀꜱɪ ᴋᴇᴍᴀᴛɪᴀɴ & ᴊɪᴡᴀ ᴛᴇʀᴀɴɢᴋᴀᴛ"));
        sender.sendMessage(MessageUtils.colorize("&e/" + label + " return &8• &7ʙᴀɴɢᴋɪᴛᴋᴀɴ ᴅɪʀɪ ꜱᴇɴᴅɪʀɪ ᴅᴀʀɪ ᴋᴇʜᴀᴍᴘᴀᴀɴ"));
        sender.sendMessage(MessageUtils.colorize("&e/setlife <player> &8• &7ʜɪᴅᴜᴘᴋᴀɴ ᴘʟᴀʏᴇʀ ᴅᴀʀɪ ᴋᴇʜᴀᴍᴘᴀᴀɴ"));
        sender.sendMessage(MessageUtils.colorize("&e/setspawn &8• &7ᴀᴛᴜʀ ᴛɪᴛɪᴋ ʀᴇꜱᴘᴀᴡɴ ᴋᴇʜᴀᴍᴘᴀᴀɴ"));
        sender.sendMessage(MessageUtils.colorize("&e/" + label + " reload &8• &7ʀᴇʟᴏᴀᴅ ꜰɪʟᴇ ᴋᴏɴꜰɪɢᴜʀᴀꜱɪ"));
        sender.sendMessage(MessageUtils.colorize("&e/" + label + " stats &8• &7ʟɪʜᴀᴛ ꜱᴛᴀᴛɪꜱᴛɪᴋ ᴘʟᴜɢɪɴ"));
        sender.sendMessage(MessageUtils.colorize("&e/deaths [player] &8• &7ʟɪʜᴀᴛ ᴊᴜᴍʟᴀʜ ᴋᴇᴍᴀᴛɪᴀɴ"));
        sender.sendMessage(MessageUtils.colorize("&5&l══════════════════════════════════════"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("setlife") && !sender.isOp()) {
            return Collections.emptyList();
        }

        if (command.getName().equalsIgnoreCase("setlife") && args.length == 1) {
            String prefix = args[0].toLowerCase();
            List<String> list = new ArrayList<>();
            for (String name : plugin.getLimboManager().deadPlayerNames()) {
                if (name.toLowerCase().startsWith(prefix)) {
                    list.add(name);
                }
            }
            return list;
        }

        if (args.length == 1) {
            List<String> sub = new ArrayList<>();
            List<String> commands = new ArrayList<>(List.of("reload", "test", "return", "setspawn", "stats"));
            if (sender.isOp()) commands.add("setlife");
            for (String s : commands) {
                if (s.startsWith(args[0].toLowerCase())) {
                    sub.add(s);
                }
            }
            return sub;
        }

        if (sender.isOp() && args.length == 2 && args[0].equalsIgnoreCase("setlife")) {
            String prefix = args[1].toLowerCase();
            List<String> list = new ArrayList<>();
            for (String name : plugin.getLimboManager().deadPlayerNames()) {
                if (name.toLowerCase().startsWith(prefix)) {
                    list.add(name);
                }
            }
            return list;
        }

        return Collections.emptyList();
    }
}
