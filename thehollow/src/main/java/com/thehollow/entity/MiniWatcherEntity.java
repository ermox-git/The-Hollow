package com.thehollow.entity;

import net.minecraft.nbt.NbtCompound;

import com.thehollow.LiveStats;

import com.thehollow.HollowConfig;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

/** Small Watcher spawned by the Titan: 50% less damage and 60% slower than a normal Watcher. */
public class MiniWatcherEntity extends HostileEntity {
    public MiniWatcherEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        refreshStats();
    }

    public void refreshStats() {
        HollowConfig c = HollowConfig.get();
        LiveStats.setMaxHealth(this, c.mini.maxHealth);
        LiveStats.setBase(this, EntityAttributes.GENERIC_MOVEMENT_SPEED, c.watcher.speed * c.mini.speedMultiplier);
        LiveStats.setBase(this, EntityAttributes.GENERIC_ATTACK_DAMAGE, c.watcher.attackDamage * c.mini.damageMultiplier);
    }

    /** Lost souls trail pale wisps. */
    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient && this.age % 3 == 0) {
            this.getWorld().addParticle(ParticleTypes.SOUL,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.4,
                    this.getY() + this.random.nextDouble() * 1.2,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.4,
                    0.0, 0.02, 0.0);
        }
    }

    @Override
    public void onDeath(DamageSource damageSource) {
        super.onDeath(damageSource);
        if (this.getWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 0.7, this.getZ(),
                    20, 0.3, 0.5, 0.3, 0.05);
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        refreshStats();
    }

    public static DefaultAttributeContainer.Builder createMiniAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, HollowConfig.get().mini.maxHealth)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, HollowConfig.get().watcher.speed * HollowConfig.get().mini.speedMultiplier)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, HollowConfig.get().watcher.attackDamage * HollowConfig.get().mini.damageMultiplier)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(1, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.add(2, new WanderAroundFarGoal(this, 0.8));
        this.goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 16.0f));
        this.targetSelector.add(1, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENTITY_VEX_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_VEX_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_VEX_DEATH;
    }
}
