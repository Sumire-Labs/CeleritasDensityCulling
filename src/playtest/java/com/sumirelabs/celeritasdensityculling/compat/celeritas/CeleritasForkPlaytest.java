package com.sumirelabs.celeritasdensityculling.compat.celeritas;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import com.sumirelabs.celeritasdensityculling.client.gui.SettingsDraft;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import com.sumirelabs.celeritasdensityculling.playtest.Script;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

/**
 * The video settings of whatever mod has the {@code celeritas} id, which may be a fork with another settings API:
 * the page is offered through Celeritas's API or, on Pintonium, through Pintonium's, and opening the video settings
 * works either way. On Pintonium the page is then shown, edited and applied through Pintonium's own screen and
 * options (by reflection: this source set is compiled against Celeritas, whose classes have the same names), and
 * the edits are undone the same way. The culling itself is checked by the pens script.
 */
public final class CeleritasForkPlaytest {
    private static final String SCREEN = "org.taumc.celeritas.impl.gui.CeleritasVideoOptionsScreen";
    private static final List<String> ROWS = List.of("mode", "per_type", "only_living", "keep_named", "excluded_entities", "boundary_margin");

    private CeleritasForkPlaytest() {
    }

    public static void queue(Script s) {
        s.step(() -> {
            ModContainer c = Loader.instance().getIndexedModList().get(CeleritasDensityCulling.CELERITAS);
            String problem = CeleritasApiCheck.problem(CeleritasCompat.class.getClassLoader());
            s.log("celeritas id: " + c.getName() + " " + c.getVersion() + " (" + c.getSource().getName() + "), Celeritas's settings API "
                + (problem == null ? "matches" : "differs: " + problem));
            String expected = problem == null ? "Celeritas" : "Pintonium".equals(c.getName()) ? "Pintonium" : null;
            s.check("page offered through the matching API", CeleritasCompat.pageOffered() && Objects.equals(CeleritasCompat.pageApi(), expected),
                "page " + (CeleritasCompat.pageOffered() ? "offered through " + CeleritasCompat.pageApi() : "left out") + ", expected " + expected);
        });

        // the video settings screen, held open for a while: it builds its pages when opened and draws them every frame
        s.step(() -> {
            try {
                s.mc().displayGuiScreen((GuiScreen) Class.forName(SCREEN).getConstructor(GuiScreen.class).newInstance((Object) null));
            } catch (ReflectiveOperationException e) {
                s.check("open video settings", false, e.toString());
            }
        });
        s.waitTicks(40);
        s.step(() -> s.check("video settings open", isOpen(s), "screen " + screenName(s)));
        s.step(() -> s.screenshot("fork_video_settings"));
        if ("Pintonium".equals(CeleritasCompat.pageApi())) pintoniumPage(s);
        s.step(() -> s.mc().displayGuiScreen(null));
        s.waitTicks(10);
        s.step(() -> s.check("video settings closed", s.mc().currentScreen == null, "screen " + screenName(s)));
    }

