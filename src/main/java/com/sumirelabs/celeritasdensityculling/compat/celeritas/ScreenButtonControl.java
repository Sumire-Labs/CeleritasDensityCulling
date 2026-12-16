package com.sumirelabs.celeritasdensityculling.compat.celeritas;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.embeddedt.embeddium.impl.util.Dim2i;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.ControlElement;
import org.taumc.celeritas.api.options.structure.Option;

/**
 * A row that opens another screen when clicked: what Sodium's config API calls an external button option, which
 * Celeritas's controls (tick box, cycling, slider) have no equivalent of. The option's value is unused.
 */
final class ScreenButtonControl implements Control<Boolean> {
    private static final TextComponent ARROW = TextComponent.literal(">");

    private final Option<Boolean> option;
    private final Runnable open;

    ScreenButtonControl(Option<Boolean> option, Runnable open) {
        this.option = option;
        this.open = open;
    }

    @Override
    public Option<Boolean> getOption() {
        return option;
    }

    @Override
    public ControlElement<Boolean> createElement(Dim2i dim) {
        return new Element(option, dim, open);
    }

    @Override
    public int getMaxWidth() {
        return 30;
    }

    private static final class Element extends ControlElement<Boolean> {
        private final Runnable open;

        Element(Option<Boolean> option, Dim2i dim, Runnable open) {
            super(option, dim);
            this.open = open;
        }

        @Override
        public void render(DrawContext drawContext, int mouseX, int mouseY, float delta) {
            super.render(drawContext, mouseX, mouseY, delta);
            int color = option.isAvailable() ? 0xFFFFFFFF : 0xFFAAAAAA;
            drawContext.drawString(ARROW, dim.getLimitX() - 6 - drawContext.getStringWidth(">"), dim.getCenterY() - 4, color);
        }

        @Override
        public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
            if (option.isAvailable() && button == 0 && dim.containsCursor(mouseX, mouseY)) {
                context.playClickSound();
                open.run();
                return true;
            }
            return false;
        }
    }
}
