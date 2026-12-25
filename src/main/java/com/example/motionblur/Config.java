package com.example.motionblur;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;

public final class Config {
    public static final String[] STYLES = {"Lunar-style", "Badlion-style", "Feather-style"};
    public static boolean enabled = true;
    public static int style = 0;
    public static int strength = 50; // 1-100
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("motionblur.properties");

    public static void load() {
        try (Reader r = Files.newBufferedReader(FILE)) {
            Properties p = new Properties();
            p.load(r);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            style = Math.floorMod(Integer.parseInt(p.getProperty("style", "0")), STYLES.length);
            strength = Math.max(1, Math.min(100, Integer.parseInt(p.getProperty("strength", "50"))));
        } catch (IOException | NumberFormatException ignored) { }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("enabled", String.valueOf(enabled));
        p.setProperty("style", String.valueOf(style));
        p.setProperty("strength", String.valueOf(strength));
        try (Writer w = Files.newBufferedWriter(FILE)) { p.store(w, null); } catch (IOException ignored) { }
    }
}
