package com.thehollow.entity;

import net.minecraft.nbt.NbtCompound;

import com.thehollow.LiveStats;

import com.thehollow.HollowConfig;

import com.thehollow.ModEntities;
import com.thehollow.ModItems;
import java.util.List;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The Hollow Titan: only its upper half rises from the altar. It cannot move, but it hurls
 * boulders, slams anything that gets close, and keeps summoning mini Watchers.
 * Only the Veilcutter can hurt it.
 */
public class HollowTitanEntity extends HostileEntity {
    public static final int RISE_TICKS = 80;

    private static final TrackedData<Integer> ANIM =
            DataTracker.registerData(HollowTitanEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private static final TrackedData<Boolean> STUNNED =
            DataTracker.registerData(HollowTitanEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private final ServerBossBar bossBar =
            new ServerBossBar(Text.literal("The Hollow Titan"), BossBar.Color.PURPLE, BossBar.Style.PROGRESS);

    private int throwCooldown = 60;
    private int summonCooldown = 120;
    private int slamCooldown = 0;
    private int slamWindup = 0;
    private int attackCount = 0;
    private int stunLeft = 0;
    private int lastPhase = 0;

    public HollowTitanEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 80;
        this.setPersistent();
        refreshStats();
    }

    public void refreshStats() {
        LiveStats.setMaxHealth(this, HollowConfig.get().titan.maxHealth);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        refreshStats();
    }

    public static DefaultAttributeContainer.Builder createTitanAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, HollowConfig.get().titan.maxHealth)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 12.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ANIM, 0);
        builder.add(STUNNED, false);
    }

    /** Ticks left of the arms-up attack pose (0 = idle). */
    public int getAnim() {
        return this.dataTracker.get(ANIM);
    }

    /** 0 above 66% health, 1 between 33% and 66%, 2 below 33%. */
    private int phase() {
        float fraction = this.getHealth() / this.getMaxHealth();
        if (fraction < 0.33f) return 2;
        if (fraction < 0.66f) return 1;
        return 0;
    }

    private boolean enragedPhase() {
        return phase() >= 1;
    }

    public boolean isStunned() {
        return this.dataTracker.get(STUNNED);
    }

    /** Counts an attack. After enough of them the Titan staggers and is open for a while. */
    private void registerAttack() {
        int limit = HollowConfig.get().titan.attacksBeforeStun;
        if (limit <= 0) return;
        this.attackCount++;
        if (this.attackCount >= limit) {
            this.attackCount = 0;
            this.stunLeft = HollowConfig.get().titan.stunTicks;
            this.slamWindup = 0;
            this.dataTracker.set(STUNNED, true);
            this.dataTracker.set(ANIM, 0);
            this.playSound(SoundEvents.ENTITY_RAVAGER_STUNNED, 3.0f, 0.5f);
        }
    }

    // ------------------------------------------------------------------ behaviour

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient) return;

        this.bossBar.setPercent(this.getHealth() / this.getMaxHealth());
        int anim = getAnim();
        if (anim > 0) this.dataTracker.set(ANIM, anim - 1);

        if (this.age < RISE_TICKS) {
            if (this.age == 1) {
                this.playSound(SoundEvents.ENTITY_WARDEN_EMERGE, 3.0f, 0.6f);
                strike();
            }
            if (this.age % 2 == 0 && this.getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 6, 1.6, 0.1, 1.6, 0.02);
                sw.spawnParticles(ParticleTypes.LAVA, getX(), getY() + 0.5, getZ(), 2, 1.6, 0.3, 1.6, 0.0);
                sw.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3, getZ(), 2, 1.8, 0.2, 1.8, 0.01);
            }
            if (this.age == RISE_TICKS - 1) {
                strike();
            }
            return;
        }

        // embers drifting off the cracks, more of them once it is wounded
        if (this.age % 6 == 0 && this.getWorld() instanceof ServerWorld embers) {
            embers.spawnParticles(ParticleTypes.LAVA, getX(), getY() + 2.0, getZ(), 1, 1.8, 1.4, 1.8, 0.0);
            if (enragedPhase()) {
                embers.spawnParticles(ParticleTypes.FLAME, getX(), getY() + 2.5, getZ(), 3, 1.8, 1.6, 1.8, 0.02);
            }
        }
        int phase = phase();
        if (phase > this.lastPhase) {
            this.lastPhase = phase;
            strike();
            this.playSound(SoundEvents.ENTITY_WARDEN_ROAR, 4.0f, 0.5f);
            this.dataTracker.set(ANIM, 12);
            if (phase == 2) this.summonCooldown = 0; // a wave of Lost Souls right away
        }
        if (phase == 2 && this.age % 40 == 0 && HollowConfig.get().dread.darknessPulses) {
            for (PlayerEntity p : this.getWorld().getEntitiesByClass(PlayerEntity.class,
                    this.getBoundingBox().expand(32.0), pl -> !pl.isSpectator() && !pl.isCreative())) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 80, 0, false, false));
            }
        }
        if (this.isAiDisabled()) return; // frozen by a Stillness Orb

        if (this.stunLeft > 0) {
            this.stunLeft--;
            if (this.stunLeft == 0) {
                this.dataTracker.set(STUNNED, false);
                this.playSound(SoundEvents.ENTITY_WARDEN_ROAR, 3.0f, 0.8f);
            } else if (this.age % 4 == 0 && this.getWorld() instanceof ServerWorld stunWorld) {
                stunWorld.spawnParticles(ParticleTypes.SMOKE, getX(), getY() + 4.5, getZ(), 5, 1.4, 0.3, 1.4, 0.02);
                stunWorld.spawnParticles(ParticleTypes.CRIT, getX(), getY() + 5.0, getZ(), 3, 1.0, 0.3, 1.0, 0.1);
            }
            return; // no attacks and no turning while stunned
        }

        PlayerEntity target = this.getWorld().getClosestPlayer(getX(), getY(), getZ(), 48.0,
                e -> e instanceof PlayerEntity p && !p.isCreative() && !p.isSpectator());
        if (target == null) return;

        faceTarget(target);
        this.throwCooldown--;
        this.summonCooldown--;
        this.slamCooldown--;

        if (this.slamWindup > 0) {
            // wind-up: arms are raised and there is a warning sound, so you can step out of range
            this.slamWindup--;
            if (this.slamWindup == 0) {
                slam();
                registerAttack();
                if (this.stunLeft > 0) return;
            }
        } else if (this.slamCooldown <= 0 && this.squaredDistanceTo(target) < 7.0 * 7.0) {
            this.slamWindup = 15;
            this.slamCooldown = HollowConfig.get().titan.slamCooldownTicks;
            this.dataTracker.set(ANIM, 15);
            this.playSound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 3.0f, 0.6f);
        }
        if (this.throwCooldown <= 0) {
            throwBoulder(target, 0.0f);
            if (enragedPhase()) throwBoulder(target, 6.0f);
            this.throwCooldown = enragedPhase()
                    ? HollowConfig.get().titan.enragedThrowCooldownTicks
                    : HollowConfig.get().titan.throwCooldownTicks;
            registerAttack();
            if (this.stunLeft > 0) return;
        }
        if (this.summonCooldown <= 0) {
            summonMinions();
            int base = enragedPhase()
                    ? HollowConfig.get().titan.enragedSummonCooldownTicks
                    : HollowConfig.get().titan.summonCooldownTicks;
            this.summonCooldown = phase() == 2 ? (int) (base * 0.7) : base;
            registerAttack();
        }
    }

    private void faceTarget(PlayerEntity target) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
        this.setYaw(yaw);
        this.setBodyYaw(yaw);
        this.setHeadYaw(yaw);
    }

    /** Visual lightning only: no fire, no damage. */
    private void strike() {
        if (this.getWorld() instanceof ServerWorld serverWorld) {
            LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(serverWorld);
            if (bolt != null) {
                bolt.refreshPositionAndAngles(this.getX(), this.getY(), this.getZ(), 0.0f, 0.0f);
                bolt.setCosmetic(true);
                serverWorld.spawnEntity(bolt);
            }
        }
    }

    private void slam() {
        this.dataTracker.set(ANIM, 12);
        this.playSound(SoundEvents.ENTITY_WARDEN_ATTACK_IMPACT, 3.0f, 0.7f);
        if (this.getWorld() instanceof ServerWorld ring) {
            for (int radius = 3; radius <= 7; radius += 2) {
                for (int i = 0; i < 16; i++) {
                    double angle = i * Math.PI / 8.0;
                    ring.spawnParticles(ParticleTypes.EXPLOSION, getX() + Math.cos(angle) * radius, getY() + 0.3,
                            getZ() + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
        for (PlayerEntity p : this.getWorld().getEntitiesByClass(PlayerEntity.class,
                this.getBoundingBox().expand(7.0), pl -> !pl.isSpectator() && !pl.isCreative())) {
            p.damage(this.getDamageSources().mobAttack(this), HollowConfig.get().titan.slamDamage);
            p.takeKnockback(1.6, this.getX() - p.getX(), this.getZ() - p.getZ());
        }
    }

    private void throwBoulder(PlayerEntity target, float spread) {
        this.dataTracker.set(ANIM, 12);
        this.playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 2.0f, 0.8f);
        HollowBoulderEntity boulder = new HollowBoulderEntity(this.getWorld(), this);
        boulder.setPosition(this.getX(), this.getY() + 4.5, this.getZ());
        double dx = target.getX() - boulder.getX();
        double dy = (target.getY() + target.getHeight() * 0.33) - boulder.getY();
        double dz = target.getZ() - boulder.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        boulder.setVelocity(dx, dy + flat * 0.2, dz, 1.4f, 2.0f + spread);
        this.getWorld().spawnEntity(boulder);
    }

    private void summonMinions() {
        List<MiniWatcherEntity> alive = this.getWorld().getEntitiesByClass(MiniWatcherEntity.class,
                this.getBoundingBox().expand(24.0), Entity::isAlive);
        if (alive.size() >= HollowConfig.get().titan.maxMinions) return;
        for (int i = 0; i < 2; i++) {
            for (int attempt = 0; attempt < 6; attempt++) {
                double angle = this.random.nextDouble() * Math.PI * 2.0;
                double radius = 4.0 + this.random.nextDouble() * 2.5;
                BlockPos pos = new BlockPos((int) Math.floor(getX() + Math.cos(angle) * radius), (int) Math.floor(getY()), (int) Math.floor(getZ() + Math.sin(angle) * radius));
                if (this.getWorld().getBlockState(pos).isAir() && this.getWorld().getBlockState(pos.up()).isAir()) {
                    MiniWatcherEntity mini = ModEntities.MINI_WATCHER.create(this.getWorld());
                    if (mini != null) {
                        mini.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                                this.random.nextFloat() * 360.0f, 0.0f);
                        this.getWorld().spawnEntity(mini);
                    }
                    break;
                }
            }
        }
        this.playSound(SoundEvents.ENTITY_WARDEN_ROAR, 2.0f, 1.0f);
    }

    // ------------------------------------------------------------------ rules

    /** Rooted to the altar. */
    @Override
    protected boolean isImmobile() {
        return true;
    }

    @Override
    public void takeKnockback(double strength, double x, double z) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.damage(source, amount);
        }
        if (this.age < RISE_TICKS) return false;
        if (source.getAttacker() instanceof PlayerEntity player
                && player.getMainHandStack().isOf(ModItems.VEILCUTTER)) {
            // a stunned Titan is open: it takes 50% more damage
            return super.damage(source, isStunned() ? amount * 1.5f : amount);
        }
        return false;
    }

    @Override
    public void onDeath(DamageSource damageSource) {
        super.onDeath(damageSource);
        if (!this.getWorld().isClient) {
            for (MiniWatcherEntity mini : this.getWorld().getEntitiesByClass(MiniWatcherEntity.class,
                    this.getBoundingBox().expand(64.0), Entity::isAlive)) {
                mini.kill();
            }
        }
    }

    // ------------------------------------------------------------------ boss bar

    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        this.bossBar.addPlayer(player);
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENTITY_WARDEN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_WARDEN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_WARDEN_DEATH;
    }
}
