package com.sumirelabs.celeritasdensityculling.compat.celeritas;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import org.taumc.celeritas.api.OptionGUIConstructionEvent;

/**
 * Everything that touches Celeritas's classes is under this package (and compat.pintonium, for the fork) and is only
 * reached through {@link #init}, which the mod entry calls when a mod with the celeritas id is installed.
 */
public final class CeleritasCompat {
    /** Compiled against Pintonium in its own source set; loaded only when Celeritas's API was rejected. */
    private static final String PINTONIUM = "com.sumirelabs.celeritasdensityculling.compat.pintonium.PintoniumCompat";

    /** Set when building the page failed once: the video settings then open without it, and nothing is retried. */
    private static boolean pageFailed;
    /** The settings API the page was added through: "Celeritas", "Pintonium", or null when there's no page. */
    private static String pageApi;

    private CeleritasCompat() {
    }

    /**
     * Adds the settings page to the video settings, through Celeritas's settings API or, when that doesn't match (see
     * {@link CeleritasApiCheck}), through Pintonium's. False when neither does: the page is then left out and the mod
     * entry offers the settings the way it does without Celeritas.
     */
    public static boolean init() {
        String problem = CeleritasApiCheck.problem(CeleritasCompat.class.getClassLoader());
        if (problem == null) {
            try {
                // fired each time Celeritas builds its video settings screen: a fresh page (and fresh pending edits) every time
                OptionGUIConstructionEvent.BUS.addListener(CeleritasCompat::addPage);
                pageApi = "Celeritas";
                return true;
            } catch (LinkageError e) {
                CeleritasDensityCulling.LOG.warn("Cannot add the settings page to Celeritas's video settings", e);
                return false;
            }
        }
        String pintonium = registerPintonium();
        if (pintonium == null) {
            pageApi = "Pintonium";
            CeleritasDensityCulling.LOG.info("The installed Celeritas has Pintonium's settings API; the settings page uses it");
            return true;
        }
        CeleritasDensityCulling.LOG.warn("The installed Celeritas has another settings API ({}; not Pintonium's either: {}), so {} adds no "
            + "page to its video settings; the settings are in the mod list (Config) and the config file",
            problem, pintonium, CeleritasDensityCulling.NAME);
        return false;
    }

    private static String registerPintonium() {
        try {
            return (String) Class.forName(PINTONIUM).getMethod("register").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return e.toString();
        }
    }

    /** Whether the page is offered to the video settings (and building it hasn't failed). */
    public static boolean pageOffered() {
        return pageApi != null && !pageFailed;
    }

    /** The settings API the page is added through ("Celeritas" or "Pintonium"), or null without a page. */
    public static String pageApi() {
        return pageApi;
    }

    public static boolean pageFailed() {
        return pageFailed;
    }

    /** A failure while building the page would take the whole video settings screen down with it: leave the page out. */
    public static void failPage(Throwable e) {
        pageFailed = true;
        CeleritasDensityCulling.LOG.error("Cannot build the settings page for the video settings; leaving it out", e);
    }

    private static void addPage(OptionGUIConstructionEvent event) {
        if (pageFailed) return;
        try {
            event.addPage(new CeleritasConfigPage().build());
        } catch (LinkageError | RuntimeException e) {
            failPage(e);
        }
    }
}
