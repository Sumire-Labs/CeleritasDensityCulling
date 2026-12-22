package com.sumirelabs.celeritasdensityculling.compat.pintonium;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.ControlElement;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.impl.gui.compat.GuiGraphics;
import org.taumc.celeritas.impl.util.Dim2i;

/** A row that opens another screen when clicked, like the Celeritas page's ScreenButtonControl. The value is unused. */
final class PintoniumScreenButtonControl implements Control<Boolean> {
    private static final ITextComponent ARROW = new TextComponentString(">");

    private final Option<Boolean> option;
    private final Runnable open;

    PintoniumScreenButtonControl(Option<Boolean> option, Runnable open) {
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
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            super.render(graphics, mouseX, mouseY, delta);
            int color = option.isAvailable() ? 0xFFFFFFFF : 0xFFAAAAAA;
            drawString(graphics, ARROW, dim.getLimitX() - 6 - getStringWidth(ARROW), dim.getCenterY() - 4, color);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (option.isAvailable() && button == 0 && dim.containsCursor(mouseX, mouseY)) {
                playClickSound();
                open.run();
                return true;
            }
            return false;
        }
    }
}
