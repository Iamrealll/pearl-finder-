package com.pearlfinder;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Saved colors, stored as 0xRRGGBB in config/pearlfinder.properties. */
public final class Settings {
	public static int lineColor = 0x37E6FF;
	public static int auraColor = 0xB45CFF;

	/** Galaxy-style aura; when off, the aura is a plain ring in auraColor. */
	public static boolean nebula = true;
	public static boolean enabled = true;

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pearlfinder.properties");

	public static void load() {
		if (!Files.exists(FILE)) return;
		try (var in = Files.newInputStream(FILE)) {
			Properties p = new Properties();
			p.load(in);
			lineColor = Integer.parseInt(p.getProperty("line", "37E6FF"), 16) & 0xFFFFFF;
			auraColor = Integer.parseInt(p.getProperty("aura", "B45CFF"), 16) & 0xFFFFFF;
			nebula = Boolean.parseBoolean(p.getProperty("nebula", "true"));
			enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
		} catch (IOException | NumberFormatException e) {
			System.err.println("[pearlfinder] Could not read settings: " + e);
		}
	}

	public static void save() {
		Properties p = new Properties();
		p.setProperty("line", Integer.toHexString(lineColor));
		p.setProperty("aura", Integer.toHexString(auraColor));
		p.setProperty("nebula", Boolean.toString(nebula));
		p.setProperty("enabled", Boolean.toString(enabled));
		try (var out = Files.newOutputStream(FILE)) {
			p.store(out, "Pearl Finder");
		} catch (IOException e) {
			System.err.println("[pearlfinder] Could not save settings: " + e);
		}
	}
}
