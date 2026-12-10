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
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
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
    private GeneratorTask generatorTask;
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
        this.generatorTask = new GeneratorTask(this);

        this.generatorMap = GenBucketManager.loadGenBuckets(getConfig(), this);
        GenBucketManager.loadMessages(getConfig());
        this.mainMenu = new MainMenu(this).init();

        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new InventoryListener(), this);
        getServer().getPluginManager().registerEvents(genBucketManager, this);

        int tickSpeed = Math.max(1, getConfig().getInt("settings.tick-speed", 5));
        getServer().getScheduler().scheduleSyncRepeatingTask(this, generatorTask, tickSpeed, tickSpeed);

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
        if (genBucketManager != null) genBucketManager.includePendingLocations(locations);
        File dataFolder = getDataFolder();
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            getLogger().severe("Failed to save genbucket data: could not create " + dataFolder);
            return;
        }

        File target = new File(dataFolder, "genbucket-data.json");
        File temp = new File(dataFolder, "genbucket-data.json.tmp");
        try (FileWriter writer = new FileWriter(temp)) {
            gson.toJson(locations, writer);
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "Failed to save genbucket data!", e);
            discardTempFile(temp);
            return;
        }

        // Write to a temp file first, so a crash mid-write cannot truncate the
        // previous data.
        try {
            try {
                Files.move(temp.toPath(), target.toPath(),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException noAtomicMove) {
                getLogger().warning("Atomic move is not supported for genbucket-data.json; using non-atomic replacement.");
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "Failed to save genbucket data!", e);
            discardTempFile(temp);
        }
    }

    /** Best effort: the previous data file is still intact, so a stale .tmp is just litter. */
    private static void discardTempFile(File temp) {
        try {
            Files.deleteIfExists(temp.toPath());
        } catch (IOException ignored) {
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
