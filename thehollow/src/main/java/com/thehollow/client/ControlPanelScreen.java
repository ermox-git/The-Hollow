package com.thehollow.client;

import com.thehollow.ConfigNetworking.ApplyConfigPayload;
import com.thehollow.HollowConfig;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** /thehollow panel: edit the stats of every Hollow monster and power, live. */
public class ControlPanelScreen extends Screen {
    private static final String[] TABS = {"Watcher", "Mini", "Titan", "Titan 2", "Powers", "Dread"};
    private static final int ROWS_PER_COLUMN = 4;

    private final HollowConfig working;
    private int tab = 0;
    private boolean needsRebuild = false;
    private Text status = Text.empty();

    private int px;
    private int py;
    private int pw;
    private int ph;
    private int rowIndex;
    private int rowTotal;

    public ControlPanelScreen(String json) {
        super(Text.literal("Hollow Control Panel"));
        this.working = HollowConfig.fromJson(json);
    }

    @Override
    protected void init() {
        build();
    }

    @Override
    public void tick() {
        if (this.needsRebuild) {
            this.needsRebuild = false;
            build();
        }
    }

    private void build() {
        this.clearChildren();
        this.pw = Math.min(400, this.width - 20);
        this.ph = 216;
        this.px = (this.width - this.pw) / 2;
        this.py = Math.max(4, (this.height - this.ph) / 2);

        int tabWidth = (this.pw - 20) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            this.addDrawableChild(new ThemedButton(this.px + 10 + i * tabWidth, this.py + 38, tabWidth - 2, 18,
                    Text.literal(TABS[i]), null, this.tab == i, () -> {
                        this.tab = index;
                        this.needsRebuild = true;
                    }));
        }

        this.rowIndex = 0;
        switch (this.tab) {
            case 0 -> watcherRows();
            case 1 -> miniRows();
            case 2 -> titanRows();
            case 3 -> titanTwoRows();
            case 4 -> powerRows();
            default -> dreadRows();
        }

