package com.thehollow.client;

import com.thehollow.HollowConfig;
import com.thehollow.PowerNetworking.SelectPowerPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Menu shown when you right-click the Hollow Relic. */
public class PowerSelectScreen extends Screen {
    private static final String[] NAMES = {"Reaper's Edge", "Wall Rune", "Stillness Orb"};

    private int px;
    private int py;
    private int pw;
    private int ph;

    public PowerSelectScreen() {
        super(Text.literal("Hollow Relic"));
    }

    private static String[] tips() {
        HollowConfig c = HollowConfig.get();
        return new String[] {
                "A sword that instantly kills what it hits. " + c.powers.reaperCooldownSeconds + "s cooldown.",
                "A rune that raises a wall for " + c.powers.wallDurationSeconds + "s. "
                        + c.powers.wallCooldownSeconds + "s cooldown.",
                "An orb that freezes everything within " + c.powers.orbRadius + " blocks for "
                        + c.powers.orbFreezeSeconds + "s. " + c.powers.orbCooldownSeconds + "s cooldown."
        };
    }

    @Override
    protected void init() {
        this.pw = Math.min(300, this.width - 20);
        this.ph = 218;
        this.px = (this.width - this.pw) / 2;
        this.py = Math.max(4, (this.height - this.ph) / 2);

        String[] tips = tips();
        for (int i = 0; i < NAMES.length; i++) {
            final int index = i;
            this.addDrawableChild(new ThemedButton(this.px + 10, this.py + 44 + i * 52, this.pw - 20, 44,
                    Text.literal(NAMES[i]), tips[i], false, () -> {
                        ClientPlayNetworking.send(new SelectPowerPayload(index));
                        this.close();
                    }));
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        HollowTheme.drawPanel(context, this.px, this.py, this.pw, this.ph);
        HollowTheme.drawTitle(context, this.textRenderer, this.title, this.width / 2, this.py + 8);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Choose carefully: the relic will shatter"),
                this.width / 2, this.py + 27, HollowTheme.MUTED);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
