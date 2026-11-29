package com.thehollow.client;

import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

/** Click or drag to set a number between min and max, snapped to step. */
public class ValueSlider extends ClickableWidget {
    private final String label;
    private final double min;
    private final double max;
    private final double step;
    private final DoubleSupplier getter;
    private final DoubleConsumer setter;

    public ValueSlider(int x, int y, int width, int height, String label, double min, double max, double step,
                       DoubleSupplier getter, DoubleConsumer setter) {
        super(x, y, width, height, Text.literal(label));
        this.label = label;
        this.min = min;
        this.max = max;
        this.step = step;
        this.getter = getter;
        this.setter = setter;
    }

    private String format(double value) {
        if (this.step >= 1.0) {
            return String.valueOf(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
        double value = this.getter.getAsDouble();
        double ratio = Math.max(0.0, Math.min(1.0, (value - this.min) / (this.max - this.min)));
        int x = this.getX();
        int y = this.getY();
        int w = this.getWidth();
        int h = this.getHeight();
        boolean hot = this.isHovered();

        context.fill(x, y, x + w, y + h, 0xFF120408);
        int filled = (int) ((w - 2) * ratio);
        context.fill(x + 1, y + 1, x + 1 + filled, y + h - 1, hot ? 0xFFB01028 : 0xFF7A0C1E);
        context.drawBorder(x, y, w, h, hot ? HollowTheme.NEON : HollowTheme.CRIMSON_DIM);
        context.drawCenteredTextWithShadow(textRenderer, this.label + ": " + format(value),
                x + w / 2, y + (h - 8) / 2, HollowTheme.TEXT);
    }

    private void setFromMouse(double mouseX) {
        double ratio = Math.max(0.0, Math.min(1.0, (mouseX - (this.getX() + 1)) / (double) (this.getWidth() - 2)));
        double raw = this.min + ratio * (this.max - this.min);
        double stepped = Math.round(raw / this.step) * this.step;
        stepped = Math.max(this.min, Math.min(this.max, stepped));
        stepped = this.step >= 1.0 ? Math.round(stepped) : Math.round(stepped * 1000.0) / 1000.0;
        this.setter.accept(stepped);
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        setFromMouse(mouseX);
    }

    @Override
    public void onDrag(double mouseX, double mouseY, double deltaX, double deltaY) {
        setFromMouse(mouseX);
    }

    @Override
    public void appendClickableNarrations(NarrationMessageBuilder builder) {}
}
