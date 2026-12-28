package fr.giantdoors;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** config/giantdoors.properties */
public final class ModConfig {
    public static int maxBlocks = 2000;
    public static int maxDimension = 64;

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("giantdoors.properties");
        try {
            if (Files.notExists(file)) {
                Files.writeString(file, "max_blocks=2000\nmax_dimension=64\n");
                return;
            }
            Properties p = new Properties();
            try (var reader = Files.newBufferedReader(file)) { p.load(reader); }
            maxBlocks = Integer.parseInt(p.getProperty("max_blocks", "2000").trim());
            maxDimension = Integer.parseInt(p.getProperty("max_dimension", "64").trim());
        } catch (IOException | NumberFormatException e) {
            System.err.println("[Giant Doors] Configuration illisible : " + e);
        }
    }
}
