package com.thehollow;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

// ===== HollowBoulderEntity =====
/** A chunk of deepslate hurled by the Titan. */
class HollowBoulderEntity extends ThrownItemEntity {
    public HollowBoulderEntity(EntityType<? extends ThrownItemEntity> type, World world) {
        super(type, world);
    }

    public HollowBoulderEntity(World world, LivingEntity owner) {
        super(ModEntities.HOLLOW_BOULDER, owner, world);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.COBBLED_DEEPSLATE;
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        Entity target = hit.getEntity();
        if (target instanceof HollowTitanEntity || target instanceof MiniWatcherEntity) return;
        target.damage(this.getDamageSources().thrown(this, this.getOwner()), HollowConfig.get().titan.boulderDamage);
    }

    /** Trails fire and smoke while it flies. */
    @Override
    public void tick() {
        super.tick();
        if (!this.getWorld().isClient && this.getWorld() instanceof ServerWorld trail) {
            trail.spawnParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0.0);
            trail.spawnParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0.0);
        }
    }

    @Override
    protected void onCollision(HitResult result) {
        super.onCollision(result);
        if (!this.getWorld().isClient) {
            if (this.getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 12, 0.3, 0.3, 0.3, 0.05);
                sw.spawnParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            }
            this.getWorld().playSound(null, this.getBlockPos(), SoundEvents.BLOCK_DEEPSLATE_BREAK,
                    SoundCategory.HOSTILE, 1.0f, 0.8f);
            this.discard();
        }
    }
}

// ===== HollowTitanEntity =====
/**
 * The Hollow Titan: only its upper half rises from the altar. It cannot move, but it hurls
 * boulders, slams anything that gets close, and keeps summoning mini Watchers.
 * Only the Veilcutter can hurt it.
 */
class HollowTitanEntity extends HostileEntity {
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
            this.playSound(ModSounds.TITAN_STUN, 3.0f, 0.5f);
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
                this.playSound(ModSounds.TITAN_RISE, 3.0f, 0.6f);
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
            this.playSound(ModSounds.TITAN_ROAR, 4.0f, 0.5f);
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
                this.playSound(ModSounds.TITAN_ROAR, 3.0f, 0.8f);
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
            this.playSound(ModSounds.TITAN_WINDUP, 3.0f, 0.6f);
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
        this.playSound(ModSounds.TITAN_SLAM, 3.0f, 0.7f);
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
        this.playSound(ModSounds.TITAN_THROW, 2.0f, 0.8f);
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
        this.playSound(ModSounds.TITAN_ROAR, 2.0f, 1.0f);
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
        return ModSounds.TITAN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.TITAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.TITAN_DEATH;
    }
}

// ===== MiniWatcherEntity =====
/** Small Watcher spawned by the Titan: 50% less damage and 60% slower than a normal Watcher. */
class MiniWatcherEntity extends HostileEntity {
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

// ===== WatcherEntity =====
/**
 * The Watcher. Calm: it freezes while a player looks at it (or holds a Ward Lantern nearby)
 * and only the Veilcutter can hurt it. The first real hit makes it roar, then it is enraged
 * for good: no freezing, faster, harder hitting, and it blinks behind you.
 */
class WatcherEntity extends HostileEntity {
    public static final int CALM = 0;
    public static final int ROARING = 1;
    public static final int ENRAGED = 2;

    private static final TrackedData<Integer> RAGE_STATE =
            DataTracker.registerData(WatcherEntity.class, TrackedDataHandlerRegistry.INTEGER);

    public static final int VARIANT_NORMAL = 0;
    public static final int VARIANT_STALKER = 1; // pale blue: fast, fragile
    public static final int VARIANT_BRUTE = 2;   // dark: slow, tough, hits hard

    private static final TrackedData<Integer> VARIANT =
            DataTracker.registerData(WatcherEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private static final int ROAR_TICKS = 40;

    private boolean variantChosen = false;
    private boolean observed = false;
    private int roarTicks = 0;

    public WatcherEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        refreshStats();
    }

    /** Pulls the current numbers from the config (also used live by the control panel). */
    public void refreshStats() {
        HollowConfig.WatcherCfg c = HollowConfig.get().watcher;
        boolean enraged = getRageState() == ENRAGED;
        int variant = getVariant();
        double healthX = variant == VARIANT_STALKER ? 0.7 : variant == VARIANT_BRUTE ? 1.6 : 1.0;
        double speedX = variant == VARIANT_STALKER ? 1.25 : variant == VARIANT_BRUTE ? 0.9 : 1.0;
        double damageX = variant == VARIANT_BRUTE ? 1.3 : 1.0;
        LiveStats.setMaxHealth(this, c.maxHealth * healthX);
        LiveStats.setBase(this, EntityAttributes.GENERIC_MOVEMENT_SPEED, (enraged ? c.enragedSpeed : c.speed) * speedX);
        LiveStats.setBase(this, EntityAttributes.GENERIC_ATTACK_DAMAGE, (enraged ? c.enragedAttackDamage : c.attackDamage) * damageX);
    }

