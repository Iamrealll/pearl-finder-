package com.pearlfinder;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PearlFinder implements ClientModInitializer {
	private static final int MAX_TICKS = 200;
	/** How long a landing marker stays after the pearl is gone (5 seconds). */
	private static final int LINGER_TICKS = 100;

	private final Map<Integer, Trace> traces = new HashMap<>();
	private boolean disabledByServer = false;
	private Object lastLevel = null;
	private int clock = 0;
	private KeyMapping menuKey;

	private static class Trace {
		List<Vec3> path;
		List<Vec3> flown; // where the pearl has already been
		Vec3 landing; // null if no landing spot was found
		int lastSeen;
	}

	@Override
	public void onInitializeClient() {
		Settings.load();
		menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.pearlfinder.menu",
				InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O,
				KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pearlfinder", "main"))));
		PayloadTypeRegistry.playS2C().register(OptOutPayload.TYPE, OptOutPayload.CODEC);
		ClientPlayNetworking.registerGlobalReceiver(OptOutPayload.TYPE, (payload, context) -> {
			disabledByServer = true;
			traces.clear();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			disabledByServer = false;
			traces.clear();
		});
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private void tick(Minecraft client) {
		while (menuKey.consumeClick()) client.setScreen(new ColorScreen());
		if (client.level == null || client.player == null || disabledByServer || client.isPaused()) return;

		// Forget old markers after changing dimension.
		if (client.level != lastLevel) {
			traces.clear();
			lastLevel = client.level;
		}
		if (!Settings.enabled) {
			traces.clear();
			return;
		}
		clock++;

		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity.getType() != EntityType.ENDER_PEARL) continue;
			Trace trace = predict(client, entity);
			trace.lastSeen = clock;
			Trace old = traces.get(entity.getId());
			trace.flown = old == null ? new ArrayList<>() : old.flown;
			trace.flown.add(entity.position());
			traces.put(entity.getId(), trace);
			aura(client, entity.position().add(0, entity.getBbHeight() / 2.0, 0));
		}
		traces.values().removeIf(t -> clock - t.lastSeen > LINGER_TICKS);

		for (Trace t : traces.values()) {
			// Full strength in flight, then a slow fade once the pearl is gone.
			float fade = 1.0f - (clock - t.lastSeen) / (float) LINGER_TICKS;
			List<Vec3> full = new ArrayList<>(t.flown);
			full.addAll(t.path);
			drawLine(client, full, fade);
			if (t.landing == null) continue;
			drawLine(client, List.of(t.landing, t.landing.add(0, 4, 0)), 1.0f);
		}
	}

	/** Glossy line with a soft glow around it. fade goes from 1 (solid) to 0 (gone). */
	private void drawLine(Minecraft client, List<Vec3> path, float fade) {
		int rgb = Settings.lineColor;
		try (var ignored = client.collectPerTickGizmos()) {
			for (int i = 1; i < path.size(); i++) {
				Vec3 a = path.get(i - 1);
				Vec3 b = path.get(i);
				Gizmos.line(a, b, argb(0x14, fade, rgb), 22.0f);
				Gizmos.line(a, b, argb(0x24, fade, rgb), 15.0f);
				Gizmos.line(a, b, argb(0x48, fade, rgb), 9.0f);
				Gizmos.line(a, b, argb(0xFF, fade, rgb), 4.0f);
				Gizmos.line(a, b, argb(0xD0, fade, 0xFFFFFF), 1.2f);
			}
		}
	}

	private static int argb(int alpha, float fade, int rgb) {
		return (Math.max(0, (int) (alpha * fade)) << 24) | rgb;
	}

	/** Smooth glow. Nebula style: faint discs stacked from a wide blue edge to a pale core. */
	private void aura(Minecraft client, Vec3 center) {
		Vec3 view = center.subtract(client.player.getEyePosition()).normalize();
		Vec3 side = view.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 up = side.cross(view).normalize();

		try (var ignored = client.collectPerTickGizmos()) {
			if (!Settings.nebula) {
				glow(center, side, up, Settings.auraColor, 0.9);
				glow(center, side, up, Settings.auraColor, 0.4);
				return;
			}
			glow(center, side, up, 0x1E4FC4, 1.2);
			// Two off-center clouds drift around so the shape is not a plain circle.
			double drift = clock * 0.12;
			Vec3 offset = side.scale(Math.cos(drift) * 0.25).add(up.scale(Math.sin(drift) * 0.18));
			glow(center.add(offset), side, up, 0x8B55E8, 0.8);
			glow(center.subtract(offset), side, up, 0xF47BEF, 0.6);
			glow(center, side, up, 0xFFE6FF, 0.3);
		}

	}

	/** Each smaller disc adds a little more color, which makes a soft falloff. */
	private void glow(Vec3 center, Vec3 side, Vec3 up, int rgb, double radius) {
		int layers = 10;
		int segments = 24;
		for (int layer = layers; layer >= 1; layer--) {
			double r = radius * layer / layers;
			GizmoStyle style = GizmoStyle.fill(0x10000000 | rgb);
			for (int i = 0; i < segments; i += 2) {
				Gizmos.rect(center,
						rim(center, side, up, r, i, segments),
						rim(center, side, up, r, i + 1, segments),
						rim(center, side, up, r, i + 2, segments),
						style);
			}
		}
	}

	private static Vec3 rim(Vec3 center, Vec3 side, Vec3 up, double r, int i, int segments) {
		double angle = i * Math.PI * 2 / segments;
		return center.add(side.scale(Math.cos(angle) * r)).add(up.scale(Math.sin(angle) * r));
	}

	/** Repeats the pearl's physics: gravity, then drag, then movement. */
	private Trace predict(Minecraft client, Entity pearl) {
		Trace trace = new Trace();
		trace.path = new ArrayList<>();
		trace.path.add(pearl.position());
		Vec3 pos = pearl.position();
		Vec3 velocity = pearl.getDeltaMovement();

		for (int i = 1; i <= MAX_TICKS; i++) {
			boolean inWater = client.level.getFluidState(BlockPos.containing(pos)).is(FluidTags.WATER);
			velocity = velocity.add(0, -0.03, 0).scale(inWater ? 0.8 : 0.99);
			Vec3 next = pos.add(velocity);

			// Stop rather than guess through chunks that are not loaded.
			if (!client.level.hasChunkAt(BlockPos.containing(next))) break;

			HitResult hit = client.level.clip(new ClipContext(
					pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pearl));
			if (hit.getType() != HitResult.Type.MISS) {
				trace.landing = hit.getLocation();
				trace.path.add(hit.getLocation());
				break;
			}
			pos = next;
			trace.path.add(pos);
			if (pos.y < client.level.getMinY() - 64) break;
		}
		return trace;
	}
}
