package com.sumirelabs.celeritasdensityculling.client.gui;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import com.sumirelabs.celeritasdensityculling.playtest.Script;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;

/**
 * The original mod's dev/playtest/client/sodium.txt on {@link DensityCullingScreen}, the settings screen without
 * Celeritas: the same steps as the Celeritas page's playtest, done by clicking the screen's buttons as a player would
 * (a greyed-out button doesn't react). Then the two ways in: the mod list's Config button, and, without Celeritas, the
 * button on the vanilla video settings. Leaves the settings at their defaults (Mode HIGH).
 */
public final class SettingsScreenPlaytest {
    private SettingsScreenPlaytest() {
    }

    public static void queue(Script s) {
        // custom tiers in the file, as a player could have: Mode offers CUSTOM, and shows it
        s.step(() -> DensityCuller.save(Map.of("enabled", "true", "tiers", "24:8")));
        open(s);
        s.step(() -> s.check("screen shows CUSTOM", screen(s).draft().current().mode() == Mode.CUSTOM
            && label(s, DensityCullingScreen.MODE).contains(text("mode.custom")), "Mode button: " + label(s, DensityCullingScreen.MODE)));
        s.step(() -> s.screenshot("screen_1_custom"));

        // LOW: CUSTOM -> OFF -> LOW; nothing is saved before Done
        s.step(() -> click(s, DensityCullingScreen.MODE));
        s.step(() -> click(s, DensityCullingScreen.MODE));
        s.step(() -> configIs(s, "tiers", "24:8"));
        s.step(() -> click(s, DensityCullingScreen.DONE));
        s.step(() -> configIs(s, "enabled", "true"));
        s.step(() -> configIs(s, "tiers", "16:6, 32:2, 64:1"));
        s.step(() -> s.check("screen closed on Done", !(s.mc().currentScreen instanceof DensityCullingScreen), "screen " + name(s)));

        // CUSTOM is gone once the file's tiers are a preset; OFF: LOW -> HIGH -> OFF, the rest greyed out
        open(s);
        s.step(() -> {
            int n = clicksAround(s);
            s.check("modes OFF LOW HIGH", n == 3, "Mode goes round in " + n + " clicks");
        });
        s.step(() -> click(s, DensityCullingScreen.MODE));
        s.step(() -> click(s, DensityCullingScreen.MODE));
        s.step(() -> enabled(s, DensityCullingScreen.PER_TYPE, false));
        s.step(() -> enabled(s, DensityCullingScreen.MARGIN, false));
        s.step(() -> enabled(s, DensityCullingScreen.EXCLUDED, false));
        s.step(() -> {
            // a click on a greyed-out button does nothing
            click(s, DensityCullingScreen.PER_TYPE);
            s.check("greyed out button inert", screen(s).draft().current().perType(), "per_type " + screen(s).draft().current().perType());
        });
        s.waitTicks(3); // a screenshot shows the frame drawn last: let the clicks above be drawn
        s.step(() -> s.screenshot("screen_2_off"));
        s.step(() -> click(s, DensityCullingScreen.DONE));
        s.step(() -> configIs(s, "enabled", "false"));
        s.step(() -> configIs(s, "tiers", "16:6, 32:2, 64:1"));

        // HIGH: OFF -> LOW -> HIGH
        open(s);
        s.step(() -> click(s, DensityCullingScreen.MODE));
        s.step(() -> click(s, DensityCullingScreen.MODE));
        s.step(() -> enabled(s, DensityCullingScreen.PER_TYPE, true));
        s.step(() -> click(s, DensityCullingScreen.DONE));
        s.step(() -> configIs(s, "enabled", "true"));
        s.step(() -> configIs(s, "tiers", "16:8, 32:4, 64:2"));

        // Cancel drops the edits
        open(s);
        s.step(() -> click(s, DensityCullingScreen.PER_TYPE));
        s.step(() -> click(s, DensityCullingScreen.CANCEL));
        s.step(() -> configIs(s, "per_type", "true"));

        // the toggles, saved with Escape, then put back with Done
        open(s);
        s.step(() -> click(s, DensityCullingScreen.PER_TYPE));
        s.step(() -> click(s, DensityCullingScreen.ONLY_LIVING));
        s.step(() -> click(s, DensityCullingScreen.KEEP_NAMED));
        s.step(() -> escape(s));
        s.step(() -> configIs(s, "per_type", "false"));
        s.step(() -> configIs(s, "only_living", "false"));
        s.step(() -> configIs(s, "keep_named", "false"));
        open(s);
        s.step(() -> click(s, DensityCullingScreen.PER_TYPE));
        s.step(() -> click(s, DensityCullingScreen.ONLY_LIVING));
        s.step(() -> click(s, DensityCullingScreen.KEEP_NAMED));
        s.step(() -> click(s, DensityCullingScreen.DONE));
        s.step(() -> configIs(s, "per_type", "true"));
        s.step(() -> configIs(s, "only_living", "true"));
        s.step(() -> configIs(s, "keep_named", "true"));

        // the slider is in half blocks
        open(s);
        s.step(() -> screen(s).slideMargin(7));
        s.step(() -> s.check("slider label", label(s, DensityCullingScreen.MARGIN).contains("3.5"), label(s, DensityCullingScreen.MARGIN)));
        s.step(() -> click(s, DensityCullingScreen.DONE));
        s.step(() -> configIs(s, "boundary_margin", "3.5"));
        open(s);
        s.step(() -> screen(s).slideMargin(4));
        s.step(() -> click(s, DensityCullingScreen.DONE));
        s.step(() -> configIs(s, "boundary_margin", "2.0"));

        // Excluded Entities opens its screen; Escape comes back, and the screen's other edits are still there
        open(s);
        s.step(() -> click(s, DensityCullingScreen.PER_TYPE));
        s.step(() -> click(s, DensityCullingScreen.EXCLUDED));
        s.waitTicks(5);
        s.step(() -> s.check("excluded entities screen", s.mc().currentScreen instanceof ExcludedEntitiesScreen, "screen " + name(s)));
        s.step(() -> s.screenshot("screen_4_excluded_entities"));
        s.step(() -> {
            try {
                ((ExcludedEntitiesScreen) s.mc().currentScreen).keyTyped((char) 0, Keyboard.KEY_ESCAPE);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        });
        s.step(() -> s.check("back on the settings screen", s.mc().currentScreen instanceof DensityCullingScreen
            && !screen(s).draft().current().perType(), "screen " + name(s) + ", per_type edit kept: " + (s.mc().currentScreen instanceof DensityCullingScreen
            && !screen(s).draft().current().perType())));
        s.waitTicks(3);
        s.step(() -> s.screenshot("screen_3_high"));
        s.step(() -> click(s, DensityCullingScreen.DONE));
        s.step(() -> configIs(s, "per_type", "false"));
        s.step(() -> configIs(s, "excluded_entities", "minecraft:armor_stand"));
        open(s);
        s.step(() -> click(s, DensityCullingScreen.PER_TYPE));
        s.step(() -> click(s, DensityCullingScreen.DONE));
        s.step(() -> configIs(s, "per_type", "true"));

        // the ways in: the mod list's Config button ...
        s.step(() -> {
            IModGuiFactory factory = FMLClientHandler.instance().getGuiFactoryFor(Loader.instance().getIndexedModList().get(CeleritasDensityCulling.MOD_ID));
            GuiScreen gui = factory == null ? null : factory.createConfigGui(null);
            s.check("mod list Config button", factory != null && factory.hasConfigGui() && gui instanceof DensityCullingScreen,
                "factory " + factory + ", screen " + (gui == null ? "none" : gui.getClass().getName()));
        });
        // ... and, without Celeritas (which replaces this screen), the button on the vanilla video settings
        if (!Loader.isModLoaded(CeleritasDensityCulling.CELERITAS)) {
            s.step(() -> s.mc().displayGuiScreen(new GuiVideoSettings(null, s.mc().gameSettings)));
            s.waitTicks(5);
            s.step(() -> s.screenshot("screen_5_video_settings"));
            s.step(() -> {
                GuiScreen video = s.mc().currentScreen;
                List<GuiButton> buttons = ReflectionHelper.getPrivateValue(GuiScreen.class, video, "buttonList", "field_146292_n");
                GuiButton open = buttons.stream().filter(VideoSettingsButton.OpenButton.class::isInstance).findFirst().orElse(null);
                GuiButton done = buttons.stream().filter(b -> b.id == 200).findFirst().orElse(null);
                s.check("video settings button", open != null && done != null && open.y == done.y && open.x + open.width <= done.x,
                    open == null ? "no button" : "button at " + open.x + "," + open.y + " width " + open.width + ", Done at " + (done == null ? "-" : done.x + "," + done.y));
                if (open != null) {
                    try {
                        ReflectionHelper.findMethod(GuiScreen.class, "mouseClicked", "func_73864_a", int.class, int.class, int.class)
                            .invoke(video, open.x + 2, open.y + 2, 0);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                }
            });
            s.waitTicks(5);
            s.step(() -> s.check("video settings button opens the screen", s.mc().currentScreen instanceof DensityCullingScreen, "screen " + name(s)));
            s.step(() -> click(s, DensityCullingScreen.CANCEL));
            s.step(() -> s.check("Cancel goes back to the video settings", s.mc().currentScreen instanceof GuiVideoSettings, "screen " + name(s)));
            s.step(() -> s.mc().displayGuiScreen(null));
        }
        s.waitTicks(5);
    }

    // --- helpers ---

    private static void open(Script s) {
        s.step(() -> s.mc().displayGuiScreen(new DensityCullingScreen(null)));
        s.waitTicks(5);
    }

    private static DensityCullingScreen screen(Script s) {
        if (!(s.mc().currentScreen instanceof DensityCullingScreen screen)) throw new IllegalStateException("not on the settings screen: " + name(s));
        return screen;
    }

    private static GuiButton button(Script s, int id) {
        return screen(s).buttons().stream().filter(b -> b.id == id).findFirst().orElseThrow(() -> new IllegalStateException("no button " + id));
    }

    /** A left click inside the button, through the screen as the game would deliver it. */
    private static void click(Script s, int id) {
        GuiButton b = button(s, id);
        try {
            screen(s).mouseClicked(b.x + 2, b.y + 2, 0);
            b.mouseReleased(b.x + 2, b.y + 2);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void escape(Script s) {
        try {
            screen(s).keyTyped((char) 0, Keyboard.KEY_ESCAPE);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Presses Escape on the open excluded entities screen (it saves, like Done, and goes back to its parent). */
    public static void escapeExcludedEntities(Script s) {
        try {
            ((ExcludedEntitiesScreen) s.mc().currentScreen).keyTyped((char) 0, Keyboard.KEY_ESCAPE);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String label(Script s, int id) {
        return button(s, id).displayString;
    }

    private static void enabled(Script s, int id, boolean want) {
        GuiButton b = button(s, id);
        s.check("enabled " + b.displayString + " " + want, b.enabled == want, b.enabled ? "enabled" : "greyed out");
    }

    /** How many Mode clicks bring it back to where it was (the number of modes offered); leaves it unchanged. */
    private static int clicksAround(Script s) {
        Mode start = screen(s).draft().current().mode();
        for (int n = 1; n <= 8; n++) {
            click(s, DensityCullingScreen.MODE);
            if (screen(s).draft().current().mode() == start) return n;
        }
        return -1;
    }

    private static void configIs(Script s, String key, String want) {
        String got = DensityCuller.config().toValues().get(key);
        s.check("config " + key, want.equals(got), key + " is '" + got + "', expected '" + want + "'");
    }

    private static String text(String key) {
        return net.minecraft.client.resources.I18n.format(CeleritasDensityCulling.MOD_ID + ".options." + key);
    }

    private static String name(Script s) {
        return s.mc().currentScreen == null ? "none" : s.mc().currentScreen.getClass().getName();
    }
}
