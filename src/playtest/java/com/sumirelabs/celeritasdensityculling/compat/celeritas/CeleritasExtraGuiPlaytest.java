package com.sumirelabs.celeritasdensityculling.compat.celeritas;

import com.sumirelabs.celeritasdensityculling.client.gui.ExcludedEntitiesScreen;
import com.sumirelabs.celeritasdensityculling.client.gui.SettingsScreenPlaytest;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import com.sumirelabs.celeritasdensityculling.playtest.Script;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionPage;

/**
 * The settings page in Celeritas Extra's new (RSO-style) video settings screen, driven with mouse clicks the way a
 * player uses it: open the video settings (Celeritas Extra swaps in its screen), pick this mod's tab, click the rows,
 * then Apply, Undo and Done. Celeritas Extra is reached by reflection, so it is not needed to build; only its public
 * screen classes are used, and its classes keep their names in the obfuscated run. Leaves the settings at their
 * defaults (Mode HIGH).
 */
public final class CeleritasExtraGuiPlaytest {
    public static final String CELERITAS_EXTRA = "celeritasextra";
    private static final String RSO = "com.sumirelabs.celeritasextra.client.gui.rso.gui.";

    private CeleritasExtraGuiPlaytest() {
    }

    public static void queue(Script s) {
        s.step(() -> {
            ModContainer extra = Loader.instance().getIndexedModList().get(CELERITAS_EXTRA);
            s.log("Celeritas Extra " + extra.getVersion() + " (" + extra.getSource().getName() + ")");
        });

        // the video settings: Celeritas Extra replaces Celeritas's screen with its own
        s.step(() -> open(s));
        s.waitTicks(10);
        s.step(() -> s.check("new gui screen", screenIsRso(s), "screen " + screenName(s)));
        s.step(() -> selectTab(s));
        s.waitTicks(10);
        s.step(() -> rowTypes(s));
        s.step(() -> s.screenshot("extra_1_page"));

        // Mode: HIGH -> OFF (pending until Apply, the others greyed out at once)
        s.step(() -> clickRow(s, "mode"));
        s.waitTicks(3);
        s.step(() -> valueIs(s, "mode", Mode.OFF));
        s.step(() -> available(s, "per_type", false));
        s.step(() -> available(s, "boundary_margin", false));
        s.step(() -> configIs(s, "enabled", "true"));
        s.step(() -> s.screenshot("extra_2_off_pending"));
        apply(s);
        s.step(() -> configIs(s, "enabled", "false"));
        s.step(() -> configIs(s, "tiers", "16:8, 32:4, 64:2"));

        // OFF -> LOW -> HIGH, each applied
        s.step(() -> clickRow(s, "mode"));
        s.waitTicks(3);
        s.step(() -> valueIs(s, "mode", Mode.LOW));
        apply(s);
        s.step(() -> configIs(s, "enabled", "true"));
        s.step(() -> configIs(s, "tiers", "16:6, 32:2, 64:1"));
        s.step(() -> available(s, "per_type", true));
        s.step(() -> clickRow(s, "mode"));
        s.waitTicks(3);
        s.step(() -> valueIs(s, "mode", Mode.HIGH));
        apply(s);
        s.step(() -> configIs(s, "tiers", "16:8, 32:4, 64:2"));

        // a tick box, changed and put back
        s.step(() -> clickRow(s, "per_type"));
        s.waitTicks(3);
        s.step(() -> valueIs(s, "per_type", false));
        apply(s);
        s.step(() -> configIs(s, "per_type", "false"));
        s.step(() -> clickRow(s, "per_type"));
        s.waitTicks(3);
        apply(s);
        s.step(() -> configIs(s, "per_type", "true"));

        // Undo drops a pending edit without saving it
        s.step(() -> clickRow(s, "only_living"));
        s.waitTicks(3);
        s.step(() -> valueIs(s, "only_living", false));
        s.step(() -> clickButton(s, "getUndoButton"));
        s.waitTicks(3);
        s.step(() -> valueIs(s, "only_living", true));
        s.step(() -> s.check("nothing pending after undo", !option(s, "only_living").hasChanged(), "only_living hasChanged " + option(s, "only_living").hasChanged()));
        s.step(() -> configIs(s, "only_living", "true"));

        // the slider (half blocks): its right end, then 4 (2 blocks)
        s.step(() -> clickSlider(s, "boundary_margin", 1.0));
        s.waitTicks(3);
        s.step(() -> s.screenshot("extra_3_slider"));
        apply(s);
        s.step(() -> configIs(s, "boundary_margin", "8.0"));
        s.step(() -> clickSlider(s, "boundary_margin", 4 / 16.0));
        s.waitTicks(3);
        apply(s);
        s.step(() -> configIs(s, "boundary_margin", "2.0"));

        // the excluded entities row opens its screen; Escape comes back to the same tab
        s.step(() -> clickRow(s, "excluded_entities"));
        s.waitTicks(10);
        s.step(() -> s.check("excluded entities screen", s.mc().currentScreen instanceof ExcludedEntitiesScreen, "screen " + screenName(s)));
        s.step(() -> s.screenshot("extra_4_excluded_entities"));
        s.step(() -> SettingsScreenPlaytest.escapeExcludedEntities(s));
        s.waitTicks(10);
        s.step(() -> s.check("back on the new gui, same tab", screenIsRso(s) && ourTabSelected(s), "screen " + screenName(s)
            + (screenIsRso(s) ? ", tab " + selectedTabKey(s) : "")));
        s.step(() -> s.screenshot("extra_5_back"));
        s.step(() -> configIs(s, "excluded_entities", "minecraft:armor_stand"));

        // Done closes the screen
        s.step(() -> clickButton(s, "getCloseButton"));
        s.waitTicks(5);
        s.step(() -> s.check("done closes the screen", s.mc().currentScreen == null, "screen " + screenName(s)));
    }

