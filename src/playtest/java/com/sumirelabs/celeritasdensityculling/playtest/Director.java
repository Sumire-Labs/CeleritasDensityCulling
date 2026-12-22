package com.sumirelabs.celeritasdensityculling.playtest;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig;
import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.command.CommandException;
import net.minecraft.command.EntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.Display;

/**
 * Runs a playtest script in the real client: from the main menu it creates a fresh superflat world ("playtest", floor
 * at y 3, so players stand at y 4), queues the script's steps and runs them tick by tick, writes
 * {@code playtest/<script>.txt} into the run folder and quits the game. Scripts:
 * <ul>
 * <li>{@code pens}: the original mod's dev/playtest/client/pens.txt with the same expected counts: two pens of 20
 *     animals seen from 0, 16+ and 32+ blocks; the hidden ones stay the same while the animals wander.
 * <li>{@code page}: the original's dev/playtest/client/sodium.txt on the Celeritas settings page (needs Celeritas,
 *     so the obfuscated run), with screenshots of the page and the excluded entities screen.
 * <li>{@code screen}: the same checks as page on the settings screen without Celeritas, by clicking its buttons, and
 *     the ways to open it (the mod list's Config button; the vanilla video settings when Celeritas isn't installed).
 * <li>{@code extra}: the page in Celeritas Extra's new (RSO-style) video settings screen, clicked through like a
 *     player would (needs Celeritas and Celeritas Extra in the obfuscated run: {@code -Pobf_extra_mods=<jar>}).
 * <li>{@code fork}: on whatever has the celeritas id, possibly a fork with another settings API (Pintonium, on
 *     Cleanroom): the page is offered through the matching API and the video settings open and close; on Pintonium
 *     its page is also shown, edited and applied there. Then pens.
 * <li>{@code actinium}: on Actinium (Cleanroom): the page is offered to Actinium's video settings, shown, edited and
 *     applied there. Then pens.
 * <li>{@code all}: pens and screen, then page when Celeritas is installed.
 * <li>{@code perf}: frame times on a 2,560 animal farm (64 pens of 40, no AI) from two views, in OFF, HIGH and LOW,
 *     twice. {@code baseline}: the same with the mod's mixins not applied (as if it were not installed).
 * <li>{@code showcase}: the farm from both views in OFF, HIGH and LOW, each measured and then screenshotted without
 *     the HUD, for comparison images.
 * <li>{@code profile}: the farm in HIGH for 30 s between {@link #profileStart()} and {@link #profileStop()}, for a
 *     profiler's method triggers (e.g. JProfiler: start and stop CPU recording on these two methods).
 * </ul>
 */
public final class Director implements Script {
    private static final String WORLD = "playtest";
    private static final String[] FARM_TYPES = {"cow", "sheep", "pig"};
    /** The mod id of both Entity Culling mods for 1.12.2 (tr7zw's and Meldexun's). */
    private static final String ENTITY_CULLING = "entityculling";

    private final String script;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final ArrayDeque<Runnable> steps = new ArrayDeque<>();
    private final List<String> lines = new ArrayList<>();
    private int waitTicks, menuTicks, worldTicks, failures, checks;
    private boolean launched, started, done;
    private int[] snapshot;

    // frame timing (perf)
    private boolean measuring;
    private long lastFrame;
    private final long[] frames = new long[1 << 17];
    private int frameCount;
    private long drawnSum;
    private Map<String, Integer> drawing = new HashMap<>(), drawnLast = new HashMap<>();

    Director(String script) {
        this.script = script;
    }

