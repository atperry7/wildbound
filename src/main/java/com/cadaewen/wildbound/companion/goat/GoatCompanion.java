package com.cadaewen.wildbound.companion.goat;

import com.cadaewen.wildbound.companion.CompanionBehavior;
import com.cadaewen.wildbound.companion.CompanionMode;
import com.cadaewen.wildbound.companion.CompanionType;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Goat companion: a <b>jousting mount</b>. Like the sheep, its perk is not a status effect but being ridden —
 * the owner's empty-hand right-click climbs on — and on top of that the rider can <b>ram</b>: hold jump to
 * charge the horse-style bar, release to lunge forward head-down, and the first mob in the path is rammed
 * with big knockback. The lunge's burst of speed also powers a lowered spear, whose charge damage vanilla
 * computes from the mount's speed ({@code KineticWeapon} reads {@code getRootVehicle().getKnownSpeed()}).
 * Riding, the lunge and the ram all live in {@code GoatMixin}; this type wires the mount gesture and the
 * goat's toughness. {@link #passiveEffect()} is therefore {@code null}.
 *
 * <p><b>Toughness.</b> A ridden goat gets clipped by arrows and explosions aimed at its rider, and a wild
 * goat has only 10 HP, so taming toughens it the way vanilla toughens a tamed wolf (8 &rarr; 40 HP):
 * {@link #TAMED_MAX_HEALTH}, plus {@link #TAMED_ATTACK_DAMAGE} for the ram. Vanilla goats never heal, so it
 * also gets the horse's slow natural regen ({@link #REGEN_ONE_IN_N}).
 */
public class GoatCompanion extends CompanionType {

    /** A tamed goat's max health — vanilla's tamed-wolf value (wild goat: 10). */
    public static final double TAMED_MAX_HEALTH = 40.0;

    /** A tamed goat's ram damage at full charge — vanilla wolf's 4 (wild goat: 2). Read by {@code GoatMixin}. */
    public static final double TAMED_ATTACK_DAMAGE = 4.0;

    /** Heals 1 HP with this 1-in-N chance per tick (~45s average) — vanilla {@code AbstractHorse}'s regen. */
    public static final int REGEN_ONE_IN_N = 900;

    @Override
    public Item tamingItem() {
        return Items.WHEAT;
    }

    @Override
    public Holder<MobEffect> passiveEffect() {
        return null;
    }

    /**
     * Empty-hand right-click mounts the goat, exactly like the sheep: sneak right-click is left to the
     * framework so it still parks the mount via WANDER, and a rideable companion gives up the SIT slot.
     */
    @Override
    public InteractionResult onOwnerEmptyHandUse(Mob mob, ServerPlayer owner, boolean sneaking) {
        if (sneaking || owner.isPassenger()) {
            return InteractionResult.PASS;
        }
        CompanionBehavior.setMode(mob, CompanionMode.FOLLOW);
        owner.startRiding(mob);
        return InteractionResult.SUCCESS;
    }

    /** Unridden path: the companion tick goal runs this every tick (the AI step is off while ridden). */
    @Override
    public boolean serverTickBehavior(Mob mob, ServerLevel level, Player owner, CompanionMode mode) {
        tickToughness(mob);
        return false;
    }

    /**
     * Applies the tamed stats and the slow regen. Called from {@link #serverTickBehavior} while unridden and
     * from {@code GoatMixin.tickRidden} while ridden — a player-controlled mount runs no AI step on the server
     * ({@code isEffectiveAi()} is false), so without the second call the goat would never heal under its
     * rider. Idempotent: base values persist with the entity (bound-cluster capture included), so after the
     * first tick the stat check is a no-op, and it also upgrades goats tamed before this existed. Like
     * {@code Wolf.applyTamingSideEffects}, the health raise heals to the new full value once.
     */
    public static void tickToughness(Mob mob) {
        AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null && maxHealth.getBaseValue() != TAMED_MAX_HEALTH) {
            maxHealth.setBaseValue(TAMED_MAX_HEALTH);
            mob.setHealth(mob.getMaxHealth());
        }
        AttributeInstance attackDamage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null && attackDamage.getBaseValue() != TAMED_ATTACK_DAMAGE) {
            attackDamage.setBaseValue(TAMED_ATTACK_DAMAGE);
        }
        if (mob.isAlive() && mob.getRandom().nextInt(REGEN_ONE_IN_N) == 0) {
            mob.healNaturally(1.0F);
        }
    }
}