    // --- steps ---

    private static void open(Script s) {
        try {
            GuiScreen screen = (GuiScreen) Class.forName("org.taumc.celeritas.impl.gui.CeleritasVideoOptionsScreen")
                .getConstructor(GuiScreen.class).newInstance((Object) null);
            s.mc().displayGuiScreen(screen);
        } catch (ReflectiveOperationException e) {
            s.check("open video settings", false, e.toString());
        }
    }

    private static void selectTab(Script s) {
        Object tabFrame = call(s.mc().currentScreen, "getTabFrame");
        List<?> tabs = (List<?>) call(tabFrame, "getTabs");
        for (Object tab : tabs) {
            OptionPage page = (OptionPage) call(tab, "getPage");
            if (page == null || page.getId() == null || !CeleritasConfigPage.MOD.equals(page.getId().getModId())) continue;
            boolean selected = (Boolean) call(tabFrame, "selectTab", new Class<?>[] {cls(RSO + "frame.tab.Tab")}, tab);
            Object mod = call(tab, "getModOptions");
            s.check("tab of this mod", selected || ourTabSelected(s), "selected " + call(tabFrame, "getSelectedTabKey")
                + ", group '" + call(mod, "name") + "' version '" + call(mod, "version") + "', " + tabs.size() + " tabs in all");
            return;
        }
        s.check("tab of this mod", false, "no tab with a page of " + CeleritasConfigPage.MOD + " among " + tabs.size() + " tabs");
    }

    /** Each option gets the row Celeritas Extra has for its control: RSO's own, or Celeritas's element as a fallback. */
    private static void rowTypes(Script s) {
        Map<String, String> want = Map.of("mode", "EnumOptionRow", "per_type", "BooleanOptionRow", "only_living", "BooleanOptionRow",
            "keep_named", "BooleanOptionRow", "boundary_margin", "IntegerSliderOptionRow", "excluded_entities", "CeleritasControlElementOptionRow");
        for (String name : List.of("mode", "per_type", "only_living", "keep_named", "excluded_entities", "boundary_margin")) {
            Object row = row(s, name);
            String got = row == null ? "no row" : row.getClass().getSimpleName();
            s.check("row " + name, want.get(name).equals(got), got + (row == null ? "" : " at " + call(row, "getDimensions")));
        }
    }

    /** A left click near the start of the option's row (its label), as a player clicks it. */
    private static void clickRow(Script s, String name) {
        Object row = row(s, name);
        if (row == null) {
            s.check("click " + name, false, "no row for " + name);
            return;
        }
        Object dim = call(row, "getDimensions");
        click(s, (Integer) call(dim, "x") + 8, (Integer) call(dim, "getCenterY"));
    }

    /** A left click on the slider track at [fraction] of its width. */
    private static void clickSlider(Script s, String name, double fraction) {
        Object row = row(s, name);
        if (row == null) {
            s.check("slider " + name, false, "no row for " + name);
            return;
        }
        int x = (Integer) call(row, "sliderX");
        int width = (Integer) staticField(row.getClass(), "SLIDER_WIDTH");
        int y = (Integer) call(call(row, "getDimensions"), "getCenterY");
        click(s, x + Math.min(width - 1, (int) Math.round(fraction * width)), y);
    }

