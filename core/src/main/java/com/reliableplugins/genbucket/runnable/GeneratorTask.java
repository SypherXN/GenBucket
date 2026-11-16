package com.reliableplugins.genbucket.runnable;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.manager.GenBucketManager;
import org.bukkit.Chunk;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;

public class GeneratorTask implements Runnable {

    private final int MAX_GENERATORS;
    private GenBucket plugin;

    public GeneratorTask(GenBucket plugin) {
        this.plugin = plugin;
        this.MAX_GENERATORS = Math.max(1, plugin.getConfig().getInt("settings.max-buckets", 25000));
    }

    @Override
    public void run() {
        if (GenBucketManager.isPaused) return;

        int amount = 0;
        for (Generator generator : plugin.getGeneratorMap().values()) {

            for (Map.Entry<Chunk, Set<GeneratorData>> generatorData : generator.getLocations().entrySet()) {

                if (!generatorData.getKey().isLoaded()) continue;

                for (Iterator<GeneratorData> iterator = generatorData.getValue().iterator(); iterator.hasNext(); ) {
                    GeneratorData data = iterator.next();

                    // Finished or abandoned buckets are removed here; an offline
                    // owner holds their slot instead of losing the generator.
                    if (data.getIndex() >= generator.getMaxBlocks()) {
                        iterator.remove();
                        continue;
                    }

                    if (data.getPlayer() == null) continue;

                    data.setIndex(data.getIndex() + 1);
                    generator.onTick(data);

                    // Cap counts processed buckets, so max-buckets: 1 still advances one.
                    if (++amount >= MAX_GENERATORS) return;

                    if (data.getIndex() >= generator.getMaxBlocks()) {
                        iterator.remove();
                    }
                }
            }
        }
    }
}