    private static void pintoniumPage(Script s) {
        Map<String, Object> options = new LinkedHashMap<>();
        Object[] page = new Object[1];
        CullConfig[] before = new CullConfig[1];
        s.step(() -> {
            try {
                for (Object p : (List<?>) field(s.mc().currentScreen, "pages")) {
                    if (CeleritasDensityCulling.MOD_ID.equals(call(call(p, "getId"), "getModId"))) page[0] = p;
                }
                if (page[0] != null) {
                    for (Object o : (List<?>) call(page[0], "getOptions")) options.put((String) call(call(o, "getId"), "getPath"), o);
                }
                s.check("Pintonium page in the video settings", page[0] != null && options.keySet().equals(new LinkedHashSet<>(ROWS)),
                    page[0] == null ? "no page with the mod's id" : "rows " + options.keySet());
            } catch (ReflectiveOperationException e) {
                s.check("Pintonium page in the video settings", false, e.toString());
            }
        });
        // select the page's tab: the screen keeps the selected tab in a static field across rebuilds
        s.step(() -> {
            if (page[0] == null) return;
            try {
                Field selected = Class.forName(SCREEN).getDeclaredField("tabFrameSelectedTab");
                selected.setAccessible(true);
                @SuppressWarnings("unchecked") AtomicReference<Object> tab = (AtomicReference<Object>) selected.get(null);
                tab.set(call(page[0], "getName"));
                call(s.mc().currentScreen, "rebuildUI");
            } catch (ReflectiveOperationException e) {
                s.check("select the page", false, e.toString());
            }
        });
        s.waitTicks(20);
        s.step(() -> s.check("video settings still open on the page", isOpen(s), "screen " + screenName(s)));
        s.step(() -> s.screenshot("fork_pintonium_page"));

        // edit three settings through the page's options and Apply, as the screen's own controls would
        s.step(() -> {
            if (page[0] == null) return;
            before[0] = DensityCuller.config();
            CullConfig c = before[0];
            apply(s, Map.of("mode", otherMode(c), "per_type", !c.perType(), "boundary_margin", otherMargin(c)), options);
        });
        s.waitTicks(20);
        s.step(() -> {
            if (before[0] == null) return;
            CullConfig was = before[0], now = DensityCuller.config();
            double margin = otherMargin(was) / 2.0;
            s.check("Apply on the Pintonium page saves the edits",
                now.mode() == otherMode(was) && now.perType() != was.perType() && now.boundaryMargin() == margin,
                "mode " + was.mode() + " -> " + now.mode() + ", per_type " + was.perType() + " -> " + now.perType() + ", boundary_margin "
                    + was.boundaryMargin() + " -> " + now.boundaryMargin() + " (expected " + otherMode(was) + ", " + !was.perType() + ", " + margin + ")");
            s.check("only the edited settings change", unchangedBut(was, now, "enabled", "tiers", "per_type", "boundary_margin"),
                now.toValues().toString());
        });
        s.step(() -> s.screenshot("fork_pintonium_applied"));
        s.step(() -> {
            if (before[0] == null) return;
            CullConfig c = before[0];
            apply(s, Map.of("mode", c.mode(), "per_type", c.perType(), "boundary_margin", SettingsDraft.toHalves(c.boundaryMargin())), options);
        });
        s.waitTicks(20);
        s.step(() -> {
            if (before[0] == null) return;
            s.check("settings restored through the page", DensityCuller.config().toValues().equals(before[0].toValues()),
                DensityCuller.config().toValues().toString());
        });
    }

    private static Mode otherMode(CullConfig c) {
        return c.mode() == Mode.LOW ? Mode.HIGH : Mode.LOW;
    }

    /** In half blocks, as the slider counts. */
    private static int otherMargin(CullConfig c) {
        return (SettingsDraft.toHalves(c.boundaryMargin()) + 3) % 17;
    }

    private static void apply(Script s, Map<String, Object> values, Map<String, Object> options) {
        try {
            // through the interface: the page's own option classes aren't public
            Method setValue = Class.forName("org.taumc.celeritas.api.options.structure.Option").getMethod("setValue", Object.class);
            for (Map.Entry<String, Object> e : values.entrySet()) setValue.invoke(options.get(e.getKey()), e.getValue());
            Method apply = Class.forName(SCREEN).getDeclaredMethod("applyChanges");
            apply.setAccessible(true);
            apply.invoke(s.mc().currentScreen);
        } catch (ReflectiveOperationException e) {
            s.check("edit and Apply on the Pintonium page", false, e.toString());
        }
    }

    private static boolean unchangedBut(CullConfig was, CullConfig now, String... keys) {
        Map<String, String> a = new LinkedHashMap<>(was.toValues()), b = new LinkedHashMap<>(now.toValues());
        for (String k : keys) {
            a.remove(k);
            b.remove(k);
        }
        return a.equals(b);
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException {
        Method m = target.getClass().getMethod(name);
        m.setAccessible(true);
        return m.invoke(target);
    }

    private static boolean isOpen(Script s) {
        return s.mc().currentScreen != null && s.mc().currentScreen.getClass().getName().equals(SCREEN);
    }

    private static String screenName(Script s) {
        return s.mc().currentScreen == null ? "none" : s.mc().currentScreen.getClass().getName();
    }
}
