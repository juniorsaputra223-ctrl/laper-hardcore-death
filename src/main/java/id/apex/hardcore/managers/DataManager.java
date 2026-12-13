package id.apex.hardcore.managers;

import id.apex.hardcore.ApexHardcore;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Mengelola data kematian pemain (death count).
 * Menyimpan ke file YAML.
 */
public class DataManager {

    private final ApexHardcore plugin;
    private File dataFile;
    private FileConfiguration dataConfig;
    private final Map<UUID, Integer> deathCounts = new HashMap<>();

    public DataManager(ApexHardcore plugin) {
        this.plugin = plugin;
        loadData();
    }

    private void loadData() {
        dataFile = new File(plugin.getDataFolder(), "playerdata.yml");
        if (!dataFile.exists()) {
            try {
                plugin.getDataFolder().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Gagal membuat file playerdata.yml!");
                e.printStackTrace();
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);

        // Load death counts
        if (dataConfig.contains("deaths")) {
            for (String key : dataConfig.getConfigurationSection("deaths").getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    int count = dataConfig.getInt("deaths." + key);
                    deathCounts.put(uuid, count);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("UUID tidak valid di playerdata: " + key);
                }
            }
        }

        plugin.getLogger().info("Loaded " + deathCounts.size() + " player death records.");
    }

    public int getDeathCount(UUID uuid) {
        return deathCounts.getOrDefault(uuid, 0);
    }

    public int addDeath(UUID uuid) {
        int count = getDeathCount(uuid) + 1;
        deathCounts.put(uuid, count);
        saveAll();
        return count;
    }

    public void resetDeaths(UUID uuid) {
        deathCounts.remove(uuid);
        saveAll();
    }

    public Map<UUID, Integer> getAllDeathCounts() {
        return new HashMap<>(deathCounts);
    }

    public void saveAll() {
        for (Map.Entry<UUID, Integer> entry : deathCounts.entrySet()) {
            dataConfig.set("deaths." + entry.getKey().toString(), entry.getValue());
        }
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Gagal menyimpan playerdata.yml!");
            e.printStackTrace();
        }
    }

    public void reload() {
        deathCounts.clear();
        loadData();
    }
}

