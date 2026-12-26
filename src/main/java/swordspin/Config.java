package swordspin;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;

public class Config {
    private static final Path GAME = FabricLoader.getInstance().getGameDir();
    private static final Path FILE = GAME.resolve("config/swordspin.properties");
    public static final Path IMAGES = GAME.resolve("config/swordspin/images");
    private static final Path PACK = GAME.resolve("resourcepacks/swordspin_custom");
    public static final String[] SWORDS = {"wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"};
    private static final Properties P = new Properties();

    public static void load() {
        try {
            Files.createDirectories(IMAGES);
            if (Files.exists(FILE)) try (Reader r = Files.newBufferedReader(FILE)) { P.load(r); }
        } catch (IOException e) { e.printStackTrace(); }
    }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer w = Files.newBufferedWriter(FILE)) { P.store(w, "Sword Spin"); }
        } catch (IOException e) { e.printStackTrace(); }
    }

    public static float get(String key, float fallback) {
        try { return Float.parseFloat(P.getProperty(key, "")); } catch (NumberFormatException e) { return fallback; }
    }
    public static void set(String key, float value) { P.setProperty(key, Float.toString(value)); }
    public static String image(String sword) { return P.getProperty("image." + sword, ""); }

    /** Default -> first PNG -> next PNG -> ... -> Default */
    public static void nextImage(String sword) {
        List<String> files = new ArrayList<>();
        files.add("");
        try (DirectoryStream<Path> dir = Files.newDirectoryStream(IMAGES, "*.png")) {
            for (Path f : dir) files.add(f.getFileName().toString());
        } catch (IOException e) { e.printStackTrace(); }
        Collections.sort(files);
        P.setProperty("image." + sword, files.get((files.indexOf(image(sword)) + 1) % files.size()));
    }

    /** Writes the chosen images into the swordspin_custom resource pack. */
    public static void writePack() {
        try {
            Path items = PACK.resolve("assets/minecraft/textures/item");
            Files.createDirectories(items);
            Files.writeString(PACK.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"Sword Spin custom swords\","
                    + "\"pack_format\":15,\"supported_formats\":[15,999],\"min_format\":15,\"max_format\":999}}");
            for (String sword : SWORDS) {
                Path out = items.resolve(sword + "_sword.png");
                Files.deleteIfExists(out);
                if (image(sword).isEmpty()) continue;
                BufferedImage in = ImageIO.read(IMAGES.resolve(image(sword)).toFile());
                if (in == null) continue;
                int size = Math.max(in.getWidth(), in.getHeight());
                int target = Math.min(size, 256);
                BufferedImage square = new BufferedImage(target, target, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = square.createGraphics();
                double k = (double) target / size;
                int w = (int) Math.round(in.getWidth() * k), h = (int) Math.round(in.getHeight() * k);
                g.drawImage(in, (target - w) / 2, (target - h) / 2, w, h, null);
                g.dispose();
                ImageIO.write(square, "png", out.toFile());
            }
        } catch (IOException e) { e.printStackTrace(); }
    }
}
