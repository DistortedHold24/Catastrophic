package com.catastrophic;

import net.minecraft.core.particles.ParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import team.lodestar.lodestone.systems.particle.world.type.LodestoneWorldParticleType;

/** Lodestone particles with the mod's own sprites. Pictures: tools/ui_art.py. */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Catastrophic.MOD_ID);

    public static final RegistryObject<LodestoneWorldParticleType> BLOOD = PARTICLES.register("blood", LodestoneWorldParticleType::new);
    public static final RegistryObject<LodestoneWorldParticleType> SPLAT = PARTICLES.register("splat", LodestoneWorldParticleType::new);
    public static final RegistryObject<LodestoneWorldParticleType> BONE = PARTICLES.register("bone", LodestoneWorldParticleType::new);
    public static final RegistryObject<LodestoneWorldParticleType> ARC = PARTICLES.register("arc", LodestoneWorldParticleType::new);
    public static final RegistryObject<LodestoneWorldParticleType> SPARK = PARTICLES.register("spark", LodestoneWorldParticleType::new);
    public static final RegistryObject<LodestoneWorldParticleType> PULSE = PARTICLES.register("pulse", LodestoneWorldParticleType::new);
    public static final RegistryObject<LodestoneWorldParticleType> BREATH = PARTICLES.register("breath", LodestoneWorldParticleType::new);
    public static final RegistryObject<LodestoneWorldParticleType> MIASMA = PARTICLES.register("miasma", LodestoneWorldParticleType::new);

    public static final RegistryObject<LodestoneWorldParticleType> STAR = PARTICLES.register("star", LodestoneWorldParticleType::new);
    public static final RegistryObject<LodestoneWorldParticleType> MOTE = PARTICLES.register("mote", LodestoneWorldParticleType::new);
    public static final RegistryObject<LodestoneWorldParticleType> FLAKE = PARTICLES.register("flake", LodestoneWorldParticleType::new);

    private ModParticles() {}
}
