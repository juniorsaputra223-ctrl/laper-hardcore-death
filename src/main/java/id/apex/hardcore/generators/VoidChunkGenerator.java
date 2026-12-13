package id.apex.hardcore.generators;

import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.ChunkGenerator;

import java.util.Random;

/**
 * Generator untuk membuat dunia kosong (void) sebagai dunia Kehampaan/Limbo.
 * Menggunakan Biome THE_END agar langit berwarna ungu/magenta cerah seperti di video.
 */
public class VoidChunkGenerator extends ChunkGenerator {

    @Override
    public ChunkData generateChunkData(World world, Random random, int chunkX, int chunkZ, BiomeGrid biome) {
        ChunkData chunkData = createChunkData(world);
        // Set biome ke THE_END di setiap block koordinat chunk
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                biome.setBiome(x, z, Biome.THE_END);
            }
        }
        return chunkData;
    }

    @Override
    public boolean canSpawn(World world, int x, int z) {
        return true;
    }
}

