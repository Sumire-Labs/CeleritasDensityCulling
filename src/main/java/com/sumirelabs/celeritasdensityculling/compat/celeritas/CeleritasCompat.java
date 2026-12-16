package com.sumirelabs.celeritasdensityculling.compat.celeritas;

import org.taumc.celeritas.api.OptionGUIConstructionEvent;

/**
 * Everything that touches Celeritas's classes is under this package and is only reached through
 * {@link #init}, which the mod entry calls when Celeritas is installed.
 */
public final class CeleritasCompat {
    private CeleritasCompat() {
    }

    public static void init() {
        // fired each time Celeritas builds its video settings screen: a fresh page (and fresh pending edits) every time
        OptionGUIConstructionEvent.BUS.addListener(event -> event.addPage(new CeleritasConfigPage().build()));
    }
}
