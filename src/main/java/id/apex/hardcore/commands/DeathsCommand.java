package id.apex.hardcore.commands;

import id.apex.hardcore.ApexHardcore;
import id.apex.hardcore.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;

/**
 * Command /deaths untuk melihat jumlah kematian.
 */
public class DeathsCommand implements CommandExecutor {

    private final ApexHardcore plugin;

    public DeathsCommand(ApexHardcore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            // Show own death count
            if (!(sender instanceof Player)) {
                sender.sendMessage(MessageUtils.colorize("&c&l! &cɢᴜɴᴀᴋᴀɴ: &e/deaths <player>"));
                return true;
            }
            Player player = (Player) sender;
            int deaths = plugin.getDataManager().getDeathCount(player.getUniqueId());
            sender.sendMessage(MessageUtils.colorize("&5✦ &d&lᴋᴇᴍᴀᴛɪᴀɴ &8• &fᴋᴀᴍᴜ ꜱᴜᴅᴀʜ ᴍᴀᴛɪ &c" + deaths + " &fᴋᴀʟɪ."));
        } else {
            // Show specific player's death count
            String targetName = args[0];

            if (targetName.equalsIgnoreCase("top")) {
                // Show top deaths leaderboard
                showLeaderboard(sender);
                return true;
            }

            Player target = Bukkit.getPlayer(targetName);
            if (target != null) {
                int deaths = plugin.getDataManager().getDeathCount(target.getUniqueId());
                sender.sendMessage(MessageUtils.colorize(
                        "&5✦ &d&lᴋᴇᴍᴀᴛɪᴀɴ &8• &e" + target.getName() + " &fꜱᴜᴅᴀʜ ᴍᴀᴛɪ &c" + deaths + " &fᴋᴀʟɪ."));
            } else {
                sender.sendMessage(MessageUtils.colorize("&c&l✕ &cᴘʟᴀʏᴇʀ &e" + targetName + " &cᴛɪᴅᴀᴋ ᴅɪᴛᴇᴍᴜᴋᴀɴ/ᴏꜰꜰʟɪɴᴇ!"));
            }
        }

        return true;
    }

    private void showLeaderboard(CommandSender sender) {
        Map<UUID, Integer> allDeaths = plugin.getDataManager().getAllDeathCounts();

        sender.sendMessage(MessageUtils.colorize("&5&l═══ &d&l⟨ &b&lᴛᴏᴘ ᴅᴇᴀᴛʜꜱ &d&l⟩ &5&l═══"));

        if (allDeaths.isEmpty()) {
            sender.sendMessage(MessageUtils.colorize("&7ʙᴇʟᴜᴍ ᴀᴅᴀ ᴅᴀᴛᴀ ᴋᴇᴍᴀᴛɪᴀɴ."));
        } else {
            allDeaths.entrySet().stream()
                    .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
                    .limit(10)
                    .forEach(entry -> {
                        String name = Bukkit.getOfflinePlayer(entry.getKey()).getName();
                        if (name == null) name = "Unknown";
                        sender.sendMessage(MessageUtils.colorize(
                                "&e" + name + " &8• &c" + entry.getValue() + " &7ᴋᴇᴍᴀᴛɪᴀɴ"));
                    });
        }

        sender.sendMessage(MessageUtils.colorize("&5&l═════════════════════════"));
    }
}