        int footerY = this.py + this.ph - 28;
        int footerWidth = (this.pw - 40) / 3;
        this.addDrawableChild(new ThemedButton(this.px + 10, footerY, footerWidth, 20, Text.literal("Apply to world"), null, true, () -> {
            ClientPlayNetworking.send(new ApplyConfigPayload(this.working.toJson()));
            this.status = Text.literal("Sent. The server will confirm in the action bar.");
        }));
        this.addDrawableChild(new ThemedButton(this.px + 20 + footerWidth, footerY, footerWidth, 20, Text.literal("Reset this tab"), null, false, this::resetTab));
        this.addDrawableChild(new ThemedButton(this.px + 30 + 2 * footerWidth, footerY, footerWidth, 20, Text.literal("Close"), null, false, this::close));
    }

    private void resetTab() {
        switch (this.tab) {
            case 0 -> this.working.watcher = new HollowConfig.WatcherCfg();
            case 1 -> this.working.mini = new HollowConfig.MiniCfg();
            case 2, 3 -> this.working.titan = new HollowConfig.TitanCfg();
            case 4 -> this.working.powers = new HollowConfig.PowersCfg();
            default -> this.working.dread = new HollowConfig.DreadCfg();
        }
        this.status = Text.literal("Tab reset to defaults. Press Apply to keep it.");
        this.needsRebuild = true;
    }

    // ------------------------------------------------------------------ tabs

    private void watcherRows() {
        HollowConfig.WatcherCfg c = this.working.watcher;
        this.rowTotal = 6;
        slider("Max health", 1, 500, 1, () -> c.maxHealth, v -> c.maxHealth = v);
        slider("Speed", 0.05, 1.0, 0.01, () -> c.speed, v -> c.speed = v);
        slider("Attack damage", 0, 40, 0.5, () -> c.attackDamage, v -> c.attackDamage = v);
        slider("Enraged speed", 0.05, 1.2, 0.01, () -> c.enragedSpeed, v -> c.enragedSpeed = v);
        slider("Enraged damage", 0, 60, 0.5, () -> c.enragedAttackDamage, v -> c.enragedAttackDamage = v);
        slider("Spawn weight (restart)", 0, 20, 1, () -> c.spawnWeight, v -> c.spawnWeight = (int) Math.round(v));
    }

    private void miniRows() {
        HollowConfig.MiniCfg c = this.working.mini;
        this.rowTotal = 3;
        slider("Max health", 1, 100, 1, () -> c.maxHealth, v -> c.maxHealth = v);
        slider("Damage x (of Watcher)", 0, 2, 0.05, () -> c.damageMultiplier, v -> c.damageMultiplier = v);
        slider("Speed x (of Watcher)", 0.05, 2, 0.05, () -> c.speedMultiplier, v -> c.speedMultiplier = v);
    }

    private void titanTwoRows() {
        HollowConfig.TitanCfg c = this.working.titan;
        this.rowTotal = 3;
        slider("Slam cooldown (ticks)", 20, 600, 10, () -> c.slamCooldownTicks, v -> c.slamCooldownTicks = (int) Math.round(v));
        slider("Attacks before stun (0=off)", 0, 15, 1, () -> c.attacksBeforeStun, v -> c.attacksBeforeStun = (int) Math.round(v));
        slider("Stun length (ticks)", 20, 400, 10, () -> c.stunTicks, v -> c.stunTicks = (int) Math.round(v));
    }

    private void titanRows() {
        HollowConfig.TitanCfg c = this.working.titan;
        this.rowTotal = 8;
        slider("Max health", 50, 3000, 10, () -> c.maxHealth, v -> c.maxHealth = v);
        slider("Boulder damage", 0, 40, 0.5, () -> c.boulderDamage, v -> c.boulderDamage = (float) v);
        slider("Slam damage", 0, 60, 0.5, () -> c.slamDamage, v -> c.slamDamage = (float) v);
        slider("Throw delay (ticks)", 5, 200, 5, () -> c.throwCooldownTicks, v -> c.throwCooldownTicks = (int) Math.round(v));
        slider("Enraged throw delay", 5, 200, 5, () -> c.enragedThrowCooldownTicks, v -> c.enragedThrowCooldownTicks = (int) Math.round(v));
        slider("Summon delay (ticks)", 20, 600, 10, () -> c.summonCooldownTicks, v -> c.summonCooldownTicks = (int) Math.round(v));
        slider("Enraged summon delay", 20, 600, 10, () -> c.enragedSummonCooldownTicks, v -> c.enragedSummonCooldownTicks = (int) Math.round(v));
        slider("Max minions", 0, 20, 1, () -> c.maxMinions, v -> c.maxMinions = (int) Math.round(v));
    }

    private void powerRows() {
        HollowConfig.PowersCfg c = this.working.powers;
        this.rowTotal = 6;
        slider("Reaper cooldown (s)", 0, 300, 5, () -> c.reaperCooldownSeconds, v -> c.reaperCooldownSeconds = (int) Math.round(v));
        slider("Wall lasts (s)", 1, 180, 1, () -> c.wallDurationSeconds, v -> c.wallDurationSeconds = (int) Math.round(v));
        slider("Wall cooldown (s)", 0, 120, 1, () -> c.wallCooldownSeconds, v -> c.wallCooldownSeconds = (int) Math.round(v));
        slider("Orb radius", 1, 128, 1, () -> c.orbRadius, v -> c.orbRadius = (int) Math.round(v));
        slider("Orb freeze (s)", 1, 60, 1, () -> c.orbFreezeSeconds, v -> c.orbFreezeSeconds = (int) Math.round(v));
        slider("Orb cooldown (s)", 0, 300, 5, () -> c.orbCooldownSeconds, v -> c.orbCooldownSeconds = (int) Math.round(v));
    }

    private void dreadRows() {
        HollowConfig.DreadCfg c = this.working.dread;
        this.rowTotal = 4;
        toggle("Heartbeat", () -> c.heartbeat, v -> c.heartbeat = v);
        toggle("Darkness pulses", () -> c.darknessPulses, v -> c.darknessPulses = v);
        toggle("Torch snuffing", () -> c.torchSnuffing, v -> c.torchSnuffing = v);
        toggle("Ambient scares", () -> c.ambientScares, v -> c.ambientScares = v);
    }

    // ------------------------------------------------------------------ row helpers

    private int[] nextSlot() {
        boolean twoColumns = this.rowTotal > ROWS_PER_COLUMN;
        int columnWidth = twoColumns ? (this.pw - 30) / 2 : this.pw - 20;
        int column = this.rowIndex / ROWS_PER_COLUMN;
        int row = this.rowIndex % ROWS_PER_COLUMN;
        this.rowIndex++;
        return new int[] {this.px + 10 + column * (columnWidth + 10), this.py + 64 + row * 26, columnWidth};
    }

    private void slider(String label, double min, double max, double step, DoubleSupplier getter, DoubleConsumer setter) {
        int[] slot = nextSlot();
        this.addDrawableChild(new ValueSlider(slot[0], slot[1], slot[2], 20, label, min, max, step, getter, setter));
    }

    private void toggle(String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        int[] slot = nextSlot();
        String text = label + ": " + (getter.getAsBoolean() ? "ON" : "OFF");
        this.addDrawableChild(new ThemedButton(slot[0], slot[1], slot[2], 20, Text.literal(text), null, getter.getAsBoolean(), () -> {
            setter.accept(!getter.getAsBoolean());
            this.needsRebuild = true;
        }));
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        HollowTheme.drawPanel(context, this.px, this.py, this.pw, this.ph);
        HollowTheme.drawTitle(context, this.textRenderer, this.title, this.width / 2, this.py + 8);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Applies to every monster, instantly. Operators only."),
                this.width / 2, this.py + 25, HollowTheme.MUTED);
        context.drawCenteredTextWithShadow(this.textRenderer, this.status,
                this.width / 2, this.py + this.ph - 42, HollowTheme.TEXT);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
