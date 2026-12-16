package com.sumirelabs.celeritasdensityculling.compat.celeritas;

import com.sumirelabs.celeritasdensityculling.client.gui.ExcludedEntitiesScreen;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import com.sumirelabs.celeritasdensityculling.playtest.Script;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiScreen;
import org.embeddedt.embeddium.impl.gui.CeleritasVideoOptionsController;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.OptionGUIConstructionEvent;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.api.options.structure.OptionStorage;

/**
 * The original mod's dev/playtest/client/sodium.txt, on the Celeritas settings page. It goes through Celeritas's own
 * objects, the way its screen does: the page comes from the construction event the video settings screen posts, an
 * option's value is changed, then all changed options are applied like CeleritasVideoOptionsController.applyChanges
 * (the Apply button). Uses Celeritas internals for the screen and its search box, which is fine for a test (a
 * Celeritas update that breaks them fails the playtest, not the game). Only loaded when Celeritas is installed.
 * Leaves the settings at their defaults (Mode HIGH).
 */
public final class CeleritasPagePlaytest {
    private CeleritasPagePlaytest() {
    }

    public static void queue(Script s) {
        s.step(() -> pageRegistered(s));

        // custom tiers in the file, as a player could have: Mode offers CUSTOM, and shows it
        s.step(() -> DensityCuller.save(Map.of("enabled", "true")));
        s.step(() -> DensityCuller.save(Map.of("tiers", "24:8")));
        s.step(() -> modes(s, "OFF LOW HIGH CUSTOM"));
        s.step(() -> modeShown(s));
        shot(s, "page_1_custom", "Mode");

        // LOW: the preset; CUSTOM is gone once the file's tiers are a preset
        s.step(() -> set(s, "mode", Mode.LOW));
        s.step(() -> configIs(s, "enabled", "true"));
        s.step(() -> configIs(s, "tiers", "16:6, 32:2, 64:1"));
        s.step(() -> modes(s, "OFF LOW HIGH"));

        // OFF: enabled=false, tiers kept, the other options greyed out
        s.step(() -> set(s, "mode", Mode.OFF));
        s.step(() -> configIs(s, "enabled", "false"));
        s.step(() -> configIs(s, "tiers", "16:6, 32:2, 64:1"));
        s.step(() -> enabled(s, "per_type", false));
        s.step(() -> enabled(s, "boundary_margin", false));
        shot(s, "page_2_off", "Living");

        // HIGH: the default preset
        s.step(() -> set(s, "mode", Mode.HIGH));
        s.step(() -> configIs(s, "enabled", "true"));
        s.step(() -> configIs(s, "tiers", "16:8, 32:4, 64:2"));
        s.step(() -> enabled(s, "per_type", true));

        // the other settings, each changed and put back
        s.step(() -> set(s, "per_type", false));
        s.step(() -> configIs(s, "per_type", "false"));
        s.step(() -> set(s, "per_type", true));
        s.step(() -> configIs(s, "per_type", "true"));
        s.step(() -> set(s, "only_living", false));
        s.step(() -> configIs(s, "only_living", "false"));
        s.step(() -> set(s, "only_living", true));
        s.step(() -> set(s, "keep_named", false));
        s.step(() -> configIs(s, "keep_named", "false"));
        s.step(() -> set(s, "keep_named", true));
        s.step(() -> configIs(s, "keep_named", "true"));
        // the slider is in half blocks
        s.step(() -> set(s, "boundary_margin", 7));
        s.step(() -> configIs(s, "boundary_margin", "3.5"));
        s.step(() -> set(s, "boundary_margin", 4));
        s.step(() -> configIs(s, "boundary_margin", "2.0"));
        shot(s, "page_3_high_entities", "Entities");
        shot(s, "page_3_high_border", "Border");

        // the excluded entities screen, from the button on the page
        s.step(() -> s.mc().displayGuiScreen(new ExcludedEntitiesScreen(null)));
        s.waitTicks(10);
        s.step(() -> s.check("excluded entities screen", s.mc().currentScreen instanceof ExcludedEntitiesScreen,
            "screen " + screenName(s)));
        s.step(() -> s.screenshot("page_4_excluded_entities"));
        s.step(() -> s.mc().displayGuiScreen(null));
        s.waitTicks(5);
        s.step(() -> configIs(s, "excluded_entities", "minecraft:armor_stand"));
    }

    // --- checks ---

    private static void pageRegistered(Script s) {
        OptionPage p = page();
        if (p == null) {
            s.check("celeritas page", false, "no page of " + CeleritasConfigPage.MOD + " in the Celeritas settings");
            return;
        }
        List<String> names = new ArrayList<>();
        for (OptionGroup g : p.getGroups()) for (Option<?> o : g.getOptions()) names.add(o.getId().getPath());
        s.check("celeritas page", names.equals(List.of("mode", "per_type", "only_living", "keep_named", "excluded_entities", "boundary_margin")),
            "page '" + key(p.getName()) + "', " + p.getGroups().size() + " groups: " + names);
    }

