package com.sumirelabs.celeritasdensityculling.compat.actinium;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import com.sumirelabs.celeritasdensityculling.client.gui.ExcludedEntitiesScreen;
import com.sumirelabs.celeritasdensityculling.client.gui.SettingsDraft;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import com.sumirelabs.celeritasdensityculling.playtest.Script;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

/**
 * The page in Actinium's video settings (Cleanroom only): offered through Actinium's copy of the settings API, shown
 * in its video settings screen, edited and applied there, and the edits undone the same way. All by reflection: this
 * source set isn't compiled against Actinium. The culling itself is checked by the pens script.
 */
public final class ActiniumPlaytest {
    private static final String COMPAT = "com.sumirelabs.celeritasdensityculling.compat.actinium.ActiniumCompat";
    private static final String HOST = "com.dhj.actinium.compat.sodium.ActiniumOptionHost";
    private static final String SCREEN = "me.flashyreese.mods.reeses_sodium_options.client.gui.SodiumVideoOptionsScreen";
    private static final String OPTION = "dhj.embeddedt.embeddium.api.options.structure.Option";
    private static final List<String> ROWS = List.of("mode", "per_type", "only_living", "keep_named", "excluded_entities", "boundary_margin");

    private ActiniumPlaytest() {
    }

    public static void queue(Script s) {
        s.step(() -> {
            ModContainer c = Loader.instance().getIndexedModList().get(CeleritasDensityCulling.ACTINIUM);
            s.log("actinium: " + c.getName() + " " + c.getVersion() + " (" + c.getSource().getName() + ")");
            boolean offered;
            try {
                offered = (Boolean) Class.forName(COMPAT).getMethod("pageOffered").invoke(null);
            } catch (ReflectiveOperationException | LinkageError e) {
                s.check("page offered to Actinium", false, e.toString());
                return;
            }
            s.check("page offered to Actinium", offered, offered ? "offered" : "left out (see the log)");
        });

        // the video settings screen as Actinium opens it (its mod list Config button does the same)
        s.step(() -> {
            try {
                Object modOptions = host().getClass().getMethod("modOptions").invoke(host());
                s.mc().displayGuiScreen((GuiScreen) Class.forName(SCREEN).getConstructor(GuiScreen.class, List.class).newInstance(null, modOptions));
            } catch (ReflectiveOperationException e) {
                s.check("open video settings", false, e.toString());
            }
        });
        s.waitTicks(40);
        s.step(() -> s.check("video settings open", isOpen(s), "screen " + screenName(s)));

        Map<String, Object> options = new LinkedHashMap<>();
        Object[] page = new Object[1];
        s.step(() -> {
            try {
                for (Object mod : (List<?>) call(host(), "modOptions")) {
                    for (Object rsoPage : (List<?>) call(mod, "pages")) {
                        Object p = call(rsoPage, "unwrap");
                        if (CeleritasDensityCulling.MOD_ID.equals(call(call(p, "getId"), "getModId"))) page[0] = p;
                    }
                }
                if (page[0] != null) {
                    for (Object o : (List<?>) call(page[0], "getOptions")) options.put((String) call(call(o, "getId"), "getPath"), o);
                }
                s.check("page in Actinium's video settings", page[0] != null && options.keySet().equals(new LinkedHashSet<>(ROWS)),
                    page[0] == null ? "no page with the mod's id" : "rows " + options.keySet());
            } catch (ReflectiveOperationException e) {
                s.check("page in Actinium's video settings", false, e.toString());
            }
        });
        s.step(() -> {
            if (page[0] == null) return;
            try {
                Object id = call(page[0], "getId");
                Method show = s.mc().currentScreen.getClass().getMethod("showPage", Class.forName("dhj.embeddedt.embeddium.api.options.OptionIdentifier"));
                show.invoke(s.mc().currentScreen, id);
            } catch (ReflectiveOperationException e) {
                s.check("select the page", false, e.toString());
            }
        });
        s.waitTicks(20);
        s.step(() -> s.check("video settings still open on the page", isOpen(s), "screen " + screenName(s)));
        s.step(() -> s.screenshot("actinium_page"));

        // edit three settings through the page's options and Apply, as the screen's Apply button does
        CullConfig[] before = new CullConfig[1];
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
            s.check("Apply on the Actinium page saves the edits",
                now.mode() == otherMode(was) && now.perType() != was.perType() && now.boundaryMargin() == margin,
                "mode " + was.mode() + " -> " + now.mode() + ", per_type " + was.perType() + " -> " + now.perType() + ", boundary_margin "
                    + was.boundaryMargin() + " -> " + now.boundaryMargin() + " (expected " + otherMode(was) + ", " + !was.perType() + ", " + margin + ")");
            s.check("only the edited settings change", unchangedBut(was, now, "enabled", "tiers", "per_type", "boundary_margin"),
                now.toValues().toString());
        });
        s.step(() -> s.screenshot("actinium_applied"));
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

        // the page is built once per game: it must still read the file after the edits (no stale draft)
        s.step(() -> {
            Object mode = options.get("mode");
            if (mode == null) return;
            try {
                Object shown = Class.forName(OPTION).getMethod("getValue").invoke(mode);
                s.check("Mode row shows the file's mode after Apply", shown == DensityCuller.config().mode(),
                    "row " + shown + ", file " + DensityCuller.config().mode());
            } catch (ReflectiveOperationException e) {
                s.check("Mode row shows the file's mode after Apply", false, e.toString());
            }
        });

        // the excluded entities row is Actinium's external button: it hands the video settings to the screen it opens
        GuiScreen[] settings = new GuiScreen[1];
        s.step(() -> {
            Object row = options.get("excluded_entities");
            if (row == null) return;
            settings[0] = s.mc().currentScreen;
            try {
                Object control = Class.forName(OPTION).getMethod("getControl").invoke(row);
                @SuppressWarnings("unchecked") java.util.function.Consumer<GuiScreen> open =
                    (java.util.function.Consumer<GuiScreen>) control.getClass().getMethod("getScreenConsumer").invoke(control);
                open.accept(settings[0]);
            } catch (ReflectiveOperationException e) {
                s.check("excluded entities button", false, e.toString());
            }
        });
        s.waitTicks(20);
        s.step(() -> {
            if (settings[0] == null) return;
            s.check("excluded entities button opens its screen", s.mc().currentScreen instanceof ExcludedEntitiesScreen, "screen " + screenName(s));
            s.screenshot("actinium_excluded_entities");
            s.mc().displayGuiScreen(settings[0]);
        });
        s.waitTicks(20);
        s.step(() -> s.check("back in the video settings", isOpen(s), "screen " + screenName(s)));

        s.step(() -> s.mc().displayGuiScreen(null));
        s.waitTicks(10);
        s.step(() -> s.check("video settings closed", s.mc().currentScreen == null, "screen " + screenName(s)));
    }

    private static Object host() throws ReflectiveOperationException {
        return Class.forName(HOST).getMethod("shared").invoke(null);
    }

    private static void apply(Script s, Map<String, Object> values, Map<String, Object> options) {
        try {
            // through the interface: the page's own option classes aren't public
            Method setValue = Class.forName(OPTION).getMethod("setValue", Object.class);
            for (Map.Entry<String, Object> e : values.entrySet()) setValue.invoke(options.get(e.getKey()), e.getValue());
            host().getClass().getMethod("applyChanges").invoke(host());
        } catch (ReflectiveOperationException e) {
            s.check("edit and Apply on the Actinium page", false, e.toString());
        }
    }

    private static Mode otherMode(CullConfig c) {
        return c.mode() == Mode.LOW ? Mode.HIGH : Mode.LOW;
    }

    /** In half blocks, as the slider counts. */
    private static int otherMargin(CullConfig c) {
        return (SettingsDraft.toHalves(c.boundaryMargin()) + 3) % 17;
    }

    private static boolean unchangedBut(CullConfig was, CullConfig now, String... keys) {
        Map<String, String> a = new LinkedHashMap<>(was.toValues()), b = new LinkedHashMap<>(now.toValues());
        for (String k : keys) {
            a.remove(k);
            b.remove(k);
        }
        return a.equals(b);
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