    // --- driving the game ---

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || done) return;
        if (!launched) {
            if (mc.currentScreen instanceof GuiMainMenu && ++menuTicks > 40) launch();
            return;
        }
        if (!started) {
            if (mc.world != null && mc.player != null && mc.currentScreen == null && ++worldTicks > 60) {
                started = true;
                buildScript();
            }
            return;
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        try {
            while (waitTicks == 0 && !steps.isEmpty()) steps.poll().run();
        } catch (RuntimeException | LinkageError ex) {
            CeleritasDensityCulling.LOG.error("[playtest] step failed", ex);
            check("step", false, ex.toString());
            steps.clear();
            finish();
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        long now = System.nanoTime();
        drawnLast = drawing;
        drawing = new HashMap<>();
        if (measuring) {
            if (lastFrame != 0 && frameCount < frames.length) frames[frameCount++] = now - lastFrame;
            for (String t : FARM_TYPES) drawnSum += drawn(t);
        }
        lastFrame = now;
    }

    /**
     * What is really drawn: a living entity's renderer posts this right before it draws the model, whichever loop
     * asked it to (vanilla's, Celeritas's, or RenderLib's, which Meldexun's Entity Culling uses), and only when no
     * other mod (e.g. tr7zw's Entity Culling) skipped it before. The mod's own count at its render gate
     * ({@link DensityCuller#drawnLastFrame}) only sees the loops that ask that gate.
     */
    @SubscribeEvent
    public void onRenderLiving(RenderLivingEvent.Pre<?> e) {
        ResourceLocation id = EntityList.getKey(e.getEntity());
        if (id != null) drawing.merge(id.toString(), 1, Integer::sum);
    }

    /** Entities of minecraft:[type] drawn in the last whole frame. */
    private int drawn(String type) {
        return drawnLast.getOrDefault("minecraft:" + type, 0);
    }

    private void launch() {
        launched = true;
        // the same settings every run (not saved to options.txt): no frame cap, no pausing when the window loses focus
        mc.gameSettings.pauseOnLostFocus = false;
        mc.gameSettings.limitFramerate = 260;
        mc.gameSettings.enableVsync = false;
        Display.setVSyncEnabled(false);
        mc.gameSettings.renderDistanceChunks = 12;
        mc.gameSettings.setSoundLevel(SoundCategory.MASTER, 0);
        mc.getSaveLoader().deleteWorldDirectory(WORLD);
        WorldSettings settings = new WorldSettings(0L, GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands();
        settings.setGeneratorOptions("3;minecraft:bedrock,2*minecraft:dirt,minecraft:grass;1;"); // no structures
        log("script " + script + ", Celeritas " + (Loader.isModLoaded(CeleritasDensityCulling.CELERITAS) ? "installed" : "not installed")
            + ", Entity Culling " + (Loader.isModLoaded(ENTITY_CULLING)
                ? Loader.instance().getIndexedModList().get(ENTITY_CULLING).getVersion() + " (" + Loader.instance().getIndexedModList().get(ENTITY_CULLING).getSource().getName() + ")"
                : "not installed")
            + ", mod mixins " + (Boolean.getBoolean("celeritas_density_culling.playtest.nohooks") ? "not applied" : "applied"));
        mc.launchIntegratedServer(WORLD, WORLD, settings);
    }

    private void buildScript() {
        cmd("gamerule doDaylightCycle false");
        cmd("gamerule doMobSpawning false");
        cmd("gamerule doWeatherCycle false");
        cmd("time set 6000");
        cmd("weather clear");
        cmd("difficulty peaceful");
        cmd("kill @e[type=!player]");
        step(() -> DensityCuller.setCounting(true));
        mode(CullConfig.Mode.HIGH);
        boolean celeritas = Loader.isModLoaded(CeleritasDensityCulling.CELERITAS);
        switch (script) {
            case "all":
                pens();
                screen();
                if (celeritas) page();
                else log("SKIP page: Celeritas is not installed (it is in the obfuscated run, runObfClient)");
                break;
            case "pens":
                pens();
                break;
            case "screen":
                screen();
                break;
            case "fork":
                if (celeritas) com.sumirelabs.celeritasdensityculling.compat.celeritas.CeleritasForkPlaytest.queue(this);
                else check("fork", false, "needs a mod with the celeritas id (Celeritas or a fork such as Pintonium)");
                pens();
                break;
            case "actinium":
                if (Loader.isModLoaded(CeleritasDensityCulling.ACTINIUM)) com.sumirelabs.celeritasdensityculling.compat.actinium.ActiniumPlaytest.queue(this);
                else check("actinium", false, "needs Actinium (Cleanroom only)");
                pens();
                break;
            case "extra":
                if (celeritas && Loader.isModLoaded(com.sumirelabs.celeritasdensityculling.compat.celeritas.CeleritasExtraGuiPlaytest.CELERITAS_EXTRA)) {
                    com.sumirelabs.celeritasdensityculling.compat.celeritas.CeleritasExtraGuiPlaytest.queue(this);
                } else {
                    check("extra", false, "needs Celeritas and Celeritas Extra: runObfClient -Pobf_extra_mods=<Celeritas Extra jar>");
                }
                break;
            case "page":
                if (celeritas) page();
                else check("page", false, "needs Celeritas: run runObfClient");
                break;
            case "perf":
            case "baseline":
                farm();
                for (int round = 1; round <= 2; round++) {
                    for (boolean inside : new boolean[] {true, false}) {
                        farmView(inside);
                        for (CullConfig.Mode m : new CullConfig.Mode[] {CullConfig.Mode.OFF, CullConfig.Mode.HIGH, CullConfig.Mode.LOW}) {
                            mode(m);
                            measure("round " + round + " " + (inside ? "inside" : "edge") + " " + m, 60, 300);
                        }
                    }
                }
                break;
            case "showcase":
                farm();
                for (boolean inside : new boolean[] {true, false}) {
                    farmView(inside);
                    for (CullConfig.Mode m : new CullConfig.Mode[] {CullConfig.Mode.OFF, CullConfig.Mode.HIGH, CullConfig.Mode.LOW}) {
                        String name = "showcase_" + (inside ? "inside" : "edge") + "_" + m.name().toLowerCase(Locale.ROOT);
                        mode(m);
                        step(() -> mc.gameSettings.hideGUI = true); // as F1: the farm only
                        measure(name, 60, 300);
                        step(() -> screenshot(name));
                        step(() -> mc.gameSettings.hideGUI = false);
                    }
                }
                break;
            case "profile":
                farm();
                farmView(true);
                waitTicks(200);
                step(Director::profileStart);
                waitTicks(600);
                step(Director::profileStop);
                break;
            default:
                check("script", false, "unknown script " + script);
        }
        mode(CullConfig.Mode.HIGH); // leave the settings at their defaults
        step(this::finish);
    }

    // --- Script ---

    @Override
    public void step(Runnable r) {
        steps.add(r);
    }

    @Override
    public void waitTicks(int ticks) {
        step(() -> waitTicks = ticks);
    }

    @Override
    public void check(String label, boolean ok, String detail) {
        checks++;
        if (!ok) failures++;
        log((ok ? "PASS " : "FAIL ") + label + ": " + detail);
    }

    @Override
    public void log(String line) {
        CeleritasDensityCulling.LOG.info("[playtest] {}", line);
        lines.add(line);
    }

    @Override
    public void screenshot(String name) {
        ScreenShotHelper.saveScreenshot(mc.gameDir, "playtest_" + name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        log("screenshot screenshots/playtest_" + name + ".png");
    }

    @Override
    public Minecraft mc() {
        return mc;
    }

    // --- building blocks ---

    /** A command as the integrated server itself runs it (full permissions, no chat). */
    private void cmd(String command) {
        step(() -> {
            IntegratedServer s = mc.getIntegratedServer();
            s.addScheduledTask(() -> s.getCommandManager().executeCommand(s, command));
        });
    }

    private void fly(boolean on) {
        step(() -> {
            mc.player.capabilities.isFlying = on;
            mc.player.sendPlayerAbilities();
        });
    }

    /** Sets the mode through the settings file, as the settings page does. */
    private void mode(CullConfig.Mode m) {
        step(() -> {
            CullConfig c = DensityCuller.config();
            DensityCuller.save(c.changesTo(c.withMode(m)));
        });
    }

    /** The last whole frame drew exactly [want] entities of [type] (after the culling and every other check). */
    private void rendered(String label, String type, int want) {
        step(() -> {
            int got = drawn(type);
            check(label, got == want, "drew " + got + " " + type + ", expected " + want + " (render gate passed "
                + DensityCuller.drawnLastFrame("minecraft:" + type) + ", hidden in total: " + DensityCuller.hiddenIds().length + ")");
        });
    }

    /** Like {@link #rendered}, but for a change other mods apply in their own time: waits up to [maxTicks] for it. */
    private void renderedWithin(String label, String type, int want, int maxTicks) {
        waitTicks(20);
        int[] waited = {20};
        Runnable[] poll = new Runnable[1];
        poll[0] = () -> {
            int got = drawn(type);
            if (got != want && waited[0] < maxTicks) {
                waited[0] += 10;
                waitTicks = 10;
                steps.addFirst(poll[0]);
                return;
            }
            check(label, got == want, "drew " + got + " " + type + ", expected " + want + " after " + waited[0] + " ticks (render gate passed "
                + DensityCuller.drawnLastFrame("minecraft:" + type) + ", hidden in total: " + DensityCuller.hiddenIds().length + ")");
        };
        step(poll[0]);
    }

    /** [want] entities match [selector] on the server. */
    private void count(String label, String selector, int want) {
        step(() -> {
            IntegratedServer s = mc.getIntegratedServer();
            s.addScheduledTask(() -> {
                int got;
                try {
                    got = EntitySelector.matchEntities(s, selector, Entity.class).size();
                } catch (CommandException ex) {
                    got = -1;
                }
                int found = got;
                mc.addScheduledTask(() -> check(label, found == want, found + " match " + selector + ", expected " + want));
            });
        });
        waitTicks(2); // the answer comes back from the server thread
    }

    private void hiddenUnchanged(String label) {
        step(() -> check(label, Arrays.equals(snapshot, DensityCuller.hiddenIds()),
            "was " + Arrays.toString(snapshot) + ", now " + Arrays.toString(DensityCuller.hiddenIds())));
    }

    // --- pens: the original's dev/playtest/client/pens.txt (y -60 there is y 4 here) ---

    private void pens() {
        fly(false);
        // between the pens, so both are loaded
        cmd("tp @a 32 4 40 0 0");
        waitTicks(40);
        // 20 sheep in a fenced pen at x 0..7, z 48..55 (section x 0), 20 cows at x 64..71 (section x 4)
        cmd("fill 0 4 48 7 4 55 minecraft:fence");
        cmd("fill 1 4 49 6 4 54 minecraft:air");
        for (int z = 0; z < 4; z++) for (int x = 0; x < 5; x++) cmd(String.format(Locale.ROOT, "summon minecraft:sheep %.1f 4 %.1f", 1.5 + x, 49.5 + z));
        cmd("fill 64 4 48 71 4 55 minecraft:fence");
        cmd("fill 65 4 49 70 4 54 minecraft:air");
        for (int z = 0; z < 4; z++) for (int x = 0; x < 5; x++) cmd(String.format(Locale.ROOT, "summon minecraft:cow %.1f 4 %.1f", 65.5 + x, 49.5 + z));
        waitTicks(20);
        count("sheep in pen", "@e[type=minecraft:sheep,x=0,y=3,z=48,dx=8,dy=4,dz=8]", 20);
        count("cows in pen", "@e[type=minecraft:cow,x=64,y=3,z=48,dx=8,dy=4,dz=8]", 20);

        // sheep, looking east at the pen; neighbouring section: nothing culled
        cmd("tp @a -12 4 52.5 -90 8");
        waitTicks(60);
        rendered("sheep, neighbouring section", "sheep", 20);
        step(() -> screenshot("pens_1_sheep_near_all"));
        // one section in between: 16+ blocks, 8 drawn
        cmd("tp @a -24 4 52.5 -90 5");
        waitTicks(40);
        rendered("sheep, 16+ blocks", "sheep", 8);
        step(() -> screenshot("pens_2_sheep_tier16_eight"));
        step(() -> {
            snapshot = DensityCuller.hiddenIds();
            log(snapshot.length + " entities hidden: " + Arrays.toString(snapshot));
        });
        // the sheep keep wandering for 5 seconds: the same ones must stay hidden
        waitTicks(100);
        hiddenUnchanged("hidden unchanged while wandering");
        // walking around inside the same section changes nothing either
        cmd("tp @a -19 4 54.5 -90 5");
        waitTicks(20);
        hiddenUnchanged("hidden unchanged after moving in the section");
        rendered("sheep, 16+ blocks after moving", "sheep", 8);
        // two sections in between: 32+ blocks, 4 drawn
        cmd("tp @a -40 4 52.5 -90 3");
        waitTicks(40);
        rendered("sheep, 32+ blocks", "sheep", 4);
        step(() -> screenshot("pens_3_sheep_tier32_four"));
        // the same view without culling, for comparison
        step(() -> DensityCuller.setEnabled(false));
        waitTicks(10);
        rendered("sheep, 32+ blocks, culling off", "sheep", 20);
        step(() -> screenshot("pens_4_sheep_tier32_culling_off"));
        step(() -> DensityCuller.setEnabled(true));
        waitTicks(10);
        rendered("sheep, 32+ blocks, culling on again", "sheep", 4);

        // cows, looking west at the pen
        cmd("tp @a 84 4 52.5 90 8");
        waitTicks(60);
        rendered("cows, neighbouring section", "cow", 20);
        cmd("tp @a 100 4 52.5 90 5");
        waitTicks(40);
        rendered("cows, 16+ blocks", "cow", 8);
        cmd("tp @a 116 4 52.5 90 3");
        waitTicks(40);
        rendered("cows, 32+ blocks", "cow", 4);

        if (Loader.isModLoaded(ENTITY_CULLING)) {
            // Entity Culling (tr7zw's or Meldexun's; both use this mod id) still hides what is behind a wall
            cmd("tp @a -40 4 52.5 -90 3");
            cmd("fill -30 4 40 -30 14 65 minecraft:stone");
            renderedWithin("sheep behind a wall, with Entity Culling", "sheep", 0, 200);
            step(() -> screenshot("pens_5_sheep_behind_wall"));
            // how soon they show again depends on the renderer (Nothirium rebuilds the sections later, for one)
            cmd("fill -30 4 40 -30 14 65 minecraft:air");
            renderedWithin("sheep, 32+ blocks, wall gone again", "sheep", 4, 200);
        }
        step(() -> check("config loaded", DensityCuller.config().mode() == CullConfig.Mode.HIGH, "mode " + DensityCuller.config().mode()));
    }

    // --- page: the original's dev/playtest/client/sodium.txt ---

    private void page() {
        com.sumirelabs.celeritasdensityculling.compat.celeritas.CeleritasPagePlaytest.queue(this);
    }

    // --- screen: the same on the settings screen without Celeritas, and the ways to open it ---

    private void screen() {
        com.sumirelabs.celeritasdensityculling.client.gui.SettingsScreenPlaytest.queue(this);
    }

    // --- perf: the farm ---

    /** 64 pens (8 x 8 sections, one pen per section) of 40 animals each, no AI: 2,560 entities, x -64..63, z 128..255. */
    private void farm() {
        fly(true);
        cmd("tp @a 0.5 12 192.5 0 25");
        waitTicks(80);
        int pen = 0;
        for (int sz = 8; sz < 16; sz++) {
            for (int sx = -4; sx < 4; sx++, pen++) {
                int x0 = sx * 16 + 3, z0 = sz * 16 + 3;
                cmd("fill " + x0 + " 4 " + z0 + " " + (x0 + 9) + " 4 " + (z0 + 9) + " minecraft:fence");
                cmd("fill " + (x0 + 1) + " 4 " + (z0 + 1) + " " + (x0 + 8) + " 4 " + (z0 + 8) + " minecraft:air");
                String type = FARM_TYPES[pen % FARM_TYPES.length];
                for (int i = 0; i < 40; i++) {
                    double x = x0 + 1.5 + (i % 8), z = z0 + 1.5 + (i / 8) * 1.6;
                    cmd(String.format(Locale.ROOT, "summon minecraft:%s %.2f 4 %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b}", type, x, z));
                }
            }
        }
        waitTicks(100);
        count("farm entities", "@e[type=!player,x=-64,y=0,z=128,dx=128,dy=16,dz=128]", 2560);
    }

    private void farmView(boolean inside) {
        fly(true);
        if (inside) cmd("tp @a 0.5 12 192.5 0 25"); // in the middle of the farm, looking south over half of it
        else cmd("tp @a 0.5 20 110.5 0 15"); // north of the farm, looking over it
        waitTicks(60);
    }

    private void measure(String label, int settleTicks, int ticks) {
        waitTicks(settleTicks);
        step(() -> {
            frameCount = 0;
            drawnSum = 0;
            measuring = true;
        });
        waitTicks(ticks);
        step(() -> {
            measuring = false;
            long[] f = Arrays.copyOf(frames, frameCount);
            Arrays.sort(f);
            double mean = Arrays.stream(f).average().orElse(0) / 1e6;
            log(String.format(Locale.ROOT, "PERF %-22s frames=%d fps=%.1f mean=%.2fms p50=%.2fms p95=%.2fms p99=%.2fms drawn/frame=%.0f hidden=%d entities=%d",
                label, f.length, 1000 / mean, mean, f[f.length / 2] / 1e6, f[(int) (f.length * 0.95)] / 1e6, f[(int) (f.length * 0.99)] / 1e6,
                (double) drawnSum / Math.max(1, frameCount), DensityCuller.hiddenIds().length, mc.world.loadedEntityList.size()));
        });
    }

    /** Profiler hook: start recording here (e.g. a JProfiler method trigger). */
    public static void profileStart() {
        CeleritasDensityCulling.LOG.info("[playtest] profile window start");
    }

    /** Profiler hook: stop recording here. */
    public static void profileStop() {
        CeleritasDensityCulling.LOG.info("[playtest] profile window stop");
    }

    private void finish() {
        done = true;
        log("CHECKS " + (checks - failures) + "/" + checks + " passed");
        try {
            Path out = mc.gameDir.toPath().resolve("playtest").resolve(script + ".txt");
            Files.createDirectories(out.getParent());
            Files.write(out, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            CeleritasDensityCulling.LOG.warn("[playtest] cannot write the results", e);
        }
        mc.shutdown();
    }
}
