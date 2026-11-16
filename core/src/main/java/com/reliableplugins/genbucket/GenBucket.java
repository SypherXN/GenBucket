package com.reliableplugins.genbucket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.reliableplugins.genbucket.command.impl.BaseCommand;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.manager.GenBucketManager;
import com.reliableplugins.genbucket.manager.HookManager;
import com.reliableplugins.genbucket.menu.MainMenu;
import com.reliableplugins.genbucket.listener.InventoryListener;
import com.reliableplugins.genbucket.listener.PlayerListener;
import com.reliableplugins.genbucket.runnable.GeneratorTask;
import lombok.Getter;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;

public class GenBucket extends JavaPlugin implements GenBucketAPI {

    @Getter
    public static GenBucket instance;

    public final List<String> worldWhitelist = new ArrayList<>();

    @Getter
    private BaseCommand baseCommand;
    @Getter
    private HookManager hookManager;
    @Getter
    private GenBucketManager genBucketManager;
    @Getter
    private Map<String, Generator> generatorMap = new HashMap<>();
    @Getter
    private MainMenu mainMenu;

    private final Gson gson = new GsonBuilder()
            .setPrettyPrinting()
            .enableComplexMapKeySerialization()
            .excludeFieldsWithoutExposeAnnotation()
            .disableHtmlEscaping()
            .create();

    @Override
    public void onEnable() {
        instance = this;

        saveDefaultConfig();
        reloadConfig();
        cacheConfigValues();

        this.baseCommand = new BaseCommand(this);
        this.hookManager = new HookManager(this);
        this.genBucketManager = new GenBucketManager();

        this.generatorMap = GenBucketManager.loadGenBuckets(getConfig(), this);
        GenBucketManager.loadMessages(getConfig());
        this.mainMenu = new MainMenu(this).init();

        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new InventoryListener(), this);

        int tickSpeed = Math.max(1, getConfig().getInt("settings.tick-speed", 5));
        getServer().getScheduler().scheduleSyncRepeatingTask(this, new GeneratorTask(this), tickSpeed, tickSpeed);

        warnAboutRemovedOptions();
    }

    @Override
    public void onDisable() {
        Map<String, Set<GeneratorData>> locations = new HashMap<>();
        for (Map.Entry<String, Generator> generator : generatorMap.entrySet()) {
            Set<GeneratorData> data = new HashSet<>();
            generator.getValue().getLocations().values().forEach(data::addAll);
            if (!data.isEmpty()) {
                locations.put(generator.getKey(), data);
            }
        }
        try (FileWriter writer = new FileWriter(this.getDataFolder() + File.separator + "genbucket-data.json")) {
            gson.toJson(locations, writer);
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "Failed to save genbucket data!", e);
        }
    }

    public void cacheConfigValues() {
        worldWhitelist.clear();
        worldWhitelist.addAll(getConfig().getStringList("settings.test-command.whitelisted-worlds"));
    }

    private void warnAboutRemovedOptions() {
        if (getConfig().contains("settings.version") || getConfig().contains("settings.optimize-block-place")) {
            getLogger().warning("settings.version and settings.optimize-block-place are obsolete: "
                    + "the plugin now writes blocks through the Bukkit API only. They can be deleted from config.yml.");
        }
    }
}
