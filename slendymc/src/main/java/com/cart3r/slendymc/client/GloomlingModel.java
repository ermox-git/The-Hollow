package com.cart3r.slendymc.client;

import com.cart3r.slendymc.entity.GloomlingEntity;
import net.minecraft.client.model.*;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

public class GloomlingModel extends EntityModel<GloomlingEntity> {
    private final ModelPart root, head, rightArm, leftArm, rightLeg, leftLeg;

    public GloomlingModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData r = data.getRoot();

        ModelPartData head = r.addChild("head",
                ModelPartBuilder.create().uv(0, 0).cuboid(-5f, -10f, -5f, 10f, 10f, 10f),
                ModelTransform.pivot(0f, -2f, 0f));
        head.addChild("stalk",
                ModelPartBuilder.create().uv(40, 0).cuboid(-1f, -7f, -1f, 2f, 7f, 2f),
                ModelTransform.pivot(0f, -10f, 0f));
        head.addChild("orb",
                ModelPartBuilder.create().uv(40, 48).cuboid(-2.5f, -5f, -2.5f, 5f, 5f, 5f),
                ModelTransform.pivot(0f, -17f, 0f));

        r.addChild("body",
                ModelPartBuilder.create().uv(0, 20).cuboid(-5f, -14f, -3f, 10f, 14f, 6f),
                ModelTransform.pivot(0f, 12f, 0f));
        r.addChild("right_arm",
                ModelPartBuilder.create().uv(40, 20).cuboid(-1.5f, 0f, -1.5f, 3f, 18f, 3f),
                ModelTransform.pivot(-6.5f, 0f, 0f));
        r.addChild("left_arm",
                ModelPartBuilder.create().uv(40, 20).mirrored(true).cuboid(-1.5f, 0f, -1.5f, 3f, 18f, 3f),
                ModelTransform.pivot(6.5f, 0f, 0f));
        r.addChild("right_leg",
                ModelPartBuilder.create().uv(0, 40).cuboid(-2f, 0f, -2f, 4f, 12f, 4f),
                ModelTransform.pivot(-3f, 12f, 0f));
        r.addChild("left_leg",
                ModelPartBuilder.create().uv(0, 40).mirrored(true).cuboid(-2f, 0f, -2f, 4f, 12f, 4f),
                ModelTransform.pivot(3f, 12f, 0f));

        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public void setAngles(GloomlingEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
        head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
        head.roll = MathHelper.sin(age * 0.04f) * 0.1f;

        float swing = MathHelper.cos(limbAngle * 0.6662f) * 1.2f * limbDistance;
        rightLeg.pitch = swing;
        leftLeg.pitch = -swing;

        float raise = e.isAttacking() ? -1.4f : 0f;
        float sway = MathHelper.sin(age * 0.05f) * 0.04f;
        rightArm.pitch = raise - swing * 0.4f + sway;
        leftArm.pitch = raise + swing * 0.4f - sway;
        rightArm.roll = 0.05f;
        leftArm.roll = -0.05f;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
        root.render(matrices, vertices, light, overlay, color);
    }
}
