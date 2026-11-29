package com.thehollow.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

/** Shared look for every Hollow screen: near-black panel, crimson border with a slow neon pulse. */
public final class HollowTheme {
    public static final int NEON = 0xFFFF2A45;
    public static final int CRIMSON = 0xFFC4122B;
    public static final int CRIMSON_DIM = 0xFF6E0F1D;
    public static final int PANEL = 0xF2070105;
    public static final int TEXT = 0xFFF3DADD;
    public static final int MUTED = 0xFFA07880;

    private HollowTheme() {}

    public static void drawPanel(DrawContext context, int x, int y, int w, int h) {
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 450.0);
        for (int i = 4; i >= 1; i--) {
            int alpha = (int) ((18.0 + 40.0 * pulse) / i);
            context.drawBorder(x - i, y - i, w + 2 * i, h + 2 * i, (alpha << 24) | 0xFF2A45);
        }
        context.fill(x, y, x + w, y + h, PANEL);
        context.fillGradient(x, y, x + w, y + 34, 0xFF3A0610, 0x00070105);
        context.drawBorder(x, y, w, h, CRIMSON);
        // bright corner marks
        context.fill(x, y, x + 14, y + 2, NEON);
        context.fill(x, y, x + 2, y + 14, NEON);
        context.fill(x + w - 14, y + h - 2, x + w, y + h, NEON);
        context.fill(x + w - 2, y + h - 14, x + w, y + h, NEON);
    }

    /** Big centered title. */
    public static void drawTitle(DrawContext context, TextRenderer textRenderer, Text title, int centerX, int y) {
        MatrixStack matrices = context.getMatrices();
        matrices.push();
        matrices.translate((float) centerX, (float) y, 0.0f);
        matrices.scale(1.5f, 1.5f, 1.0f);
        context.drawCenteredTextWithShadow(textRenderer, title, 0, 0, NEON);
        matrices.pop();
    }
}
