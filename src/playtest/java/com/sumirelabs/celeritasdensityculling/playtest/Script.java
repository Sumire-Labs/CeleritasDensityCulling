package com.sumirelabs.celeritasdensityculling.playtest;

import net.minecraft.client.Minecraft;

/** What a script part outside this package (compat/celeritas) can queue on the {@link Director}. */
public interface Script {
    /** Runs [r] on the client thread, after the steps queued before it. */
    void step(Runnable r);

    /** Lets [ticks] client ticks pass before the next step. */
    void waitTicks(int ticks);

    /** Records a check: a FAIL line fails the Gradle run. */
    void check(String label, boolean ok, String detail);

    void log(String line);

    /** Saves the last drawn frame as screenshots/playtest_[name].png in the run folder. */
    void screenshot(String name);

    Minecraft mc();
}
