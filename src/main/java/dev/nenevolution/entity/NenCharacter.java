package dev.nenevolution.entity;

import dev.nenevolution.Hatsu;
import dev.nenevolution.NenData;
import dev.nenevolution.NenEvents;
import dev.nenevolution.Persona;
import dev.nenevolution.Quests;
import dev.nenevolution.core.Ability;
import dev.nenevolution.core.Nen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A named character: talks, keeps Ten, spars when hit and never kills or dies. */
public class NenCharacter extends PathfinderMob {
    public static final int PUNCH_RIGHT = 1, PUNCH_LEFT = 2, KICK = 3, FLINCH = 4, TALK = 5, UPPERCUT = 6;

    private static final EntityDataAccessor<Integer> AURA =
            SynchedEntityData.defineId(NenCharacter.class, EntityDataSerializers.INT);
    /** Animation type in the low 4 bits, a counter above so that repeats are noticed. */
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(NenCharacter.class, EntityDataSerializers.INT);

    public final Persona persona;
    /** Client side: tickCount when the current animation began. */
    public int actionStart = -1000;

    private int sequence, combo, hitDelay, castWait = 40, casting;
    private LivingEntity hitTarget;
    /** A match against one player: won when health falls to the finishing line. */
    private ServerPlayer duelist;
    private float finishingLine;
    /** Arena opponents vanish after their match and, on low floors, know no Nen. */
    public boolean temporary, nenUser = true;
    /** Ticks until another spar with this character can be won again. */
    private int beaten;

    public NenCharacter(EntityType<? extends NenCharacter> type, Level level, Persona persona) {
        super(type, level);
        this.persona = persona;
        setPersistenceRequired();
        // Goals are added here: registerGoals() runs before the persona field is set.
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 10));
        if (persona != Persona.WING && persona != Persona.EXAMINER && persona != Persona.RECEPTIONIST) {
            goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.6));
        }
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AURA, Nen.Mode.NONE.ordinal());
        builder.define(ACTION, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACTION.equals(key)) actionStart = tickCount;
    }

    public Nen.Mode aura() {
        return Nen.Mode.values()[Math.floorMod(entityData.get(AURA), Nen.Mode.values().length)];
    }

    public int action() {
        return entityData.get(ACTION) & 15;
    }

    private void play(int action) {
        entityData.set(ACTION, (++sequence << 4) | action);
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || getTarget() != null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) {
            play(TALK);
            getLookControl().setLookAt(p);
            if (persona == Persona.WING) {
                teach(p);
            } else if (persona == Persona.EXAMINER) {
                Quests.examiner(p, this);
            } else if (persona == Persona.RECEPTIONIST) {
                Quests.receptionist(p, this);
            } else {
                say(p, Component.translatable("dialogue.nenevolution." + persona.id() + "." + random.nextInt(2)));
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void teach(ServerPlayer p) {
        NenData data = NenEvents.data(p);
        String line = data.nen.talk(random.nextInt(6));
        say(p, Component.translatable("dialogue.nenevolution.wing." + line));
        NenEvents.sync(p);
    }

    private void say(ServerPlayer p, Component text) {
        p.sendSystemMessage(Component.empty()
                .append(Component.empty().append(getDisplayName()).withStyle(ChatFormatting.GOLD))
                .append(": ")
                .append(text));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, amount);
        boolean hurt = super.hurt(source, amount);
        if (!level().isClientSide && source.getEntity() instanceof ServerPlayer p) {
            play(FLINCH);
            if (!p.isCreative() && !p.isSpectator()) setTarget(p);
        }
        return hurt;
    }

    /** The blow lands a few ticks after the swing starts, together with the animation. */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity living) || casting > 0) return false;
        combo = combo % 4 + 1;
        play(combo == 4 ? UPPERCUT : combo);
        hitTarget = living;
        hitDelay = 5;
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;

        if (hitDelay > 0 && --hitDelay == 0 && hitTarget != null && hitTarget.isAlive() && distanceToSqr(hitTarget) < 9) {
            hitTarget.hurt(damageSources().mobAttack(this), combo >= KICK ? 5 : 3);
        }
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target.getHealth() <= 6 || distanceToSqr(target) > 576)) {
            if (target instanceof ServerPlayer p && p.isAlive()) {
                say(p, Component.translatable("dialogue.nenevolution.enough"));
            }
            setTarget(null);
            hitDelay = 0;
        }
        duel();
        if (isRemoved()) return;
        spar();
        // Aura shows only in anger.
        entityData.set(AURA, (getTarget() != null && nenUser ? Nen.Mode.REN : Nen.Mode.NONE).ordinal());
        fight();
        if (tickCount % 40 == 0 && getTarget() == null) heal(5);
    }

    /** A friendly fight is won by taking half of the character's health. */
    private void spar() {
        if (beaten > 0) beaten--;
        if (duelist != null || temporary || beaten > 0 || getHealth() > getMaxHealth() / 2
                || !(getTarget() instanceof ServerPlayer p)) return;
        beaten = 6000;
        say(p, Component.translatable("dialogue.nenevolution.beaten"));
        Quests.sparWon(p, this);
        setTarget(null);
        hitDelay = 0;
    }

    public void startDuel(ServerPlayer p, float finishingLine) {
        this.duelist = p;
        this.finishingLine = finishingLine;
        setTarget(p);
    }

    public boolean isDuelling(ServerPlayer p) {
        return duelist == p;
    }

    private void duel() {
        if (duelist != null) {
            if (getHealth() <= finishingLine) {
                Quests.duelWon(duelist, this);
                endDuel();
            } else if (getTarget() != duelist || !duelist.isAlive()) {
                // The player gave up, was beaten or ran away.
                endDuel();
            }
        } else if (temporary) {
            discard();
        }
    }

    private void endDuel() {
        duelist = null;
        setTarget(null);
        if (temporary) discard();
    }

    @Override
    public boolean shouldBeSaved() {
        return !temporary && super.shouldBeSaved();
    }

    private void fight() {
        if (casting > 0) {
            // Stand still while performing the technique.
            casting--;
            getNavigation().stop();
            hitDelay = 0;
        }
        LivingEntity target = getTarget();
        if (target == null) {
            castWait = 40;
            return;
        }
        if (nenUser && --castWait <= 0 && distanceToSqr(target) < 144 && hasLineOfSight(target)) {
            Ability ability = persona.ability();
            if ((ability == Ability.FIST || ability == Ability.JAJANKEN) && distanceToSqr(target) > 16) return;
            getLookControl().setLookAt(target, 180, 180);
            setYRot(yHeadRot);
            lookAt(target, 180, 180);
            Hatsu.cast(this, target, ability, 0.6);
            casting = ability.windup + 6;
            castWait = ability.cooldown + 40 + random.nextInt(40);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
