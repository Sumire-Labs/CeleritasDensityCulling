package com.sumirelabs.celeritasdensityculling.compat.pintonium;

import com.google.common.collect.ImmutableList;
import com.sumirelabs.celeritasdensityculling.compat.celeritas.CeleritasCompat;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.util.text.ITextComponent;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.OptionGUIConstructionEvent;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.ControlElement;
import org.taumc.celeritas.api.options.control.ControlValueFormatter;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionImpl;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.api.options.structure.OptionStorage;
import org.taumc.celeritas.impl.gui.compat.Element;
import org.taumc.celeritas.impl.gui.compat.GuiGraphics;
import org.taumc.celeritas.impl.gui.widgets.AbstractWidget;
import org.taumc.celeritas.impl.util.Dim2i;

/**
 * The settings page for Pintonium, a Celeritas fork for Cleanroom with the {@code celeritas} mod id and Celeritas's
 * package names but an older settings API (names are ITextComponents, controls take
 * {@code org.taumc.celeritas.impl.util.Dim2i} and draw with its own GuiGraphics). This source set is compiled against
 * Pintonium instead of Celeritas, and {@link CeleritasCompat} loads it only after Celeritas's own API was rejected.
 */
public final class PintoniumCompat {
    private PintoniumCompat() {
    }

    /** Adds the page to Pintonium's video settings. Returns why it can't (an API that isn't Pintonium's), or null. */
    public static String register() {
        String problem = problem();
        if (problem != null) return problem;
        OptionGUIConstructionEvent.BUS.addListener(PintoniumCompat::addPage);
        return null;
    }

    private static void addPage(OptionGUIConstructionEvent event) {
        if (CeleritasCompat.pageFailed()) return;
        try {
            event.addPage(new PintoniumConfigPage().build());
        } catch (LinkageError | RuntimeException e) {
            CeleritasCompat.failPage(e);
        }
    }

    /**
     * Everything the page uses, looked up before anything is registered: Pintonium's event bus doesn't catch errors,
     * so a mismatch found while the video settings are being built would crash the game.
     */
    static String problem() {
        try {
            for (String getter : new String[] {"getName", "getTooltip"}) {
                Class<?> type = Option.class.getMethod(getter).getReturnType();
                if (type != ITextComponent.class) return "Option." + getter + " returns " + type.getName() + ", not ITextComponent";
            }
            Control.class.getMethod("createElement", Dim2i.class);
            ControlElement.class.getConstructor(Option.class, Dim2i.class);
            ControlElement.class.getMethod("render", GuiGraphics.class, int.class, int.class, float.class);
            AbstractWidget.class.getDeclaredField("font");
            AbstractWidget.class.getDeclaredMethod("drawString", GuiGraphics.class, ITextComponent.class, int.class, int.class, int.class);
            AbstractWidget.class.getDeclaredMethod("getStringWidth", ITextComponent.class);
            AbstractWidget.class.getDeclaredMethod("playClickSound");
            AbstractWidget.class.getDeclaredMethod("keySelected", int.class);
            Element.class.getMethod("mouseClicked", double.class, double.class, int.class);
            Element.class.getMethod("keyPressed", int.class);
            TickBoxControl.class.getConstructor(Option.class);
            SliderControl.class.getConstructor(Option.class, int.class, int.class, int.class, ControlValueFormatter.class);
            if (ControlValueFormatter.class.getMethod("format", int.class).getReturnType() != TextComponent.class) {
                return "ControlValueFormatter.format doesn't return " + TextComponent.class.getName();
            }
            TextComponent.class.getMethod("translatable", String.class, Object[].class);
            OptionImpl.class.getMethod("createBuilder", Class.class, OptionStorage.class);
            Class<?> builder = OptionImpl.Builder.class;
            builder.getMethod("setId", OptionIdentifier.class);
            builder.getMethod("setName", ITextComponent.class);
            builder.getMethod("setTooltip", ITextComponent.class);
            builder.getMethod("setControl", Function.class);
            builder.getMethod("setEnabledPredicate", BooleanSupplier.class);
            builder.getMethod("setBinding", BiConsumer.class, Function.class);
            OptionGroup.class.getMethod("createBuilder");
            OptionPage.class.getConstructor(OptionIdentifier.class, ITextComponent.class, ImmutableList.class);
            OptionIdentifier.class.getMethod("create", String.class, String.class, Class.class);
            OptionGUIConstructionEvent.class.getField("BUS");
            OptionGUIConstructionEvent.class.getMethod("addPage", OptionPage.class);
            return null;
        } catch (ReflectiveOperationException | LinkageError e) {
            return e.toString();
        }
    }
}