    /** Apply, once a frame has enabled the button for the pending edits. */
    private static void apply(Script s) {
        s.step(() -> clickButton(s, "getApplyButton"));
        s.waitTicks(3);
    }

    private static void clickButton(Script s, String getter) {
        Object button = call(s.mc().currentScreen, getter);
        click(s, (Integer) call(button, "getCenterX"), (Integer) call(button, "getCenterY"));
    }

    private static void click(Script s, int x, int y) {
        GuiScreen screen = s.mc().currentScreen;
        Class<?>[] types = {double.class, double.class, int.class};
        call(screen, "mouseClicked", types, (double) x, (double) y, 0);
        call(screen, "mouseReleased", types, (double) x, (double) y, 0);
    }

    // --- checks ---

    private static void valueIs(Script s, String name, Object want) {
        Object got = option(s, name).getValue();
        s.check(name + " shows " + want, want.equals(got), name + " shows " + got);
    }

    private static void available(Script s, String name, boolean want) {
        boolean got = option(s, name).isAvailable();
        s.check("available " + name + " " + want, got == want, name + (got ? " is enabled" : " is greyed out"));
    }

    private static void configIs(Script s, String key, String want) {
        String got = DensityCuller.config().toValues().get(key);
        s.check("config " + key, want.equals(got), key + " is '" + got + "', expected '" + want + "'");
    }

    // --- the screen ---

    private static boolean screenIsRso(Script s) {
        return s.mc().currentScreen != null && s.mc().currentScreen.getClass().getName().equals(RSO + "RsoVideoOptionsScreen");
    }

    private static Object selectedTabKey(Script s) {
        return call(call(s.mc().currentScreen, "getTabFrame"), "getSelectedTabKey");
    }

    private static boolean ourTabSelected(Script s) {
        Object tab = ((Optional<?>) call(call(s.mc().currentScreen, "getTabFrame"), "getSelectedTab")).orElse(null);
        if (tab == null) return false;
        OptionPage page = (OptionPage) call(tab, "getPage");
        return page != null && page.getId() != null && CeleritasConfigPage.MOD.equals(page.getId().getModId());
    }

    /** The row of the selected tab showing this mod's option [name], or null. */
    private static Object row(Script s, String name) {
        Object tabFrame = call(s.mc().currentScreen, "getTabFrame");
        return call(tabFrame, "findSelectedOptionRow", new Class<?>[] {OptionIdentifier.class}, option(s, name).getId());
    }

    /** This mod's option [name] on the page the open screen shows (holding the screen's pending edit). */
    private static Option<?> option(Script s, String name) {
        Object tab = ((Optional<?>) call(call(s.mc().currentScreen, "getTabFrame"), "getSelectedTab")).orElseThrow(IllegalStateException::new);
        OptionPage page = (OptionPage) call(tab, "getPage");
        for (OptionGroup g : page.getGroups()) for (Option<?> o : g.getOptions()) if (o.getId().getPath().equals(name)) return o;
        throw new IllegalStateException("no option " + name);
    }

    private static String screenName(Script s) {
        return s.mc().currentScreen == null ? "none" : s.mc().currentScreen.getClass().getName();
    }

    // --- reflection (Celeritas Extra's classes, which keep their names in the obfuscated run) ---

    private static Class<?> cls(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object call(Object target, String name) {
        return call(target, name, new Class<?>[0]);
    }

    /** Calls [name]([types]) on [target], wherever in its classes or interfaces it is declared, public or not. */
    private static Object call(Object target, String name, Class<?>[] types, Object... args) {
        Method m = find(target.getClass(), name, types);
        if (m == null) throw new IllegalStateException("no method " + name + " on " + target.getClass().getName());
        try {
            m.setAccessible(true);
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(name + " failed", e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Method find(Class<?> c, String name, Class<?>[] types) {
        if (c == null) return null;
        try {
            return c.getDeclaredMethod(name, types);
        } catch (NoSuchMethodException ignored) {
            // look further up
        }
        Method m = find(c.getSuperclass(), name, types);
        if (m != null) return m;
        for (Class<?> i : c.getInterfaces()) {
            m = find(i, name, types);
            if (m != null) return m;
        }
        return null;
    }

    private static Object staticField(Class<?> c, String name) {
        try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