    public static DefaultAttributeContainer.Builder createWatcherAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, HollowConfig.get().watcher.maxHealth)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, HollowConfig.get().watcher.speed)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, HollowConfig.get().watcher.attackDamage)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(RAGE_STATE, CALM);
        builder.add(VARIANT, VARIANT_NORMAL);
    }

    public int getRageState() {
        return this.dataTracker.get(RAGE_STATE);
    }

    public int getVariant() {
        return this.dataTracker.get(VARIANT);
    }

    private void setVariant(int variant) {
        this.dataTracker.set(VARIANT, variant);
    }

    private void setRageState(int state) {
        this.dataTracker.set(RAGE_STATE, state);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(1, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.add(2, new StalkGoal(this));
        this.goalSelector.add(3, new WanderAroundFarGoal(this, 0.8, 0.02f));
        this.goalSelector.add(4, new LookAtEntityGoal(this, PlayerEntity.class, 24.0f));
        this.targetSelector.add(1, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false,
                e -> e instanceof PlayerEntity p && canNotice(p)));
    }

    @Override
    public void tick() {
        if (this.getWorld().isClient) {
            clientEffects();
        }
        if (!this.getWorld().isClient) {
            if (!this.variantChosen) {
                // first tick of a new Watcher: 60% normal, 20% Stalker, 20% Brute
                this.variantChosen = true;
                int roll = this.random.nextInt(10);
                setVariant(roll < 6 ? VARIANT_NORMAL : roll < 8 ? VARIANT_STALKER : VARIANT_BRUTE);
                refreshStats();
                this.setHealth(this.getMaxHealth());
            }
            switch (getRageState()) {
                case ROARING -> {
                    this.observed = false;
                    tickRoar();
                }
                case ENRAGED -> {
                    this.observed = false;
                    tickRage();
                }
                default -> this.observed = isObserved();
            }
            if (this.age % 40 == 0 && HollowConfig.get().dread.torchSnuffing) {
                snuffTorch();
            }
        }
        super.tick();
    }

    /** Client-only particles: flames when enraged, a soul-fire storm while roaring. */
    private void clientEffects() {
        int state = getRageState();
        if (state == CALM || this.age % 2 != 0) return;
        double x = this.getX() + (this.random.nextDouble() - 0.5) * 0.6;
        double y = this.getY() + 1.6 + this.random.nextDouble() * 1.0;
        double z = this.getZ() + (this.random.nextDouble() - 0.5) * 0.6;
        if (state == ROARING) {
            this.getWorld().addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, y, z,
                    (this.random.nextDouble() - 0.5) * 0.2, 0.1, (this.random.nextDouble() - 0.5) * 0.2);
        } else {
            this.getWorld().addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0.0, 0.03, 0.0);
        }
    }

    // ------------------------------------------------------------------ rage

    private void startRoar(PlayerEntity attacker) {
        setRageState(ROARING);
        this.roarTicks = ROAR_TICKS;
        this.setTarget(attacker);
        this.getNavigation().stop();
        this.playSound(ModSounds.WATCHER_ROAR, 2.0f, 0.7f);
    }

    private void tickRoar() {
        this.roarTicks--;
        this.getNavigation().stop();
        if (this.getWorld() instanceof ServerWorld sw) {
            sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2.0, getZ(), 6, 0.4, 0.6, 0.4, 0.02);
        }
        if (this.roarTicks <= 0) {
            // shockwave at the end of the roar
            for (PlayerEntity p : this.getWorld().getEntitiesByClass(PlayerEntity.class,
                    this.getBoundingBox().expand(8.0), pl -> !pl.isSpectator())) {
                p.takeKnockback(1.2, this.getX() - p.getX(), this.getZ() - p.getZ());
            }
            setRageState(ENRAGED);
            applyRageStats();
        }
    }

    private void applyRageStats() {
        refreshStats();
    }

    private void tickRage() {
        LivingEntity target = this.getTarget();
        if (this.age % 20 == 0 && (target == null || !target.isAlive())) {
            PlayerEntity p = this.getWorld().getClosestPlayer(this, 64.0);
            if (p != null && !p.isCreative() && !p.isSpectator()) {
                this.setTarget(p);
            }
        }
        target = this.getTarget();
        if (target != null && this.age % 80 == 0 && this.squaredDistanceTo(target) > 12.0 * 12.0) {
            Vec3d back = target.getRotationVec(1.0f).multiply(-2.5);
            double oldX = this.getX();
            double oldY = this.getY();
            double oldZ = this.getZ();
            if (this.teleport(target.getX() + back.x, target.getY(), target.getZ() + back.z, true)) {
                this.playSound(ModSounds.WATCHER_BLINK, 1.0f, 0.6f);
                if (this.getWorld() instanceof ServerWorld blinkWorld) {
                    blinkWorld.spawnParticles(ParticleTypes.REVERSE_PORTAL, oldX, oldY + 1.0, oldZ, 30, 0.3, 0.9, 0.3, 0.1);
                    blinkWorld.spawnParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY() + 1.0, this.getZ(), 30, 0.3, 0.9, 0.3, 0.1);
                }
            }
        }
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("WatcherRage", getRageState());
        nbt.putInt("WatcherVariant", getVariant());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.getInt("WatcherRage") != CALM) {
            setRageState(ENRAGED);
        }
        if (nbt.contains("WatcherVariant")) {
            setVariant(nbt.getInt("WatcherVariant"));
            this.variantChosen = true;
        }
        refreshStats(); // saved attribute values may be from older settings
    }

    // ------------------------------------------------------------------ mask + dread

    /** A calm Watcher ignores anyone wearing the Hollow Mask. Once it has been hit, nobody is hidden. */
    private boolean canNotice(PlayerEntity player) {
        if (player.isSpectator()) return false;
        if (getRageState() != CALM) return true;
        return !player.getEquippedStack(EquipmentSlot.HEAD).isOf(ModItems.HOLLOW_MASK);
    }

    /** Puts out one nearby torch every couple of seconds. */
    private void snuffTorch() {
        if (!(this.getWorld() instanceof ServerWorld world)) return;
        BlockPos center = this.getBlockPos();
        for (BlockPos pos : BlockPos.iterate(center.add(-6, -3, -6), center.add(6, 4, 6))) {
            BlockState state = world.getBlockState(pos);
            if (state.isOf(Blocks.TORCH) || state.isOf(Blocks.WALL_TORCH)
                    || state.isOf(Blocks.SOUL_TORCH) || state.isOf(Blocks.SOUL_WALL_TORCH)) {
                world.breakBlock(pos.toImmutable(), true);
                break;
            }
        }
    }

    // ------------------------------------------------------------------ calm rules

    private boolean isObserved() {
        for (PlayerEntity player : this.getWorld().getPlayers()) {
            if (player.isSpectator()) continue;
            double distSq = player.squaredDistanceTo(this);
            if (distSq > 40.0 * 40.0) continue;

            boolean holdsLantern = player.getMainHandStack().isOf(ModItems.WARD_LANTERN)
                    || player.getOffHandStack().isOf(ModItems.WARD_LANTERN);
            if (holdsLantern && distSq < 10.0 * 10.0) return true;

            Vec3d look = player.getRotationVec(1.0f);
            Vec3d toMe = new Vec3d(
                    this.getX() - player.getX(),
                    this.getEyeY() - player.getEyeY(),
                    this.getZ() - player.getZ()).normalize();
            if (look.dotProduct(toMe) > 0.75 && player.canSee(this)) return true;
        }
        return false;
    }

    /** Frozen while observed, and while roaring. */
    @Override
    protected boolean isImmobile() {
        return this.observed || getRageState() == ROARING || super.isImmobile();
    }

    /** Immune to everything except admin kills and the Veilcutter (and to all damage while roaring). */
    @Override
    public boolean damage(DamageSource source, float amount) {
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.damage(source, amount);
        }
        if (getRageState() == ROARING) {
            return false;
        }
        if (source.getAttacker() instanceof PlayerEntity player
                && player.getMainHandStack().isOf(ModItems.VEILCUTTER)) {
            boolean hit = super.damage(source, amount);
            if (hit && !this.getWorld().isClient && getRageState() == CALM) {
                startRoar(player);
            }
            return hit;
        }
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.WATCHER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.WATCHER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.WATCHER_DEATH;
    }

    /** Slowly closes in on the nearest player. */
    private static class StalkGoal extends Goal {
        private final WatcherEntity watcher;
        private PlayerEntity prey;

        StalkGoal(WatcherEntity watcher) {
            this.watcher = watcher;
            this.setControls(EnumSet.of(Goal.Control.MOVE));
        }

        @Override
        public boolean canStart() {
            this.prey = this.watcher.getWorld().getClosestPlayer(
                    this.watcher.getX(), this.watcher.getY(), this.watcher.getZ(), 40.0,
                    e -> e instanceof PlayerEntity p && this.watcher.canNotice(p));
            return this.prey != null && !this.prey.isSpectator();
        }

        @Override
        public boolean shouldContinue() {
            return this.prey != null && this.prey.isAlive() && !this.prey.isSpectator()
                    && this.watcher.squaredDistanceTo(this.prey) < 45.0 * 45.0;
        }

        @Override
        public void tick() {
            if (this.watcher.age % 10 == 0) {
                this.watcher.getNavigation().startMovingTo(this.prey, 1.0);
            }
        }

        @Override
        public void stop() {
            this.watcher.getNavigation().stop();
            this.prey = null;
        }
    }
}