    private static void configIs(Script s, String key, String want) {
        String got = DensityCuller.config().toValues().get(key);
        s.check("config " + key, want.equals(got), key + " is '" + got + "', expected '" + want + "'");
    }

    /** Exactly these Mode values can be picked. */
    private static void modes(Script s, String want) {
        CyclingControl<?> control = (CyclingControl<?>) option(page(), "mode").getControl();
        List<String> got = new ArrayList<>();
        for (TextComponent name : control.getNames()) {
            String k = key(name);
            got.add(k.substring(k.lastIndexOf('.') + 1).toUpperCase(java.util.Locale.ROOT));
        }
        s.check("modes " + want, String.join(" ", got).equals(want), "allowed: " + got);
    }

    /** A fresh page shows the live mode. */
    private static void modeShown(Script s) {
        Object shown = option(page(), "mode").getValue();
        CullConfig.Mode live = DensityCuller.config().mode();
        s.check("mode shown", shown == live, "Mode shows " + shown + ", the settings are " + live);
    }

    /** Whether an option is available (not greyed out). */
    private static void enabled(Script s, String name, boolean want) {
        boolean got = option(page(), name).isAvailable();
        s.check("enabled " + name + " " + want, got == want, name + (got ? " is enabled" : " is disabled"));
    }

    /** Changes an option the way the screen does, then applies all changed options (the Apply button). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void set(Script s, String name, Object value) {
        OptionPage p = page();
        Option o = option(p, name);
        if (!o.isAvailable()) {
            s.check("set " + name, false, name + " is disabled (greyed out)");
            return;
        }
        o.setValue(value);
        boolean changed = o.hasChanged();
        Set<OptionStorage<?>> dirty = new HashSet<>();
        EnumSet<OptionFlag> flags = EnumSet.noneOf(OptionFlag.class);
        for (OptionGroup g : p.getGroups()) {
            for (Option<?> each : g.getOptions()) {
                if (!each.hasChanged()) continue;
                each.applyChanges();
                flags.addAll(each.getFlags());
                dirty.add(each.getStorage());
            }
        }
        for (OptionStorage<?> storage : dirty) storage.save(flags);
        s.check("set " + name + " " + value, changed, (changed ? "" : "unchanged, ") + "now " + DensityCuller.config().toValues());
    }

    /** Opens Celeritas's video settings, types [query] into its search box, and saves a screenshot of the result. */
    private static void shot(Script s, String name, String query) {
        s.step(() -> {
            try {
                GuiScreen screen = (GuiScreen) Class.forName("org.taumc.celeritas.impl.gui.CeleritasVideoOptionsScreen")
                    .getConstructor(GuiScreen.class).newInstance((Object) null);
                s.mc().displayGuiScreen(screen);
                search(screen, query);
            } catch (ReflectiveOperationException e) {
                s.check("celeritas screen", false, e.toString());
            }
        });
        s.waitTicks(10);
        s.step(() -> s.check("celeritas screen, search '" + query + "'",
            s.mc().currentScreen != null && s.mc().currentScreen.getClass().getName().endsWith(".CeleritasVideoOptionsScreen"), "screen " + screenName(s)));
        s.step(() -> s.screenshot(name));
        s.step(() -> s.mc().displayGuiScreen(null));
        s.waitTicks(5);
    }

    // --- Celeritas access ---

    /** A fresh page, as a newly opened settings screen builds it. */
    private static OptionPage page() {
        List<OptionPage> pages = new ArrayList<>();
        OptionGUIConstructionEvent.BUS.post(new OptionGUIConstructionEvent(pages));
        for (OptionPage p : pages) if (p.getId() != null && CeleritasConfigPage.MOD.equals(p.getId().getModId())) return p;
        return null;
    }

    private static Option<?> option(OptionPage page, String name) {
        for (OptionGroup g : page.getGroups()) for (Option<?> o : g.getOptions()) if (o.getId() != null && o.getId().getPath().equals(name)) return o;
        throw new IllegalStateException("no option " + name);
    }

    /** The translation key. Not toString(): Translatable's uses List.getFirst, which Java 8 lacks (Celeritas never calls it). */
    private static String key(TextComponent text) {
        return text instanceof TextComponent.Translatable t ? t.keys().get(0) : String.valueOf(text);
    }

    /** Focuses the screen's search box and types [query], so the matching options of every page are drawn. */
    private static void search(GuiScreen screen, String query) throws ReflectiveOperationException {
        Field controllerField = screen.getClass().getDeclaredField("controller");
        controllerField.setAccessible(true);
        CeleritasVideoOptionsController controller = (CeleritasVideoOptionsController) controllerField.get(screen);
        Field modelField = CeleritasVideoOptionsController.class.getDeclaredField("searchTextModel");
        modelField.setAccessible(true);
        Object model = modelField.get(controller);
        Field focused = model.getClass().getDeclaredField("focused");
        focused.setAccessible(true);
        focused.setBoolean(model, true);
        for (char c : query.toCharArray()) controller.charTyped(c);
    }

    private static String screenName(Script s) {
        return s.mc().currentScreen == null ? "none" : s.mc().currentScreen.getClass().getName();
    }
}
