package com.cart3r.slendymc.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.EnumSet;

/** Original stalker: it freezes while a player stares at it, and hunts when unobserved. */
public class GloomlingEntity extends HostileEntity {

    public GloomlingEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 20;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 40.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.32)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 6.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new FreezeWhenWatchedGoal(this));
        this.goalSelector.add(1, new SwimGoal(this));
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.15, false));
        this.goalSelector.add(5, new WanderAroundFarGoal(this, 0.8));
        this.goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 16.0F));
        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    public boolean isWatched() {
        for (PlayerEntity p : this.getWorld().getPlayers()) {
            if (p.isSpectator() || this.squaredDistanceTo(p) > 48 * 48) continue;
            Vec3d look = p.getRotationVec(1.0F).normalize();
            Vec3d to = new Vec3d(getX() - p.getX(), getEyeY() - p.getEyeY(), getZ() - p.getZ()).normalize();
            if (look.dotProduct(to) > 0.96 && p.canSee(this)) return true;
        }
        return false;
    }

    private static class FreezeWhenWatchedGoal extends Goal {
        private final GloomlingEntity mob;

        FreezeWhenWatchedGoal(GloomlingEntity mob) {
            this.mob = mob;
            this.setControls(EnumSet.of(Control.MOVE, Control.JUMP));
        }

        @Override public boolean canStart() { return mob.squaredDistanceTo(mob.getTarget() != null ? mob.getTarget() : mob) > 6.25 && mob.isWatched(); }
        @Override public boolean shouldContinue() { return canStart(); }
        @Override public void start() { mob.getNavigation().stop(); }
        @Override public void tick() { mob.getNavigation().stop(); }
        @Override public boolean shouldRunEveryTick() { return true; }
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_WARDEN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s) { return SoundEvents.ENTITY_WARDEN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_WARDEN_DEATH; }
}
