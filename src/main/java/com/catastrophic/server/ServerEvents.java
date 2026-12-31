package com.catastrophic.server;

import com.catastrophic.Catastrophic;
import com.catastrophic.Config;
import com.catastrophic.ModSounds;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.DeathCause;
import com.catastrophic.health.Episode;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Illness;
import com.catastrophic.health.MedicalEvent;
import com.catastrophic.health.Organ;
import com.catastrophic.health.Physiology;
import com.catastrophic.health.Trauma;
import com.catastrophic.item.Improvised;
import net.minecraft.world.InteractionResult;
import com.catastrophic.network.Network;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingUseTotemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Connects the simulation to the game: damage in, consequences out. */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID)
public final class ServerEvents {
    private static final TagKey<DamageType> MEDICAL = TagKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(Catastrophic.MOD_ID, "medical"));
    private static final UUID LEGS = UUID.fromString("5d2c1a7e-5a0e-4a53-9a0b-3f1f0f6f2a01");
    private static final UUID ARMS = UUID.fromString("5d2c1a7e-5a0e-4a53-9a0b-3f1f0f6f2a02");
    /** Half hearts. One hit above this leaves no body to treat, so vanilla death applies. */
    private static final float UNSURVIVABLE = 60;
    private static final int STEP_TICKS = (int) (Physiology.STEP * 20);

    private ServerEvents() {}

    /** Runs last, so other mods have settled the final amount. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void damage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || Hardship.off(player.level())) return;
        DamageSource source = event.getSource();
        if (source.is(MEDICAL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || event.getAmount() >= UNSURVIVABLE) return;
        HealthState state = HealthCapability.get(player);
        state.hardship = Hardship.of(player.level());
        float amount = event.getAmount() * Config.TRAUMA.get().floatValue() * state.severity();
        if (source.scalesWithDifficulty()) amount /= Hardship.vanilla(player.level());
        event.setAmount(0);
        if (amount <= 0) return;
        injure(player, state, source, amount);
        report(player, state);
        if (state.isDead()) kill(player);
    }

    private static void injure(ServerPlayer player, HealthState state, DamageSource source, float amount) {
        // The lungs already react to missing air.
        if (source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL)) return;

        RandomSource random = player.getRandom();
        BodyPart part = Trauma.randomPart(random);
        Trauma.Kind kind;
        if (source.is(DamageTypeTags.IS_FALL)) {
            kind = Trauma.Kind.FALL;
        } else if (source.is(DamageTypes.LIGHTNING_BOLT)) {
            kind = Trauma.Kind.ELECTRIC;
        } else if (source.is(DamageTypeTags.IS_FIRE)) {
            kind = Trauma.Kind.BURN;
        } else if (source.is(DamageTypeTags.IS_FREEZING)) {
            kind = Trauma.Kind.FROST;
        } else if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            kind = Trauma.Kind.BLAST;
        } else if (source.is(DamageTypes.STARVE)) {
            kind = Trauma.Kind.HUNGER;
        } else if (source.is(DamageTypes.WITHER)) {
            kind = Trauma.Kind.WITHER;
        } else if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.DRAGON_BREATH)) {
            kind = Trauma.Kind.TOXIN;
        } else if (source.is(DamageTypeTags.DAMAGES_HELMET) || source.is(DamageTypes.FLY_INTO_WALL)) {
            kind = Trauma.Kind.BLUNT;
            part = BodyPart.HEAD;
        } else if (source.is(DamageTypeTags.IS_PROJECTILE) && source.getDirectEntity() != null) {
            kind = Trauma.Kind.PIERCE;
            part = Trauma.partAtHeight((float) ((source.getDirectEntity().getY() - player.getY()) / player.getBbHeight()), random);
        } else if (source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH) || source.is(DamageTypes.STING) || source.is(DamageTypes.THORNS)) {
            kind = Trauma.Kind.SLASH;
            if (part == BodyPart.HEAD) part = BodyPart.LEFT_FOREARM;
        } else {
            kind = source.getEntity() instanceof LivingEntity attacker && isSharp(attacker) ? Trauma.Kind.SLASH : Trauma.Kind.BLUNT;
        }
        if (part == BodyPart.HEAD && random.nextFloat() >= Config.HEAD_TRAUMA_CHANCE.get()) part = BodyPart.THORAX;
        Trauma.hit(state, kind, part, amount, !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), random);
        Signatures.leave(source, state, part, amount, random);
        Records.injury(player, state, source, kind, part, amount);
        if (kind == Trauma.Kind.SLASH || kind == Trauma.Kind.BLUNT) if (source.getDirectEntity() != null) Contagion.bite(player, state, source.getDirectEntity());
        if (source.is(DamageTypes.STING) && random.nextFloat() < 0.06F * state.severity()) state.begin(Episode.ANAPHYLAXIS);
        boolean opens = kind == Trauma.Kind.SLASH || kind == Trauma.Kind.PIERCE || kind == Trauma.Kind.BLAST;
        if (opens && amount >= 1) Network.effect(player, amount >= 7 ? Network.Effect.SPURT : Network.Effect.BLOOD, part);
        if (opens || kind == Trauma.Kind.BLUNT && amount >= 3) play(player, ModSounds.FLESH_HIT.get(), Math.min(1, 0.35F + amount * 0.05F));
        if (!state.unconscious && amount >= 4 && random.nextInt(2) == 0) play(player, amount >= 9 ? ModSounds.SCREAM.get() : ModSounds.GROAN.get(), 0.7F);
    }

    private static boolean isSharp(LivingEntity attacker) {
        var weapon = attacker.getMainHandItem().getItem();
        if (weapon instanceof SwordItem || weapon instanceof AxeItem || weapon instanceof TridentItem) return true;
        // Bare-handed monsters use claws and teeth, the big ones simply hit hard.
        return attacker instanceof Enemy && attacker.getMainHandItem().isEmpty() && attacker.getBbWidth() < 1;
    }

    @SubscribeEvent
    static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Sessions.tick(player);
        HealthState state = HealthCapability.get(player);
        if (player.isAlive() && !Hardship.off(player.level())) Hands.tick(player, state);
        state.busy = Sessions.active(player) || Network.looksAtPanel(player);
        if (player.tickCount % Contagion.LOOK_TICKS == 0 && player.isAlive() && !player.isCreative() && !player.isSpectator() && !Hardship.off(player.level())) Contagion.look(player, state);
        if (player.isAlive() && player.tickCount % STEP_TICKS == 0) update(player);
    }

    /** The other half of ClientEvents.useItem: what is about to become a splint is not thrown or drunk. Last, because the client opens its panel first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void makeDo(PlayerInteractEvent.RightClickItem event) {
        if (Improvised.meant(event.getEntity(), event.getEntity(), event.getItemStack()) == null) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    // A client takes a body it knows nothing about for healthy. It gets the real one at once, not with the next step.
    @SubscribeEvent
    static void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Network.sync(player);
    }

    @SubscribeEvent
    static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Network.sync(player);
    }

    @SubscribeEvent
    static void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Network.sync(player);
    }

    @SubscribeEvent
    static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Sessions.leave(player);
    }

    /** One simulation step and everything that follows from it. */
    public static void update(ServerPlayer player) {
        HealthState state = HealthCapability.get(player);
        state.hardship = Hardship.of(player.level());
        if (Hardship.off(player.level())) {
            // Peaceful: vanilla hearts, and a body that nothing has ever happened to.
            state.reset();
        } else if (!player.isCreative() && !player.isSpectator()) {
            Physiology.step(state, Physiology.Surroundings.of(player), player.getRandom());
            state.record.watch(state, player.level().getDayTime());
            // Healing costs food, as vanilla regeneration does.
            for (BodyPart part : BodyPart.ALL) {
                if (state.limb(part).muscle < 100 || state.limb(part).skin < 100) {
                    player.causeFoodExhaustion(0.03F);
                    break;
                }
            }
        } else {
            state.unconscious = false; // Time stands still for this body, so it could never wake up.
        }
        report(player, state);
        if (state.isDead()) {
            kill(player);
            return;
        }
        boolean down = state.unconscious;
        if (down && player.isPassenger()) player.stopRiding();
        if (down && player.isUsingItem()) player.stopUsingItem();
        lieDown(player, down || state.sprawled > 0);
        scale(player, Attributes.MOVEMENT_SPEED, LEGS, down ? 0 : state.sprawled > 0 ? 0.12F : 0.25F + 0.75F * state.legFunction());
        scale(player, Attributes.ATTACK_DAMAGE, ARMS, 0.2F + 0.8F * state.armFunction(rightHanded(player)));
        Network.sync(player);
    }

    /** Runs on both sides, because a client works out its own player's pose. */
    public static void lieDown(Player player, boolean down) {
        if (down) player.setForcedPose(Pose.SWIMMING);
        else if (player.getForcedPose() == Pose.SWIMMING) player.setForcedPose(null);
    }

    private static boolean rightHanded(Player player) {
        return player.getMainArm() == HumanoidArm.RIGHT;
    }

    private static void scale(Player player, Attribute attribute, UUID id, float factor) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        AttributeModifier old = instance.getModifier(id);
        if (old != null && Math.abs(old.getAmount() - (factor - 1)) < 0.01) return;
        instance.removeModifier(id);
        if (factor < 0.99F) {
            instance.addTransientModifier(new AttributeModifier(id, "catastrophic injuries", factor - 1, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    /** Tells the player about everything sudden that happened since the last call. */
    public static void report(ServerPlayer player, HealthState state) {
        for (MedicalEvent event : state.events) {
            Records.event(player, state, event);
            SoundEvent sound = switch (event) {
                case BONE_BROKEN -> ModSounds.BONE_CRACK.get();
                case MALPRACTICE -> ModSounds.MISTAKE.get();
                case JOINT_DISLOCATED -> ModSounds.JOINT_POP.get();
                case LIMB_LOST -> ModSounds.LIMB_LOSS.get();
                case HEAD_STRUCK -> ModSounds.HEAD_IMPACT.get();
                case VOMITED -> ModSounds.GAG.get();
                case COUGHED_BLOOD, COUGHED_WATER, COUGHED -> ModSounds.COUGH.get();
                case WATER_INHALED -> ModSounds.CHOKE.get();
                case HEART_RESTARTED, WOKE_UP -> ModSounds.GASP.get();
                case SHOCK_SUCCEEDED, SHOCK_FAILED, NO_SHOCKABLE_RHYTHM -> ModSounds.SHOCK.get();
                case ARTERY_TORN -> ModSounds.ARTERY_BURST.get();
                case EYE_HIT -> ModSounds.EYE_HIT.get();
                case HEART_STOPPED_BY_SHOCK, CARDIAC_ARREST -> ModSounds.HEART_STOP.get();
                case STROKE, SEIZURE, PARALYSED -> ModSounds.NERVE_ZAP.get();
                case LUNG_COLLAPSED -> ModSounds.LUNG_STRAIN.get();
                case NODDED_OFF -> ModSounds.NOD_OFF.get();
                default -> null;
            };
            if (sound != null) play(player, sound, 0.8F);
            Network.Effect effect = switch (event) {
                case BONE_BROKEN -> Network.Effect.BONE;
                case LIMB_LOST -> Network.Effect.SPURT;
                case HEAD_STRUCK -> Network.Effect.HEAD;
                case VOMITED -> Network.Effect.VOMIT;
                case COUGHED_BLOOD -> Network.Effect.COUGH;
                case COUGHED_WATER, WATER_INHALED -> Network.Effect.WATER;
                case SHOCK_SUCCEEDED, SHOCK_FAILED, NO_SHOCKABLE_RHYTHM -> Network.Effect.SHOCK;
                case STROKE, SEIZURE, SECOND_IMPACT -> Network.Effect.STROKE;
                case HEART_STOPPED_BY_SHOCK -> Network.Effect.SHOCK;
                case ARTERY_TORN -> Network.Effect.ARTERY;
                case EYE_HIT -> Network.Effect.EYE;
                case HEART_RESTARTED, HEART_ATTACK -> Network.Effect.HEARTBEAT;
                case NODDED_OFF -> Network.Effect.NOD;
                default -> null;
            };
            if (effect != null) Network.effect(player, effect, event == MedicalEvent.LIMB_LOST ? lostLimb(state) : event == MedicalEvent.ARTERY_TORN ? torn(state) : BodyPart.THORAX);
            if (event == MedicalEvent.HEAD_STRUCK || event == MedicalEvent.COUGHED || event == MedicalEvent.NODDED_OFF) continue; // Felt, not told.
            if (event == MedicalEvent.VOMITED) {
                player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - 4));
                state.drink(-8 * Config.of(Config.THIRST));
            }
            if (event == MedicalEvent.SEIZURE) player.drop(player.getInventory().removeFromSelected(true), false);
            if (event == MedicalEvent.MEMORY_LAPSE) {
                if (Sessions.active(player)) continue; // Busy hands keep a mind in its place.
                Lapse.happen(player, state);
            }
            player.displayClientMessage(Component.translatable("event.catastrophic." + event.name().toLowerCase(Locale.ROOT)), true);
        }
        state.events.clear();
        if (state.ended != null) {
            Records.crisis(player, state, state.ended, state.endedWell);
            player.displayClientMessage(state.ended.ending(state.endedWell), true);
            SoundEvent sound = state.endedWell ? state.ended == Episode.CHOKING ? ModSounds.THROAT_FREE.get() : ModSounds.RELIEF.get() : ModSounds.WORSEN.get();
            player.connection.send(new ClientboundSoundEntityPacket(ForgeRegistries.SOUND_EVENTS.getHolder(sound).orElseThrow(),
                    SoundSource.PLAYERS, player, 0.7F, 1, player.getRandom().nextLong()));
            state.ended = null;
        }
    }

    private static void play(ServerPlayer at, SoundEvent sound, float volume) {
        at.level().playSound(null, at.blockPosition(), sound, SoundSource.PLAYERS, volume, 0.95F + at.getRandom().nextFloat() * 0.1F);
    }

    private static BodyPart lostLimb(HealthState state) {
        for (BodyPart part : BodyPart.ALL) if (state.limb(part).severed && state.limb(part).bleed > 0) return part;
        return BodyPart.THORAX;
    }

    private static BodyPart torn(HealthState state) {
        BodyPart worst = BodyPart.THORAX;
        for (BodyPart part : BodyPart.ALL) if (state.limb(part).artery > state.limb(worst).artery) worst = part;
        return worst;
    }

    public static void kill(ServerPlayer player) {
        HealthState state = HealthCapability.get(player);
        // Letting go before the body has: name what was killing it.
        DeathCause cause = state.deathCause();
        if (cause == null) {
            Physiology.Forecast forecast = Physiology.forecast(state, Physiology.Surroundings.of(player));
            cause = forecast == null ? DeathCause.SHOCK : forecast.cause();
        }
        ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                new ResourceLocation(Catastrophic.MOD_ID, cause.name().toLowerCase(Locale.ROOT)));
        player.hurt(new DamageSource(player.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type)), Float.MAX_VALUE);
    }

    /** A totem gives back a body that can live, not a healthy one. Brain damage and CTE stay. */
    @SubscribeEvent
    static void totem(LivingUseTotemEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        HealthState state = HealthCapability.get(player);
        state.fatal = null;
        state.blood = Math.max(state.blood, 4);
        state.internalBleed = 0;
        state.hemothorax = 0;
        state.sepsis = 0;
        state.arrested = false;
        state.fibrillation = 0;
        state.rhythmGuard = 60;
        state.heartRate = 90;
        state.oxygen = 99;
        state.systolic = 110;
        state.brain.hematoma = 0;
        state.pneumothorax = 0;
        state.toxins = Math.min(state.toxins, 40);
        state.shock = 0;
        state.airway = Math.min(state.airway, 20);
        state.lungWater = 0;
        state.soaked = Math.min(state.soaked, 20);
        state.lungEdema = Math.min(state.lungEdema, 20);
        state.pneumonia = Math.min(state.pneumonia, 40);
        state.awake = Math.min(state.awake, 6 * HealthState.DAY);
        state.brain.edema = Math.min(state.brain.edema, 15);
        state.episode = null;
        state.temperature = 37;
        state.hydration = Math.max(state.hydration, 50);
        for (Illness each : Illness.ALL) state.setIllness(each, Math.min(state.illness(each), 30));
        for (Organ organ : Organ.ALL) state.setOrgan(organ, Math.max(state.organ(organ), 45));
        state.brain.integrity = Math.max(state.brain.integrity, 30);
        for (BodyPart part : BodyPart.ALL) {
            state.limb(part).bleed = 0;
            state.limb(part).artery = 0;
            state.limb(part).burn = Math.min(state.limb(part).burn, 50);
        }
        state.limb(BodyPart.THORAX).muscle = Math.max(state.limb(BodyPart.THORAX).muscle, 50);
    }

    /** Instant health and similar effects mend tissue, because vanilla health is always full. */
    @SubscribeEvent
    static void heal(LivingHealEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        HealthState state = HealthCapability.get(player);
        for (BodyPart part : BodyPart.ALL) {
            var limb = state.limb(part);
            if (limb.severed) continue;
            limb.burn = Math.max(0, limb.burn - event.getAmount() * 2);
            limb.skin = Math.min(100, limb.skin + event.getAmount() * 3);
            limb.muscle = Math.min(100 - limb.necrosis, limb.muscle + event.getAmount() * 3);
            limb.bleed = Math.max(0, limb.bleed - event.getAmount() * 0.03F);
        }
    }

    @SubscribeEvent
    static void eat(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && !Hardship.off(player.level())) Contagion.swallow(player, event.getItem());
    }

    @SubscribeEvent
    static void jump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        HealthState state = HealthCapability.get(player);
        float legs = state.legFunction();
        if (legs < 0.95F) player.setDeltaMovement(player.getDeltaMovement().multiply(1, 0.55 + 0.45 * legs, 1));
        if (!player.level().isClientSide) state.pain = Math.min(100, state.pain + (1 - legs) * 12);
    }

    @SubscribeEvent
    static void dig(PlayerEvent.BreakSpeed event) {
        HealthState state = HealthCapability.get(event.getEntity());
        event.setNewSpeed(event.getNewSpeed() * (0.2F + 0.8F * state.armFunction(rightHanded(event.getEntity()))));
    }

    @SubscribeEvent
    static void attack(AttackEntityEvent event) {
        if (HealthCapability.get(event.getEntity()).unconscious) event.setCanceled(true);
    }

    @SubscribeEvent
    static void useItem(PlayerInteractEvent.RightClickItem event) {
        stopUnconscious(event);
    }

    @SubscribeEvent
    static void useBlock(PlayerInteractEvent.RightClickBlock event) {
        stopUnconscious(event);
    }

    @SubscribeEvent
    static void hitBlock(PlayerInteractEvent.LeftClickBlock event) {
        stopUnconscious(event);
    }

    @SubscribeEvent
    static void useEntity(PlayerInteractEvent.EntityInteract event) {
        stopUnconscious(event);
    }

    private static void stopUnconscious(PlayerInteractEvent event) {
        if (HealthCapability.get(event.getEntity()).unconscious) event.setCanceled(true);
    }

    @SubscribeEvent
    static void chat(ServerChatEvent event) {
        HealthState state = HealthCapability.get(event.getPlayer());
        if (state.brain.aphasia >= 10) {
            event.setMessage(Component.literal(Aphasia.garble(event.getRawText(), state.brain.aphasia, event.getPlayer().getRandom())));
        }
    }

    @SubscribeEvent
    static void commands(RegisterCommandsEvent event) {
        CatastrophicCommand.register(event.getDispatcher());
    }
}
