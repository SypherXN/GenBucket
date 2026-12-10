package com.reliableplugins.genbucket.runnable;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.manager.GenBucketManager;

import java.util.ArrayDeque;
import java.util.Deque;

public class GeneratorTask implements Runnable {

    /** Soft budget per run; whatever is left is picked up next tick. */
    private static final long TIME_BUDGET_NANOS = 3_000_000L;

    private record Work(Generator generator, Generator.ChunkKey chunk, GeneratorData data) {}

    private final GenBucket plugin;
    private final Deque<Deque<Work>> queue = new ArrayDeque<>();
    private Deque<Work> arrivals = new ArrayDeque<>();

    public GeneratorTask(GenBucket plugin) {
        this.plugin = plugin;
    }

    public void enqueue(Generator generator, Generator.ChunkKey chunk, GeneratorData data) {
        arrivals.addLast(new Work(generator, chunk, data));
    }

    @Override
    public void run() {
        if (GenBucketManager.isPaused) return;

        // Detach arrivals in O(1). Synchronous listeners append to the next run's batch.
        if (!arrivals.isEmpty()) {
            queue.addLast(arrivals);
            arrivals = new ArrayDeque<>();
        }
        if (queue.isEmpty()) return;

        int maxBuckets = Math.max(1, plugin.getConfig().getInt("settings.max-buckets", 25000));
        long deadline = System.nanoTime() + TIME_BUDGET_NANOS;
        int advanced = 0;
        Deque<Work> visited = new ArrayDeque<>();

        try {
            while (!queue.isEmpty() && advanced < maxBuckets
                    && plugin.isEnabled() && System.nanoTime() - deadline < 0) {
                Deque<Work> batch = queue.getFirst();
                Work work = batch.removeFirst();
                if (batch.isEmpty()) queue.removeFirst();

                Generator generator = work.generator();
                GeneratorData data = work.data();
                int before = data.getIndex();
                try {
                    if (before < generator.getMaxBlocks() && plugin.getServer().getWorld(work.chunk().worldId()) != null) {
                        generator.onTick(data);
                        if (data.getIndex() != before) advanced++;
                    }
                } finally {
                    if (data.getIndex() < generator.getMaxBlocks()) {
                        visited.addLast(work);
                    } else {
                        generator.getLocations().computeIfPresent(work.chunk(), (key, buckets) -> {
                            buckets.remove(data);
                            return buckets.isEmpty() ? null : buckets;
                        });
                    }
                }
            }
        } finally {
            // Leave unvisited buckets first for the next run.
            if (!visited.isEmpty()) queue.addLast(visited);
        }
    }
}
