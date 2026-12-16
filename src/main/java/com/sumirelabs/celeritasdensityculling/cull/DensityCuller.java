package com.sumirelabs.celeritasdensityculling.cull;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

/**
 * The client side of the culling: every few ticks it collects the entities that may be hidden and asks
 * {@link DensityPlan} which ones to hide; the render mixin (RenderManagerMixin) then skips those.
 * Everything runs on the client (render) thread.
 */
public final class DensityCuller {
    public static final String CONFIG_FILE = CeleritasDensityCulling.MOD_ID + ".properties";

    private static final DensityPlan PLAN = new DensityPlan();
    /** Entity ids by class: 1.12 has no EntityType, an entity's registry name comes from its class. */
    private static final Map<Class<? extends Entity>, String> TYPE_IDS = new HashMap<>();
    private static volatile IntHashSet hidden = new IntHashSet();
    private static CullConfig config = CullConfig.DEFAULTS;
    private static Path configPath;
    private static long configStamp = Long.MIN_VALUE;
    private static int ticks, lastCandidates;

    /** Per-type counts of entities the game actually decided to draw (debugging only; see {@link #counting}). */
    private static volatile boolean counting;
    private static Map<String, Integer> drawing = new HashMap<>(), drawn = Map.of();

    private DensityCuller() {
    }

    public static void init(Path configDir) {
        configPath = configDir.resolve(CONFIG_FILE);
        reloadIfChanged(true, "loaded");
    }

    /** Client tick (MinecraftMixin). */
    public static void tick(Minecraft mc) {
        ticks++;
        if (ticks % 20 == 0) reloadIfChanged(false, "reloaded");
        if (mc.world == null || mc.getRenderViewEntity() == null) {
            hidden = new IntHashSet();
            return;
        }
        if (ticks % config.updateTicks() != 0) return;

        Entity camera = mc.getRenderViewEntity();
        // every entity the client world tracks: what entitiesForRendering() is on later versions
        List<Entity> entities = mc.world.loadedEntityList;
        List<DensityPlan.Candidate> candidates = new ArrayList<>();
        for (int i = 0, n = entities.size(); i < n; i++) {
            Entity e = entities.get(i);
            if (!eligible(e, camera)) continue;
            UUID u = e.getUniqueID();
            String group = config.perType() ? typeId(e) : "";
            candidates.add(new DensityPlan.Candidate(e.getEntityId(), e.posX, e.posY, e.posZ, group,
                DensityPlan.rank(u.getMostSignificantBits(), u.getLeastSignificantBits())));
        }
        lastCandidates = candidates.size();
        hidden = PLAN.compute(candidates, camera.posX, camera.posY, camera.posZ, config);
        if (config.debug() && ticks % 100 == 0) {
            CeleritasDensityCulling.LOG.info("hiding {} of {} cullable entities ({} crowded groups of {})", hidden.size(), lastCandidates,
                PLAN.lastCrowdedGroups(), PLAN.lastGroups());
        }
    }

    /** Render thread, once per entity per frame (RenderManagerMixin). */
    public static boolean isHidden(Entity entity) {
        return hidden.contains(entity.getEntityId());
    }

    private static boolean eligible(Entity e, Entity camera) {
        if (e == camera || e instanceof EntityPlayer || e.isDead) return false;
        if (config.onlyLiving() && !(e instanceof EntityLivingBase)) return false;
        if (config.keepNamed() && e.hasCustomName()) return false;
        // a rider or its mount alone would look broken
        if (e.isRiding() || e.isBeingRidden()) return false;
        return !config.excluded().contains(typeId(e));
    }

    /**
     * The entity's registry name ("minecraft:cow"). Entities without one (none that can be culled in practice: players,
     * lightning, unregistered mod entities) are grouped by their class name, so they still never share a group with
     * other kinds; such a name can't be excluded by id, as it isn't one.
     */
    private static String typeId(Entity e) {
        return TYPE_IDS.computeIfAbsent(e.getClass(), c -> {
            ResourceLocation key = EntityList.getKey(c);
            return key != null ? key.toString() : c.getName();
        });
    }

    private static void reloadIfChanged(boolean force, String what) {
        if (configPath == null) return;
        try {
            long stamp = Files.exists(configPath) ? Files.getLastModifiedTime(configPath).toMillis() : Long.MIN_VALUE + 1;
            if (!force && stamp == configStamp) return;
            boolean wasEnabled = config.enabled();
            CullConfig.Parsed parsed = CullConfig.load(configPath);
            for (String problem : parsed.problems()) CeleritasDensityCulling.LOG.warn("{}: {}", CONFIG_FILE, problem);
            config = parsed.config();
            configStamp = Files.exists(configPath) ? Files.getLastModifiedTime(configPath).toMillis() : stamp;
            CeleritasDensityCulling.LOG.info("{} {}: tiers {}, per type {}", CONFIG_FILE, what, config.tiers(), config.perType());
            if (wasEnabled != config.enabled()) hidden = new IntHashSet();
            ticks = -1; // recompute on the next tick
        } catch (Exception e) {
            CeleritasDensityCulling.LOG.warn("{}: cannot read ({}), keeping the current settings", CONFIG_FILE, e.toString());
        }
    }

    /**
     * Writes [values] (setting name to value, as in the file) into the settings file, keeping its comments and other
     * lines, and applies the result right away. For settings screens (compat/celeritas).
     */
    public static void save(Map<String, String> values) {
        if (configPath == null || values.isEmpty()) return;
        try {
            String text = Files.exists(configPath) ? Files.readString(configPath, StandardCharsets.UTF_8) : CullConfig.defaultFile();
            Files.writeString(configPath, CullConfig.withValues(text, values), StandardCharsets.UTF_8);
        } catch (Exception e) {
            CeleritasDensityCulling.LOG.warn("{}: cannot save ({}), keeping the current settings", CONFIG_FILE, e.toString());
            return;
        }
        reloadIfChanged(true, "saved");
    }

    // --- for settings screens and debugging ---

    public static CullConfig config() {
        return config;
    }

    /** Turns the culling on or off until the config file is next reloaded. */
    public static void setEnabled(boolean on) {
        config = config.withEnabled(on);
        if (!on) hidden = new IntHashSet();
        ticks = -1; // recompute on the next tick
    }

    public static int[] hiddenIds() {
        return hidden.sorted();
    }

    public static void setCounting(boolean on) {
        counting = on;
    }

    public static boolean counting() {
        return counting;
    }

    /** The render gate said yes to [entity] (counted only while {@link #counting}). */
    public static void countDrawn(Entity entity) {
        drawing.merge(typeId(entity), 1, Integer::sum);
    }

    /** End of a frame: the finished frame's counts become readable. */
    public static void endFrame() {
        if (!counting) return;
        drawn = drawing;
        drawing = new HashMap<>();
    }

    /** How many entities of [typeId] the last whole frame drew. */
    public static int drawnLastFrame(String typeId) {
        return drawn.getOrDefault(typeId, 0);
    }
}
