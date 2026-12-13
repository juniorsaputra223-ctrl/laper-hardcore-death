package id.apex.hardcore;

import id.apex.hardcore.commands.ApexCommand;
import id.apex.hardcore.commands.DeathsCommand;
import id.apex.hardcore.listeners.DeathListener;
import id.apex.hardcore.listeners.LimboListener;
import id.apex.hardcore.managers.DataManager;
import id.apex.hardcore.managers.LimboManager;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

public class ApexHardcore extends JavaPlugin {

    private static ApexHardcore instance;
    private LimboManager limboManager;
    private DataManager dataManager;

    @Override
    public void onEnable() {
        instance = this;

        // Save default config
        saveDefaultConfig();

        // Initialize managers
        dataManager = new DataManager(this);
        limboManager = new LimboManager(this);
        limboManager.start();

        // Register listeners
        Bukkit.getPluginManager().registerEvents(new DeathListener(this), this);
        Bukkit.getPluginManager().registerEvents(new LimboListener(this), this);

        // Register commands
        ApexCommand apexCmd = new ApexCommand(this);
        if (getCommand("apexhardcore") != null) {
            getCommand("apexhardcore").setExecutor(apexCmd);
        }
        if (getCommand("setspawndead") != null) {
            getCommand("setspawndead").setExecutor(apexCmd);
        }
        if (getCommand("setlife") != null) {
            getCommand("setlife").setExecutor(apexCmd);
        }
        if (getCommand("deaths") != null) {
            getCommand("deaths").setExecutor(new DeathsCommand(this));
        }

        // Aktifkan GameRule DO_IMMEDIATE_RESPAWN di semua dunia
        for (World world : Bukkit.getWorlds()) {
            try {
                world.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
            } catch (Throwable ignored) {}
        }

        getLogger().info("========================================");
        getLogger().info("  ApexHardcore v" + getDescription().getVersion());
        getLogger().info("  Sistem Kematian Sinematik (FaintSystem)");
        getLogger().info("  Berhasil diaktifkan!");
        getLogger().info("========================================");
    }

    @Override
    public void onDisable() {
        // Save all data
        if (dataManager != null) {
            dataManager.saveAll();
        }

        // Clean up limbo
        if (limboManager != null) {
            limboManager.shutdown();
        }

        getLogger().info("ApexHardcore dinonaktifkan!");
    }

    public static ApexHardcore getInstance() {
        return instance;
    }

    public LimboManager getLimboManager() {
        return limboManager;
    }

    public DataManager getDataManager() {
        return dataManager;
    }

    public void reloadPlugin() {
        reloadConfig();
    }
}
