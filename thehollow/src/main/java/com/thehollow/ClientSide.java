package com.thehollow;

import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

// ===== ControlPanelScreen =====
/** /thehollow panel: edit the stats of every Hollow monster and power, live. */
class ControlPanelScreen extends Screen {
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

// ===== HollowTheme =====
/** Shared look for every Hollow screen: near-black panel, crimson border with a slow neon pulse. */
final class HollowTheme {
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

// ===== PowerSelectScreen =====
/** Menu shown when you right-click the Hollow Relic. */
class PowerSelectScreen extends Screen {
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

// ===== ThemedButton =====
/** Flat dark button with a crimson border. With a subtitle it becomes a small card. */
class ThemedButton extends ClickableWidget {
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

// ===== ValueSlider =====
/** Click or drag to set a number between min and max, snapped to step. */
class ValueSlider extends ClickableWidget {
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

// ===== WatcherModel =====
/** Tall, gaunt figure: tiny cocked head with a hanging jaw, ribs, and arms that reach the knees. */
class WatcherModel<T extends HostileEntity> extends SinglePartEntityModel<T> {
    public static final EntityModelLayer LAYER =
            new EntityModelLayer(Identifier.of(TheHollow.MOD_ID, "watcher"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;

    public WatcherModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.leftArm = root.getChild("left_arm");
        this.rightArm = root.getChild("right_arm");
        this.leftLeg = root.getChild("left_leg");
        this.rightLeg = root.getChild("right_leg");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        ModelPartData head = root.addChild("head",
                ModelPartBuilder.create().uv(0, 0).cuboid(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f),
                ModelTransform.pivot(0.0f, -12.0f, 0.0f));
        head.addChild("jaw",
                ModelPartBuilder.create().uv(32, 0).cuboid(-3.0f, 0.0f, -3.0f, 6.0f, 4.0f, 6.0f),
                ModelTransform.pivot(0.0f, -1.0f, 0.0f));

        root.addChild("body",
                ModelPartBuilder.create().uv(0, 16).cuboid(-3.0f, 0.0f, -1.5f, 6.0f, 14.0f, 3.0f),
                ModelTransform.pivot(0.0f, -12.0f, 0.0f));

        root.addChild("right_arm",
                ModelPartBuilder.create().uv(24, 16).cuboid(-1.0f, 0.0f, -1.0f, 2.0f, 24.0f, 2.0f),
                ModelTransform.pivot(-4.0f, -11.0f, 0.0f));
        root.addChild("left_arm",
                ModelPartBuilder.create().uv(24, 16).cuboid(-1.0f, 0.0f, -1.0f, 2.0f, 24.0f, 2.0f),
                ModelTransform.pivot(4.0f, -11.0f, 0.0f));

        root.addChild("right_leg",
                ModelPartBuilder.create().uv(44, 16).cuboid(-1.0f, 0.0f, -1.0f, 2.0f, 22.0f, 2.0f),
                ModelTransform.pivot(-1.5f, 2.0f, 0.0f));
        root.addChild("left_leg",
                ModelPartBuilder.create().uv(44, 16).cuboid(-1.0f, 0.0f, -1.0f, 2.0f, 22.0f, 2.0f),
                ModelTransform.pivot(1.5f, 2.0f, 0.0f));

        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public void setAngles(T entity, float limbAngle, float limbDistance,
                          float animationProgress, float headYaw, float headPitch) {
        float rad = (float) Math.PI / 180.0f;
        int state = entity instanceof WatcherEntity watcher ? watcher.getRageState() : WatcherEntity.CALM;

        this.head.yaw = headYaw * rad;
        this.head.pitch = headPitch * rad;
        this.head.roll = 0.28f; // permanently cocked head
        this.jaw.pitch = 0.35f + 0.12f * MathHelper.sin(animationProgress * 0.15f);

        float swing = MathHelper.cos(limbAngle * 0.6662f) * 1.2f * limbDistance;
        this.rightLeg.pitch = swing;
        this.leftLeg.pitch = -swing;
        this.rightArm.pitch = -swing * 0.4f;
        this.leftArm.pitch = swing * 0.4f;
        this.rightArm.roll = 0.06f + 0.04f * MathHelper.cos(animationProgress * 0.09f);
        this.leftArm.roll = -0.06f - 0.04f * MathHelper.cos(animationProgress * 0.09f + 1.3f);

        // calm Watcher: slow breathing, and rare sharp head twitches
        this.head.pitch += 0.03f * MathHelper.sin(animationProgress * 0.1f);
        float twitch = MathHelper.sin(animationProgress * 0.31f) * MathHelper.sin(animationProgress * 0.17f);
        if (twitch > 0.9f) {
            this.head.roll += 0.45f * MathHelper.sin(animationProgress * 6.0f);
            this.head.yaw += 0.25f * MathHelper.sin(animationProgress * 9.0f);
        }
        // Lost Souls (anything that is not a real Watcher) hover and bob
        if (!(entity instanceof WatcherEntity)) {
            this.root.pivotY = 1.5f * MathHelper.sin(animationProgress * 0.2f) - 1.0f;
        }

        if (state == WatcherEntity.ROARING) {
            // head thrown back, jaw wide, arms flung up and trembling
            float shake = MathHelper.sin(animationProgress * 1.8f) * 0.12f;
            this.head.pitch = -0.9f;
            this.head.roll = shake;
            this.jaw.pitch = 1.2f + shake;
            this.rightArm.pitch = -2.7f + shake;
            this.leftArm.pitch = -2.7f - shake;
            this.rightArm.roll = 0.6f;
            this.leftArm.roll = -0.6f;
        } else if (state == WatcherEntity.ENRAGED) {
            // arms reaching forward, jaw hanging open, faster stride
            float claw = MathHelper.sin(animationProgress * 0.9f) * 0.15f;
            this.head.roll = 0.0f;
            this.jaw.pitch = 0.9f;
            this.rightArm.pitch = -1.5f + claw;
            this.leftArm.pitch = -1.5f - claw;
            this.rightArm.roll = 0.1f;
            this.leftArm.roll = -0.1f;
            float run = MathHelper.cos(limbAngle * 0.9f) * 1.5f * limbDistance;
            this.rightLeg.pitch = run;
            this.leftLeg.pitch = -run;
        }
    }

    @Override
    public ModelPart getPart() {
        return this.root;
    }
}

// ===== HollowWatcherModel =====
/**
 * The Watcher's body, built from the Blockbench model "thewatcher.bbmodel" (128x128 texture).
 * The cubes were converted automatically: Blockbench's front (-x) is turned to face forward by the
 * "orient" part, and the legs, arms, torso, head and jaw are separate parts so they can animate.
 */
class HollowWatcherModel extends SinglePartEntityModel<WatcherEntity> {
    public static final EntityModelLayer LAYER =
            new EntityModelLayer(Identifier.of(TheHollow.MOD_ID, "hollow_watcher"), "main");

    private final ModelPart root;
    private final ModelPart orient;
    private final ModelPart head;
    private final ModelPart mouth;
    private final ModelPart legsA;
    private final ModelPart legsB;
    private final ModelPart armsA;
    private final ModelPart armsB;
    /** Colour multiplier (ARGB): this is how the Stalker, the Brute and the enraged look are made from one texture. */
    private int tint = 0xFFFFFFFF;

    public HollowWatcherModel(ModelPart root) {
        this.root = root;
        this.orient = root.getChild("orient");
        this.head = this.orient.getChild("head");
        this.mouth = this.head.getChild("mouth");
        this.legsA = this.orient.getChild("legsA");
        this.legsB = this.orient.getChild("legsB");
        this.armsA = this.orient.getChild("armsA");
        this.armsB = this.orient.getChild("armsB");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        ModelPartData orient = root.addChild("orient", ModelPartBuilder.create(),
                ModelTransform.of(0f, 0.0f, 1f, 0.0f, (float) (Math.PI / 2.0), 0.0f));
        ModelPartData torso = orient.addChild("torso", ModelPartBuilder.create(), ModelTransform.pivot(2.5f, -13.5f, 0f));
        torso.addChild("torso_0", ModelPartBuilder.create().uv(0, 11).cuboid(-2f, -13f, -2f, 4f, 19f, 4f), ModelTransform.of(0f, 0f, 0f, 0f, 0f, 0.1745f));
        ModelPartData legsA = orient.addChild("legsA", ModelPartBuilder.create(), ModelTransform.pivot(0f, 18f, -7f));
        legsA.addChild("legsA_0", ModelPartBuilder.create().uv(0, 34).cuboid(-2f, -7f, -2f, 4f, 13f, 4f), ModelTransform.of(0f, 0f, 0f, 0f, 0f, -0.3054f));
        legsA.addChild("legsA_1", ModelPartBuilder.create().uv(52, 75).cuboid(-0.6127f, -11.2996f, -1f, 2f, 6f, 2f), ModelTransform.of(-1f, 9f, -3f, -0.6775f, -0.5214f, 1.0165f));
        legsA.addChild("legsA_2", ModelPartBuilder.create().uv(72, 56).cuboid(-1.1032f, -6.3237f, -1f, 2f, 6f, 2f), ModelTransform.of(2f, 6f, 0f, 0f, 0f, 0.829f));
        legsA.addChild("legsA_3", ModelPartBuilder.create().uv(60, 72).cuboid(-1.1032f, -6.3237f, -1f, 2f, 6f, 2f), ModelTransform.of(5f, 2f, 0f, 0f, 0f, 2.2253f));
        legsA.addChild("legsA_4", ModelPartBuilder.create().uv(64, 56).cuboid(-5.9183f, -7.6708f, -1f, 2f, 6f, 2f), ModelTransform.of(1f, 5f, -2f, 0.4295f, -0.3093f, 2.1573f));
        legsA.addChild("legsA_5", ModelPartBuilder.create().uv(44, 75).cuboid(-0.6127f, -11.2996f, -1f, 2f, 6f, 2f), ModelTransform.of(-2f, 9f, 0f, 0.4024f, 0.3446f, 0.9f));
        legsA.addChild("legsA_6", ModelPartBuilder.create().uv(64, 64).cuboid(-5.9183f, -7.6708f, -1f, 2f, 6f, 2f), ModelTransform.of(1f, 5f, -1f, -0.7136f, 0.4655f, 2.0491f));
        legsA.addChild("legsA_7", ModelPartBuilder.create().uv(16, 47).cuboid(-2f, -7f, -2f, 4f, 13f, 4f), ModelTransform.of(-0.5f, -11.5f, 0f, 0f, 0f, 0.3054f));
        legsA.addChild("legsA_8", ModelPartBuilder.create().uv(48, 17).cuboid(-2f, -7f, -2f, 4f, 13f, 4f), ModelTransform.of(1.5f, -21.5f, 3f, -0.6545f, 0f, 0f));
        ModelPartData legsB = orient.addChild("legsB", ModelPartBuilder.create(), ModelTransform.pivot(0f, 18f, 7f));
        legsB.addChild("legsB_0", ModelPartBuilder.create().uv(32, 47).cuboid(-2f, -7f, -2f, 4f, 13f, 4f), ModelTransform.of(0f, 0f, 0f, 0f, 0f, -0.3054f));
        legsB.addChild("legsB_1", ModelPartBuilder.create().uv(52, 67).cuboid(-1.1032f, -6.3237f, -1f, 2f, 6f, 2f), ModelTransform.of(2f, 6f, 0f, 0f, 0f, 0.829f));
        legsB.addChild("legsB_2", ModelPartBuilder.create().uv(36, 72).cuboid(-1.1032f, -6.3237f, -1f, 2f, 6f, 2f), ModelTransform.of(5f, 2f, 0f, 0f, 0f, 2.2253f));
        legsB.addChild("legsB_3", ModelPartBuilder.create().uv(36, 0).cuboid(-5.9183f, -7.6708f, -1f, 2f, 6f, 2f), ModelTransform.of(1f, 5f, -2f, 0.4295f, -0.3093f, 2.1573f));
        legsB.addChild("legsB_4", ModelPartBuilder.create().uv(0, 75).cuboid(-0.6127f, -11.2996f, -1f, 2f, 6f, 2f), ModelTransform.of(-2f, 9f, 0f, 0.4024f, 0.3446f, 0.9f));
        legsB.addChild("legsB_5", ModelPartBuilder.create().uv(36, 64).cuboid(-5.9183f, -7.6708f, -1f, 2f, 6f, 2f), ModelTransform.of(1f, 5f, -1f, -0.7136f, 0.4655f, 2.0491f));
        legsB.addChild("legsB_6", ModelPartBuilder.create().uv(8, 75).cuboid(-0.6127f, -11.2996f, -1f, 2f, 6f, 2f), ModelTransform.of(-1f, 9f, -3f, -0.6775f, -0.5214f, 1.0165f));
        legsB.addChild("legsB_7", ModelPartBuilder.create().uv(48, 34).cuboid(-2f, -7f, -2f, 4f, 13f, 4f), ModelTransform.of(1.5f, -21.5f, -3f, 0.6545f, 0f, 0f));
        legsB.addChild("legsB_8", ModelPartBuilder.create().uv(48, 0).cuboid(-2f, -7f, -2f, 4f, 13f, 4f), ModelTransform.of(-0.5f, -11.5f, 0f, 0f, 0f, 0.3054f));
        ModelPartData armsA = orient.addChild("armsA", ModelPartBuilder.create(), ModelTransform.pivot(7.5f, 1.5f, -9f));
        armsA.addChild("armsA_0", ModelPartBuilder.create().uv(32, 29).cuboid(-2f, -8f, -2f, 4f, 14f, 4f), ModelTransform.of(0f, 0f, 0f, 0f, 0f, -0.48f));
        armsA.addChild("armsA_1", ModelPartBuilder.create().uv(0, 51).cuboid(-2f, -6f, -2f, 4f, 12f, 4f), ModelTransform.of(-3f, -22f, 4f, -0.7854f, 0f, 0f));
        armsA.addChild("armsA_2", ModelPartBuilder.create().uv(16, 11).cuboid(-2f, -8f, -2f, 4f, 14f, 4f), ModelTransform.of(-3f, -12f, 0f, 0f, 0f, 0.0436f));
        armsA.addChild("armsA_3", ModelPartBuilder.create().uv(32, 80).cuboid(-1.1978f, -10.6611f, -1.5f, 2f, 6f, 2f), ModelTransform.of(-2.5f, 4.5f, 2f, 0.7194f, -0.0762f, 0.9437f));
        armsA.addChild("armsA_4", ModelPartBuilder.create().uv(0, 67).cuboid(-5.3911f, -6.9838f, -1.5f, 2f, 6f, 2f), ModelTransform.of(0.5f, 1.5f, -2f, 0.0522f, -0.7212f, 2.349f));
        armsA.addChild("armsA_5", ModelPartBuilder.create().uv(68, 72).cuboid(-0.4944f, -5.5304f, -1f, 2f, 6f, 2f), ModelTransform.of(5.5f, 0.5f, 0f, 0f, 0f, 2.2253f));
        armsA.addChild("armsA_6", ModelPartBuilder.create().uv(72, 64).cuboid(-1.7788f, -5.5864f, -1f, 2f, 6f, 2f), ModelTransform.of(2.5f, 4.5f, 0f, 0f, 0f, 0.829f));
        armsA.addChild("armsA_7", ModelPartBuilder.create().uv(8, 67).cuboid(-3.9882f, -4.9407f, -3.1904f, 2f, 6f, 2f), ModelTransform.of(3.5f, 1.5f, 9f, 0.1396f, -0.7806f, 2.2892f));
        armsA.addChild("armsA_8", ModelPartBuilder.create().uv(80, 56).cuboid(-2.9662f, -8.9247f, -3.1904f, 2f, 6f, 2f), ModelTransform.of(-0.5f, 6.5f, 0f, -0.9552f, -0.0248f, 0.9402f));
        ModelPartData armsB = orient.addChild("armsB", ModelPartBuilder.create(), ModelTransform.pivot(7.5f, 1.5f, 9f));
        armsB.addChild("armsB_0", ModelPartBuilder.create().uv(16, 29).cuboid(-2f, -8f, -2f, 4f, 14f, 4f), ModelTransform.of(-3f, -12f, 0f, 0f, 0f, 0.0436f));
        armsB.addChild("armsB_1", ModelPartBuilder.create().uv(32, 11).cuboid(-2f, -8f, -2f, 4f, 14f, 4f), ModelTransform.of(0f, 0f, 0f, 0f, 0f, -0.48f));
        armsB.addChild("armsB_2", ModelPartBuilder.create().uv(48, 51).cuboid(-2f, -6f, -2f, 4f, 12f, 4f), ModelTransform.of(-3f, -22f, -4f, 0.7854f, 0f, 0f));
        armsB.addChild("armsB_3", ModelPartBuilder.create().uv(44, 67).cuboid(-5.3911f, -6.9838f, -1.5f, 2f, 6f, 2f), ModelTransform.of(1.5f, 2.5f, -2f, 0.0522f, -0.7212f, 2.349f));
        armsB.addChild("armsB_4", ModelPartBuilder.create().uv(60, 80).cuboid(-1.1978f, -10.6611f, -1.5f, 2f, 6f, 2f), ModelTransform.of(-1.5f, 5.5f, 2f, 0.7194f, -0.0762f, 0.9437f));
        armsB.addChild("armsB_5", ModelPartBuilder.create().uv(24, 74).cuboid(-0.4944f, -5.5304f, -1f, 2f, 6f, 2f), ModelTransform.of(4.5f, 1.5f, 0f, 0f, 0f, 2.2253f));
        armsB.addChild("armsB_6", ModelPartBuilder.create().uv(16, 74).cuboid(-1.7788f, -5.5864f, -1f, 2f, 6f, 2f), ModelTransform.of(1.5f, 5.5f, 0f, 0f, 0f, 0.829f));
        armsB.addChild("armsB_7", ModelPartBuilder.create().uv(76, 72).cuboid(-3.9882f, -4.9407f, -3.1904f, 2f, 6f, 2f), ModelTransform.of(2.5f, 2.5f, 9f, 0.1396f, -0.7806f, 2.2892f));
        armsB.addChild("armsB_8", ModelPartBuilder.create().uv(80, 64).cuboid(-2.9662f, -8.9247f, -3.1904f, 2f, 6f, 2f), ModelTransform.of(-1.5f, 7.5f, 0f, -0.9552f, -0.0248f, 0.9402f));
        ModelPartData head = orient.addChild("head", ModelPartBuilder.create(), ModelTransform.pivot(1f, -35.5f, 0f));
        head.addChild("head_0", ModelPartBuilder.create().uv(-6, -4).cuboid(-2.5f, -1.5f, -7f, 13f, 2f, 13f), ModelTransform.pivot(0f, 0f, 0f));
        head.addChild("head_1", ModelPartBuilder.create().uv(0, 0).cuboid(-0.5f, -3.5f, -5f, 9f, 4f, 9f), ModelTransform.of(0f, 0f, 0f, 0f, 0f, -0.1309f));
        head.addChild("head_2", ModelPartBuilder.create().uv(64, 0).cuboid(-5f, -22f, -2f, 9f, 9f, 1f), ModelTransform.pivot(4.5f, 21f, -3f));
        head.addChild("head_3", ModelPartBuilder.create().uv(68, 80).cuboid(3f, -19f, 3f, 1f, 3f, 2f), ModelTransform.pivot(4.5f, 21f, -2.75f));
        head.addChild("head_4", ModelPartBuilder.create().uv(64, 41).cuboid(-5f, -15f, 3f, 9f, 2f, 3f), ModelTransform.pivot(4.5f, 21f, -3f));
        head.addChild("head_5", ModelPartBuilder.create().uv(64, 10).cuboid(-5f, -22f, 6f, 9f, 9f, 1f), ModelTransform.pivot(4.5f, 21f, -3f));
        head.addChild("head_6", ModelPartBuilder.create().uv(74, 80).cuboid(3f, -19f, 3f, 1f, 3f, 2f), ModelTransform.pivot(4.5f, 21f, -6.25f));
        head.addChild("head_7", ModelPartBuilder.create().uv(64, 28).cuboid(-5f, -20f, -1f, 8f, 5f, 3f), ModelTransform.pivot(4.5f, 21f, -3f));
        head.addChild("head_8", ModelPartBuilder.create().uv(64, 36).cuboid(-5f, -15f, -1f, 9f, 2f, 3f), ModelTransform.pivot(4.5f, 21f, -3f));
        head.addChild("head_9", ModelPartBuilder.create().uv(16, 64).cuboid(-5f, -22f, 2f, 9f, 9f, 1f), ModelTransform.pivot(4.5f, 21f, -3f));
        head.addChild("head_10", ModelPartBuilder.create().uv(64, 20).cuboid(-5f, -20f, 3f, 8f, 5f, 3f), ModelTransform.pivot(4.5f, 21f, -3f));
        head.addChild("head_11", ModelPartBuilder.create().uv(-6, -4).cuboid(-2.5f, -1.5f, -7f, 13f, 2f, 13f), ModelTransform.pivot(0f, 0f, 0f));
        head.addChild("head_12", ModelPartBuilder.create().uv(64, 46).cuboid(-5f, -22f, -1f, 9f, 2f, 3f), ModelTransform.pivot(4.5f, 21f, -3f));
        head.addChild("head_13", ModelPartBuilder.create().uv(64, 51).cuboid(-5f, -22f, 3f, 9f, 2f, 3f), ModelTransform.pivot(4.5f, 21f, -3f));
        ModelPartData mouth = head.addChild("mouth", ModelPartBuilder.create(), ModelTransform.pivot(0f, 8f, 0f));
        mouth.addChild("mouth_0", ModelPartBuilder.create().uv(8, 34).cuboid(-0.5f, -1.5f, -5f, 9f, 2f, 9f), ModelTransform.of(0f, 0f, 0f, 0f, 0f, 0.4363f));
        return TexturedModelData.of(data, 128, 128);
    }

    @Override
    public void setAngles(WatcherEntity entity, float limbAngle, float limbDistance,
                          float animationProgress, float headYaw, float headPitch) {
        float rad = (float) Math.PI / 180.0f;
        int state = entity.getRageState();
        this.tint = tintFor(entity.getVariant(), state != WatcherEntity.CALM);

        // the model is turned 90 degrees, so its left-right axis is the parts' z axis:
        // nodding is "roll", turning is "yaw", and "pitch" leans the body sideways
        this.orient.pitch = 0.0f;
        this.orient.roll = 0.0f;
        this.head.yaw = headYaw * rad;
        this.head.roll = headPitch * rad;
        this.head.pitch = 0.0f;
        this.mouth.roll = -0.12f + 0.05f * MathHelper.sin(animationProgress * 0.12f);

        float swing = MathHelper.cos(limbAngle * 0.6662f) * 0.7f * limbDistance;
        this.legsA.roll = swing;
        this.legsB.roll = -swing;
        this.armsA.roll = -swing * 0.5f + 0.05f * MathHelper.sin(animationProgress * 0.09f);
        this.armsB.roll = swing * 0.5f - 0.05f * MathHelper.sin(animationProgress * 0.09f + 1.3f);

        // calm Watcher: slow breathing, and rare sharp head twitches
        this.head.roll += 0.04f * MathHelper.sin(animationProgress * 0.1f);
        float twitch = MathHelper.sin(animationProgress * 0.31f) * MathHelper.sin(animationProgress * 0.17f);
        if (twitch > 0.9f) {
            this.head.pitch = 0.35f * MathHelper.sin(animationProgress * 6.0f);
            this.head.yaw += 0.25f * MathHelper.sin(animationProgress * 9.0f);
        }

        if (state == WatcherEntity.ROARING) {
            // head thrown back, jaw wide, arms flung up and trembling
            float shake = MathHelper.sin(animationProgress * 1.8f) * 0.1f;
            this.head.roll = -0.7f;
            this.head.pitch = shake;
            this.mouth.roll = 0.5f + shake;
            this.armsA.roll = -1.9f + shake;
            this.armsB.roll = -1.9f - shake;
            this.orient.pitch = shake * 0.6f;
        } else if (state == WatcherEntity.ENRAGED) {
            // arms reaching forward, jaw hanging open, faster stride
            float claw = MathHelper.sin(animationProgress * 0.9f) * 0.12f;
            this.mouth.roll = 0.3f;
            this.armsA.roll = -1.1f + claw;
            this.armsB.roll = -1.1f - claw;
            float run = MathHelper.cos(limbAngle * 0.9f) * 0.9f * limbDistance;
            this.legsA.roll = run;
            this.legsB.roll = -run;
        }
    }

    private static int tintFor(int variant, boolean enraged) {
        if (variant == WatcherEntity.VARIANT_STALKER) return enraged ? 0xFF46E1EB : 0xFFAAD7FF; // icy blue, teal when enraged
        if (variant == WatcherEntity.VARIANT_BRUTE) return enraged ? 0xFFBE554B : 0xFF968E87;   // dark, dark red when enraged
        return enraged ? 0xFFFF7369 : 0xFFFFFFFF;                                                // bone, red when enraged
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
        int a = (color >>> 24) & 255;
        int r = ((color >> 16) & 255) * ((this.tint >> 16) & 255) / 255;
        int g = ((color >> 8) & 255) * ((this.tint >> 8) & 255) / 255;
        int b = (color & 255) * (this.tint & 255) / 255;
        super.render(matrices, vertices, light, overlay, (a << 24) | (r << 16) | (g << 8) | b);
    }

    @Override
    public ModelPart getPart() {
        return this.root;
    }
}

// ===== MiniWatcherRenderer =====
/** Half-size copy of the Watcher. */
class MiniWatcherRenderer extends MobEntityRenderer<MiniWatcherEntity, WatcherModel<MiniWatcherEntity>> {
    private static final Identifier TEXTURE = Identifier.of(TheHollow.MOD_ID, "textures/entity/mini_watcher.png");

    public MiniWatcherRenderer(EntityRendererFactory.Context context) {
        super(context, new WatcherModel<>(context.getPart(WatcherModel.LAYER)), 0.25f);
    }

    @Override
    protected void scale(MiniWatcherEntity entity, MatrixStack matrices, float amount) {
        matrices.scale(0.5f, 0.5f, 0.5f);
    }

    /** Lost souls are see-through. */
    @Override
    protected RenderLayer getRenderLayer(MiniWatcherEntity entity, boolean showBody, boolean translucent, boolean showOutline) {
        if (showBody) {
            return RenderLayer.getEntityTranslucent(this.getTexture(entity));
        }
        return super.getRenderLayer(entity, showBody, translucent, showOutline);
    }

    @Override
    public Identifier getTexture(MiniWatcherEntity entity) {
        return TEXTURE;
    }
}

// ===== TitanModel =====
/** The Giant: custom Blockbench model (converted from Mojang mappings to Yarn). */
class TitanModel extends SinglePartEntityModel<HollowTitanEntity> {
    public static final EntityModelLayer LAYER =
            new EntityModelLayer(Identifier.of(TheHollow.MOD_ID, "hollow_titan"), "main");

    private final ModelPart root;
    private final ModelPart bbMain;

    /** The six long limbs of the giant; each keeps its modelled pose and moves around it. */
    private static final String[] LIMB_NAMES = {"cube_r9", "cube_r10", "cube_r14", "cube_r15", "cube_r18", "cube_r19"};
    private final ModelPart[] limbs = new ModelPart[LIMB_NAMES.length];
    private final float[] limbBasePitch = new float[LIMB_NAMES.length];
    private final float[] limbBaseRoll = new float[LIMB_NAMES.length];

    public TitanModel(ModelPart root) {
        this.root = root;
        this.bbMain = root.getChild("bb_main");
        for (int i = 0; i < LIMB_NAMES.length; i++) {
            this.limbs[i] = this.bbMain.getChild(LIMB_NAMES[i]);
            this.limbBasePitch[i] = this.limbs[i].pitch;
            this.limbBaseRoll[i] = this.limbs[i].roll;
        }
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        ModelPartData bb_main = root.addChild("bb_main", ModelPartBuilder.create().uv(0, 53).cuboid(-11.0F, -42.0F, -14.0F, 22.0F, 42.0F, 28.0F).uv(0, 381).cuboid(-26.0F, -1.0F, -25.0F, 52.0F, 1.0F, 52.0F),
                ModelTransform.pivot(0.0F, 24.0F, 0.0F));

        ModelPartData cube_r1 = bb_main.addChild("cube_r1", ModelPartBuilder.create().uv(204, 53).cuboid(7.0F, -24.0F, -11.0F, 22.0F, 6.0F, 8.0F),
                ModelTransform.of(0.0F, 21.0F, -87.0F, 0.0F, -1.5272F, 0.0F));

        ModelPartData cube_r2 = bb_main.addChild("cube_r2", ModelPartBuilder.create().uv(0, 123).cuboid(7.0F, -24.0F, -11.0F, 29.0F, 6.0F, 8.0F),
                ModelTransform.of(0.0F, 21.0F, -39.0F, 0.0F, 0.0F, 0.0F));

        ModelPartData cube_r3 = bb_main.addChild("cube_r3", ModelPartBuilder.create().uv(0, 123).cuboid(7.0F, -24.0F, -11.0F, 29.0F, 6.0F, 8.0F),
                ModelTransform.of(2.0F, 21.0F, -40.0F, 0.0F, 0.6109F, 0.0F));

        ModelPartData cube_r4 = bb_main.addChild("cube_r4", ModelPartBuilder.create().uv(204, 67).cuboid(7.0F, -24.0F, -11.0F, 17.0F, 6.0F, 8.0F),
                ModelTransform.of(-13.0F, 21.0F, -85.0F, 0.0F, -1.5272F, 0.0F));

        ModelPartData cube_r5 = bb_main.addChild("cube_r5", ModelPartBuilder.create().uv(204, 67).cuboid(7.0F, -24.0F, -11.0F, 17.0F, 6.0F, 8.0F),
                ModelTransform.of(-13.0F, 21.0F, 44.0F, 0.0F, -1.5272F, 0.0F));

        ModelPartData cube_r6 = bb_main.addChild("cube_r6", ModelPartBuilder.create().uv(204, 53).cuboid(7.0F, -24.0F, -11.0F, 22.0F, 6.0F, 8.0F),
                ModelTransform.of(0.0F, 21.0F, 46.0F, 0.0F, -1.5272F, 0.0F));

        ModelPartData cube_r7 = bb_main.addChild("cube_r7", ModelPartBuilder.create().uv(0, 123).cuboid(7.0F, -24.0F, -11.0F, 29.0F, 6.0F, 8.0F),
                ModelTransform.of(0.0F, 21.0F, 46.0F, 0.0F, -0.6981F, 0.0F));

        ModelPartData cube_r8 = bb_main.addChild("cube_r8", ModelPartBuilder.create().uv(0, 123).cuboid(7.0F, -24.0F, -11.0F, 29.0F, 6.0F, 8.0F),
                ModelTransform.of(0.0F, 21.0F, 46.0F, 0.0F, 0.0F, 0.0F));

        ModelPartData cube_r9 = bb_main.addChild("cube_r9", ModelPartBuilder.create().uv(200, 97).cuboid(-3.0F, -28.0F, -5.0F, 10.0F, 30.0F, 10.0F),
                ModelTransform.of(0.0F, -36.0F, 41.0F, -3.0107F, 0.0F, 0.0F));

        ModelPartData cube_r10 = bb_main.addChild("cube_r10", ModelPartBuilder.create().uv(40, 188).cuboid(-3.0F, -28.0F, -5.0F, 10.0F, 30.0F, 10.0F),
                ModelTransform.of(0.0F, -37.0F, -47.0F, 3.0543F, 0.0F, 0.0F));

        ModelPartData cube_r11 = bb_main.addChild("cube_r11", ModelPartBuilder.create().uv(32, 137).cuboid(10.0F, -24.5F, -14.0F, 1.0F, 3.0F, 3.0F).uv(24, 137).cuboid(10.0F, -24.5F, -38.0F, 1.0F, 3.0F, 3.0F).uv(16, 137).cuboid(10.0F, -24.5F, -34.0F, 1.0F, 3.0F, 3.0F).uv(8, 137).cuboid(10.0F, -24.5F, -30.0F, 1.0F, 3.0F, 3.0F).uv(0, 137).cuboid(10.0F, -24.5F, -26.0F, 1.0F, 3.0F, 3.0F).uv(90, 133).cuboid(10.0F, -24.5F, -22.0F, 1.0F, 3.0F, 3.0F).uv(82, 133).cuboid(10.0F, -24.5F, -18.0F, 1.0F, 3.0F, 3.0F),
                ModelTransform.of(7.0F, -26.0F, 24.0F, 0.0F, 0.0F, 0.1745F));

        ModelPartData cube_r12 = bb_main.addChild("cube_r12", ModelPartBuilder.create().uv(74, 133).cuboid(10.0F, -24.5F, -14.0F, 1.0F, 3.0F, 3.0F).uv(90, 128).cuboid(10.0F, -24.5F, -18.0F, 1.0F, 3.0F, 3.0F).uv(82, 128).cuboid(10.0F, -24.5F, -22.0F, 1.0F, 3.0F, 3.0F).uv(74, 128).cuboid(10.0F, -24.5F, -26.0F, 1.0F, 3.0F, 3.0F).uv(90, 123).cuboid(10.0F, -24.5F, -30.0F, 1.0F, 3.0F, 3.0F).uv(82, 123).cuboid(10.0F, -24.5F, -34.0F, 1.0F, 3.0F, 3.0F).uv(74, 123).cuboid(10.0F, -24.5F, -38.0F, 1.0F, 3.0F, 3.0F).uv(104, 145).cuboid(-11.0F, -22.5F, -38.0F, 22.0F, 8.0F, 28.0F),
                ModelTransform.of(3.0F, -26.0F, 24.0F, 0.0F, 0.0F, 0.3491F));

        ModelPartData cube_r13 = bb_main.addChild("cube_r13", ModelPartBuilder.create().uv(100, 97).cuboid(-11.0F, -35.5F, -14.0F, 22.0F, 21.0F, 28.0F),
                ModelTransform.of(12.0F, -32.0F, 0.0F, 0.0F, 0.0F, -0.0436F));

        ModelPartData cube_r14 = bb_main.addChild("cube_r14", ModelPartBuilder.create().uv(0, 188).cuboid(-3.0F, -28.0F, -5.0F, 10.0F, 30.0F, 10.0F),
                ModelTransform.of(0.0F, -55.0F, 25.0F, -2.4435F, 0.0F, 0.0F));

        ModelPartData cube_r15 = bb_main.addChild("cube_r15", ModelPartBuilder.create().uv(184, 180).cuboid(-3.0F, -28.0F, -5.0F, 10.0F, 30.0F, 10.0F),
                ModelTransform.of(0.0F, -55.0F, 27.0F, 2.4435F, 0.0F, 0.0F));

        ModelPartData cube_r16 = bb_main.addChild("cube_r16", ModelPartBuilder.create().uv(100, 53).cuboid(-13.0F, -40.0F, -11.0F, 30.0F, 22.0F, 22.0F),
                ModelTransform.of(0.0F, 21.0F, 43.0F, 0.0F, 0.0F, 0.0F));

        ModelPartData cube_r17 = bb_main.addChild("cube_r17", ModelPartBuilder.create().uv(0, 145).cuboid(-13.0F, -40.0F, -11.0F, 30.0F, 21.0F, 22.0F),
                ModelTransform.of(0.0F, -38.0F, -47.0F, 3.0543F, 0.0F, 0.0F));

        ModelPartData cube_r18 = bb_main.addChild("cube_r18", ModelPartBuilder.create().uv(144, 180).cuboid(-3.0F, -28.0F, -5.0F, 10.0F, 30.0F, 10.0F),
                ModelTransform.of(0.0F, -55.0F, -31.0F, 2.4435F, 0.0F, 0.0F));

        ModelPartData cube_r19 = bb_main.addChild("cube_r19", ModelPartBuilder.create().uv(104, 180).cuboid(-3.0F, -28.0F, -5.0F, 10.0F, 30.0F, 10.0F),
                ModelTransform.of(0.0F, -55.0F, -31.0F, -2.4435F, 0.0F, 0.0F));

        return TexturedModelData.of(data, 512, 512);
    }

    @Override
    public void setAngles(HollowTitanEntity entity, float limbAngle, float limbDistance,
                          float animationProgress, float headYaw, float headPitch) {
        // rise out of the ground during the first moments
        float p = MathHelper.clamp(animationProgress / (float) HollowTitanEntity.RISE_TICKS, 0.0f, 1.0f);
        float eased = p * p * (3.0f - 2.0f * p);
        this.root.pivotY = (1.0f - eased) * 80.0f;

        // lean back when it attacks, breathe slowly, and shudder violently while still rising
        float t = Math.min(1.0f, entity.getAnim() / 12.0f);
        this.bbMain.pitch = -0.06f * t + 0.012f * MathHelper.sin(animationProgress * 0.07f);
        this.bbMain.roll = (1.0f - eased) * 0.035f * MathHelper.sin(animationProgress * 2.3f);

        // limbs crawl around their modelled pose: slow and heavy, frantic once it is below half health
        boolean raging = entity.getHealth() < entity.getMaxHealth() * 0.5f;
        float speed = raging ? 0.2f : 0.09f;
        float amplitude = raging ? 0.18f : 0.07f;
        for (int i = 0; i < this.limbs.length; i++) {
            float phase = i * 1.3f;
            float side = (i % 2 == 0) ? 1.0f : -1.0f;
            this.limbs[i].pitch = this.limbBasePitch[i]
                    + amplitude * MathHelper.sin(animationProgress * speed + phase)
                    + 0.5f * t * side;
            this.limbs[i].roll = this.limbBaseRoll[i]
                    + amplitude * 0.6f * MathHelper.cos(animationProgress * speed + phase);
        }
    }

    @Override
    public ModelPart getPart() {
        return this.root;
    }
}

// ===== TitanRenderer =====
class TitanRenderer extends MobEntityRenderer<HollowTitanEntity, TitanModel> {
    private static final Identifier CALM = Identifier.of(TheHollow.MOD_ID, "textures/entity/hollow_titan.png");
    private static final Identifier ENRAGED = Identifier.of(TheHollow.MOD_ID, "textures/entity/hollow_titan_enraged.png");

    public TitanRenderer(EntityRendererFactory.Context context) {
        super(context, new TitanModel(context.getPart(TitanModel.LAYER)), 2.5f);
    }

    @Override
    public Identifier getTexture(HollowTitanEntity entity) {
        return entity.getHealth() < entity.getMaxHealth() * 0.5f ? ENRAGED : CALM;
    }
}

// ===== WatcherRenderer =====
class WatcherRenderer extends MobEntityRenderer<WatcherEntity, HollowWatcherModel> {
    private static final Identifier TEXTURE = Identifier.of(TheHollow.MOD_ID, "textures/entity/watcher.png");

    public WatcherRenderer(EntityRendererFactory.Context context) {
        super(context, new HollowWatcherModel(context.getPart(HollowWatcherModel.LAYER)), 0.5f);
    }

    /** The custom model is about 4 blocks tall; scaled down to fit the Watcher's hitbox. */
    @Override
    protected void scale(WatcherEntity entity, MatrixStack matrices, float amount) {
        matrices.scale(0.72f, 0.72f, 0.72f);
    }

    @Override
    public Identifier getTexture(WatcherEntity entity) {
        return TEXTURE;
    }
}
