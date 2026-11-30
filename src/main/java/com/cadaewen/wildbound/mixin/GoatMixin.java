package com.cadaewen.wildbound.mixin;

import java.util.Comparator;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.cadaewen.wildbound.companion.CompanionBehavior;
import com.cadaewen.wildbound.companion.goat.GoatCompanion;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Makes a tamed goat a <b>jousting mount</b>: steerable like the rideable sheep ({@code SheepMixin}, whose
 * pattern this mirrors — see there for why control gates on the first passenger being a {@link Player} and
 * why step height needs no code), plus a <b>charged ram</b> on the jump key in place of the sheep's leap.
 *
 * <p><b>The ram.</b> Implementing {@link PlayerRideableJumping} gives the rider the horse's jump-charge bar
 * with no client code. On release:
 * <ul>
 *   <li><b>Client</b> ({@link #onPlayerJump}): the controlling client owns the physics, exactly like the
 *       sheep's jump — next on-ground tick, {@link #wildbound$executeLunge} throws the goat forward with a low
 *       hop (a full charge carries it ~4–5 blocks). That burst of speed is also what makes a lowered spear
 *       hit hard: vanilla's {@code KineticWeapon} reads the rider's {@code getRootVehicle().getKnownSpeed()}.</li>
 *   <li><b>Server</b> ({@link #handleStartJump}): opens a short ram window and lowers the goat's head
 *       (entity event 58, the vanilla ram pose). Each server {@code tickRidden} in the window, the first
 *       eligible mob in front of the goat is rammed: damage scaled by the charge and big knockback along the
 *       goat's facing (vanilla ram's 2.5 force at full charge, scaled down by a partial one). The damage
 *       source is a mob attack <i>by the goat, caused by the rider</i>, so a rammed kill drops player XP/loot
 *       and the mob turns on the rider, not the protected companion. One ram per lunge.</li>
 * </ul>
 * Vanilla calls {@code travelRidden} → {@code tickRidden} on both sides whenever a player controls the mob,
 * while the goat's own AI step (Brain, goals) is off on the server for a client-controlled mount, so its
 * long-jumps and panic never fight the rider. The lunge cooldown is mirrored on both sides: the client
 * won't charge the bar while {@link #getJumpCooldown()} is non-zero, and the server ignores an early
 * {@code handleStartJump}.
 *
 * <p>Ram targets are {@link Mob}s only: never players, armor stands, Wildbound companions, or any owned pet
 * (a tamed wolf or horse). Everything else — hostiles and passives alike — is the rider's choice, like a
 * sword swing.
 */
@Mixin(Goat.class)
public abstract class GoatMixin extends Animal implements PlayerRideableJumping {

    /** Ridden speed as a fraction of the goat's movement-speed attribute (0.2) — the sheep's brisk ~0.2 pace. */
    @Unique
    private static final double WILDBOUND_RIDE_SPEED_FACTOR = 1.0;

    /** Forward impulse of a full-charge lunge (blocks/tick); partial charges scale it down to 0.4×. Tunable. */
    @Unique
    private static final float WILDBOUND_LUNGE_SPEED = 0.8F;

    /** Small vertical hop with the lunge: airborne it keeps its speed (ground friction would eat it in a block). */
    @Unique
    private static final float WILDBOUND_LUNGE_HOP = 0.25F;

    /** Ticks after the charge is released during which the goat can connect (covers the whole lunge). */
    @Unique
    private static final int WILDBOUND_RAM_WINDOW_TICKS = 12;

    /** Ticks between lunges (1.5s), on both sides. */
    @Unique
    private static final int WILDBOUND_LUNGE_COOLDOWN_TICKS = 30;

    /** Knockback at full charge — vanilla goat ram's knockback force. */
    @Unique
    private static final float WILDBOUND_RAM_KNOCKBACK = 2.5F;

    /** How far ahead of the goat's hitbox a mob still counts as "in the path" (blocks). */
    @Unique
    private static final double WILDBOUND_RAM_REACH = 0.6;

    /** Client: pending lunge charge [0.4..1.0], set on release, consumed on the next on-ground tick. */
    @Unique
    private float wildbound$lungePendingScale;

    /** Both sides: ticks left before the next lunge may be charged (client) or accepted (server). */
    @Unique
    private int wildbound$lungeCooldown;

    /** Server: ticks left in the current ram window (0 = not ramming). */
    @Unique
    private int wildbound$ramTicks;

    /** Server: charge of the current lunge [0.4..1.0], scaling ram damage and knockback. */
    @Unique
    private float wildbound$ramScale;

    private GoatMixin(EntityType<? extends Animal> type, Level level) {
        super(type, level);
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof Player player ? player : super.getControllingPassenger();
    }

    @Override
    protected Vec3 getRiddenInput(final Player controller, final Vec3 selfInput) {
        float sideways = controller.xxa * 0.5F;
        float forward = controller.zza;
        if (forward < 0.0F) {
            forward *= 0.25F; // reverse is a slow shuffle, matching vanilla mounts
        }
        return new Vec3(sideways, 0.0, forward);
    }

    @Override
    protected void tickRidden(final Player controller, final Vec3 riddenInput) {
        super.tickRidden(controller, riddenInput);
        this.setRot(controller.getYRot(), controller.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
        if (this.wildbound$lungeCooldown > 0) {
            this.wildbound$lungeCooldown--;
        }

        // Lunge release: the controlling client owns the physics (as the sheep's jump / AbstractHorse do).
        if (this.isLocalInstanceAuthoritative() && this.onGround()) {
            if (this.wildbound$lungePendingScale > 0.0F && !this.isJumping()) {
                this.wildbound$executeLunge(this.wildbound$lungePendingScale);
            }
            this.wildbound$lungePendingScale = 0.0F;
        }

        if (this.level() instanceof ServerLevel level) {
            // The AI step (and so the companion tick goal) is off while ridden; keep healing under the rider.
            GoatCompanion.tickToughness(this);
            if (this.wildbound$ramTicks > 0) {
                this.wildbound$ramTicks--;
                if (this.wildbound$tryRam(level, controller) || this.wildbound$ramTicks == 0) {
                    this.wildbound$endRam();
                }
            }
        }
    }

    @Override
    protected float getRiddenSpeed(final Player controller) {
        return (float) (this.getAttributeValue(Attributes.MOVEMENT_SPEED) * WILDBOUND_RIDE_SPEED_FACTOR);
    }

    @Override
    protected void removePassenger(final Entity passenger) {
        super.removePassenger(passenger);
        // Dismounting mid-lunge must not leave the head lowered (tickRidden stops running once unridden).
        if (this.wildbound$ramTicks > 0 && !this.level().isClientSide()) {
            this.wildbound$endRam();
        }
    }

    // --- PlayerRideableJumping: the jump-charge bar drives the ram instead of a jump ---

    @Override
    public boolean canJump() {
        return this.getControllingPassenger() instanceof Player;
    }

    @Override
    public int getJumpCooldown() {
        return this.wildbound$lungeCooldown;
    }

    @Override
    public void onPlayerJump(int jumpAmount) {
        if (this.wildbound$lungeCooldown > 0) {
            return;
        }
        this.wildbound$lungePendingScale = this.getPlayerJumpPendingScale(Math.max(0, jumpAmount));
    }

    @Override
    public void handleStartJump(final int jumpScale) {
        if (this.wildbound$lungeCooldown > 0) {
            return;
        }
        this.wildbound$lungeCooldown = WILDBOUND_LUNGE_COOLDOWN_TICKS;
        this.wildbound$ramScale = this.getPlayerJumpPendingScale(Math.max(0, jumpScale));
        this.wildbound$ramTicks = WILDBOUND_RAM_WINDOW_TICKS;
        this.level().broadcastEntityEvent(this, (byte) 58);
        this.playSound(SoundEvents.GOAT_PREPARE_RAM, 1.0F, 1.0F);
    }

    @Override
    public void handleStopJump() {
    }

    @Unique
    private void wildbound$executeLunge(final float scale) {
        float sin = Mth.sin(this.getYRot() * (float) (Math.PI / 180.0));
        float cos = Mth.cos(this.getYRot() * (float) (Math.PI / 180.0));
        float speed = WILDBOUND_LUNGE_SPEED * scale;
        Vec3 movement = this.getDeltaMovement();
        this.setDeltaMovement(movement.x - speed * sin, WILDBOUND_LUNGE_HOP * this.getBlockJumpFactor(),
                movement.z + speed * cos);
        this.needsSync = true;
        this.wildbound$lungeCooldown = WILDBOUND_LUNGE_COOLDOWN_TICKS;
    }

    /** Rams the nearest eligible mob in front of the goat. Returns whether one was hit (ending the window). */
    @Unique
    private boolean wildbound$tryRam(final ServerLevel level, final Player rider) {
        float sin = Mth.sin(this.getYRot() * (float) (Math.PI / 180.0));
        float cos = Mth.cos(this.getYRot() * (float) (Math.PI / 180.0));
        AABB path = this.getBoundingBox().expandTowards(-sin * WILDBOUND_RAM_REACH, 0.0, cos * WILDBOUND_RAM_REACH);
        List<Mob> hits = level.getEntitiesOfClass(Mob.class, path, this::wildbound$canRam);
        Mob target = hits.stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (target == null) {
            return false;
        }
        Holder<DamageType> mobAttack = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(DamageTypes.MOB_ATTACK);
        // Direct = the goat, causing = the rider: kill credit and retaliation go to the rider.
        DamageSource source = new DamageSource(mobAttack, this, rider);
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * this.wildbound$ramScale;
        if (target.hurtServer(level, source, damage)) {
            // knockback pushes opposite to (x, z): pass the reversed facing to throw the mob straight ahead.
            target.knockback(WILDBOUND_RAM_KNOCKBACK * this.wildbound$ramScale, sin, -cos, source, damage);
            this.playSound(SoundEvents.GOAT_RAM_IMPACT, 1.0F, 1.0F);
        }
        return true;
    }

    @Unique
    private boolean wildbound$canRam(final Mob mob) {
        if (mob == (Object) this || !mob.isAlive() || CompanionBehavior.isCompanion(mob)) {
            return false;
        }
        return !(mob instanceof OwnableEntity owned && owned.getOwnerReference() != null);
    }

    @Unique
    private void wildbound$endRam() {
        this.wildbound$ramTicks = 0;
        this.level().broadcastEntityEvent(this, (byte) 59);
    }
}
