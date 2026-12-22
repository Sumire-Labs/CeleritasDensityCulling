package com.sumirelabs.celeritasdensityculling.compat.celeritas;

import java.util.List;

/**
 * Whether the installed mod with the {@code celeritas} id offers the settings API this mod's page is built against.
 * Forks keep that id and the package names but not always the API: Pintonium (a Celeritas fork for Cleanroom) has an
 * older one, where {@code Option.getName} returns a vanilla text component, {@code CyclingControl} takes an enum class
 * and controls use another {@code Dim2i}. Building the page there fails with a linkage error, and Pintonium doesn't
 * catch errors from its option listeners, so the game would crash on opening the video settings.
 *
 * <p>Looks the classes up by name, without initializing them or linking this class against them, so it can't fail
 * itself: every problem comes back as text. Checks exactly what {@link CeleritasConfigPage}, {@link ModeOption} and
 * {@link ScreenButtonControl} use.
 */
public final class CeleritasApiCheck {
    private static final String API = "org.taumc.celeritas.api.";
    private static final String IMPL = "org.embeddedt.embeddium.impl.";

    private CeleritasApiCheck() {
    }

    /** What doesn't match in the API [loader] sees, or null when the page can be built. */
    public static String problem(ClassLoader loader) {
        try {
            Class<?> text = load(loader, IMPL + "gui.framework.TextComponent");
            Class<?> option = load(loader, API + "options.structure.Option");
            for (String getter : List.of("getName", "getTooltip")) {
                Class<?> type = option.getMethod(getter).getReturnType();
                if (type != text) return "Option." + getter + " returns " + type.getName() + ", not " + text.getName();
            }

            Class<?> dim = load(loader, IMPL + "util.Dim2i");
            Class<?> control = load(loader, API + "options.control.Control");
            Class<?> formatter = load(loader, API + "options.control.ControlValueFormatter");
            Class<?> identifier = load(loader, API + "options.OptionIdentifier");
            control.getMethod("createElement", dim);
            load(loader, API + "options.control.ControlElement").getConstructor(option, dim);
            load(loader, API + "options.control.CyclingControl").getConstructor(option, Object[].class, Class.forName("[L" + text.getName() + ";", false, loader));
            load(loader, API + "options.control.SliderControl").getConstructor(option, int.class, int.class, int.class, formatter);
            if (formatter.getMethod("format", int.class).getReturnType() != text) return "ControlValueFormatter.format doesn't return " + text.getName();
            load(loader, API + "options.structure.OptionPage").getConstructor(identifier, text, List.class);
            load(loader, API + "OptionGUIConstructionEvent").getField("BUS");
            load(loader, IMPL + "gui.framework.DrawContext");
            load(loader, IMPL + "gui.framework.InteractionContext");
            return null;
        } catch (ReflectiveOperationException | LinkageError e) {
            return e.toString();
        }
    }

    private static Class<?> load(ClassLoader loader, String name) throws ClassNotFoundException {
        return Class.forName(name, false, loader);
    }
}
