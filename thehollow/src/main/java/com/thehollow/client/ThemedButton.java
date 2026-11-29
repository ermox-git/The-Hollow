package com.thehollow.client;

import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

/** Flat dark button with a crimson border. With a subtitle it becomes a small card. */
public class ThemedButton extends ClickableWidget {
    private final String subtitle;
    private final boolean selected;
    private final Runnable onPress;

    public ThemedButton(int x, int y, int width, int height, Text label, String subtitle,
                        boolean selected, Runnable onPress) {
        super(x, y, width, height, label);
        this.subtitle = subtitle;
        this.selected = selected;
        this.onPress = onPress;
    }

    @Override
    public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
        boolean hot = this.isHovered() || this.selected;
        int x = this.getX();
        int y = this.getY();
        int w = this.getWidth();
        int h = this.getHeight();

        context.fill(x, y, x + w, y + h, hot ? 0xFF2A0610 : 0xFF120408);
        context.drawBorder(x, y, w, h, hot ? HollowTheme.NEON : HollowTheme.CRIMSON_DIM);
        if (this.selected) {
            context.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, HollowTheme.NEON);
        }

        int titleColor = hot ? HollowTheme.NEON : HollowTheme.TEXT;
        if (this.subtitle == null) {
            context.drawCenteredTextWithShadow(textRenderer, this.getMessage(), x + w / 2, y + (h - 8) / 2, titleColor);
        } else {
            context.drawTextWithShadow(textRenderer, this.getMessage(), x + 8, y + 6, titleColor);
            List<OrderedText> lines = textRenderer.wrapLines(Text.literal(this.subtitle), w - 16);
            int lineY = y + 19;
            for (int i = 0; i < lines.size() && i < 2; i++) {
                context.drawTextWithShadow(textRenderer, lines.get(i), x + 8, lineY, HollowTheme.MUTED);
                lineY += 10;
            }
        }
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        this.onPress.run();
    }

    @Override
    public void appendClickableNarrations(NarrationMessageBuilder builder) {}
}
