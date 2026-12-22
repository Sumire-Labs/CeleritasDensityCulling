package com.sumirelabs.celeritasdensityculling.compat.actinium;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import dhj.embeddedt.embeddium.api.OptionGUIConstructionEvent;
import dhj.embeddedt.embeddium.api.options.OptionIdentifier;
import dhj.embeddedt.embeddium.api.options.control.ControlValueFormatter;
import dhj.embeddedt.embeddium.api.options.control.CyclingControl;
import dhj.embeddedt.embeddium.api.options.control.ExternalButtonControl;
import dhj.embeddedt.embeddium.api.options.control.SliderControl;
import dhj.embeddedt.embeddium.api.options.control.TickBoxControl;
import dhj.embeddedt.embeddium.api.options.structure.Option;
import dhj.embeddedt.embeddium.api.options.structure.OptionPage;
import dhj.embeddedt.embeddium.impl.gui.framework.TextComponent;
import java.util.List;
import java.util.function.Consumer;

/**
 * The settings page for Actinium (the Celeritas successor for Cleanroom, mod id actinium). Actinium has no celeritas mod
 * id and no org.taumc.celeritas API, but a copy of Celeritas's settings API under dhj.embeddedt.embeddium, whose video
 * settings screen collects pages from {@link OptionGUIConstructionEvent} like Celeritas's does.
 *
 * <p>Compiled against Actinium in its own source set; the mod entry reaches it by name, only when Actinium is installed.
 */
public final class ActiniumCompat {
    /** Set when building the page failed once: the video settings then open without it, and nothing is retried. */
    private static boolean pageFailed;
    private static boolean registered;

    private ActiniumCompat() {
    }

    /** Adds the page, or says why not: what doesn't match in the installed Actinium's settings API. */
    public static String register() {
        String problem = problem();
        if (problem != null) return problem;
        try {
            // fired each time Actinium builds its video settings screen: a fresh page (and fresh pending edits) every time
            OptionGUIConstructionEvent.BUS.addListener(ActiniumCompat::addPage);
            registered = true;
            return null;
        } catch (LinkageError e) {
            return e.toString();
        }
    }

    /** Whether the page is offered to the video settings (and building it hasn't failed). */
    public static boolean pageOffered() {
        return registered && !pageFailed;
    }

    private static void addPage(OptionGUIConstructionEvent event) {
        if (pageFailed) return;
        try {
            event.addPage(new ActiniumConfigPage().build());
        } catch (LinkageError | RuntimeException e) {
            // Actinium isolates a listener that throws, but an error would take the whole video settings screen down
            pageFailed = true;
            CeleritasDensityCulling.LOG.error("Cannot build the settings page for Actinium's video settings; leaving it out", e);
        }
    }

    /**
     * Checks exactly what the page uses, by reflection, so that a later Actinium with another API is declined here rather
     * than failing while the video settings are built. Null when everything matches.
     */
    private static String problem() {
        try {
            for (String getter : List.of("getName", "getTooltip")) {
                Class<?> type = Option.class.getMethod(getter).getReturnType();
                if (type != TextComponent.class) return "Option." + getter + " returns " + type.getName();
            }
            // only Actinium's own controls: its screen draws no others (another Control class crashes it)
            TickBoxControl.class.getConstructor(Option.class);
            CyclingControl.class.getConstructor(Option.class, Object[].class, TextComponent[].class);
            ExternalButtonControl.class.getConstructor(Option.class, Consumer.class);
            SliderControl.class.getConstructor(Option.class, int.class, int.class, int.class, ControlValueFormatter.class);
            if (ControlValueFormatter.class.getMethod("format", int.class).getReturnType() != TextComponent.class) {
                return "ControlValueFormatter.format doesn't return " + TextComponent.class.getName();
            }
            OptionPage.class.getConstructor(OptionIdentifier.class, TextComponent.class, List.class);
            OptionGUIConstructionEvent.class.getMethod("addPage", OptionPage.class);
            return null;
        } catch (ReflectiveOperationException | LinkageError e) {
            return e.toString();
        }
    }
}
