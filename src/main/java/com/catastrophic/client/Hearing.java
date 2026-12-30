package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.catastrophic.health.HealthState;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;

/** After a blow to the head, or close to fainting, the world sounds as if through a wall. The mod's own sounds stay clear: they come from inside. */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT)
final class Hearing {
    /** 0 normal, 1 nearly deaf to high sounds. Written by the game, read by the sound thread. */
    private static volatile float dull;
    private static int filter;
    private static Field source;
    private static boolean broken;

    private Hearing() {}

    static void listen(HealthState s) {
        dull = s.unconscious ? 0.92F : Mth.clamp(Math.max((s.brain.concussion - 35) / 60, Math.max((50 - s.consciousness) / 45, s.deafness / 100)), 0, 0.97F);
    }

    /** Runs on the sound thread, right after a sound started. */
    @SubscribeEvent
    static void start(PlaySoundSourceEvent event) {
        if (broken || dull < 0.05F || event.getSound().getLocation().getNamespace().equals(Catastrophic.MOD_ID)) return;
        try {
            if (source == null) prepare();
            AL10.alGetError();
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, 1 - dull * 0.45F - Math.max(0, dull - 0.7F) * 1.6F);
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, (float) Math.pow(1 - dull, 2));
            AL11.alSourcei(source.getInt(event.getChannel()), EXTEfx.AL_DIRECT_FILTER, filter);
            AL10.alGetError();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true; // No effects extension on this sound card: everything simply stays clear.
            LogUtils.getLogger().info("Muffled hearing is off: {}", e.toString());
        }
    }

    private static void prepare() throws ReflectiveOperationException {
        if (!ALC10.alcIsExtensionPresent(ALC10.alcGetContextsDevice(ALC10.alcGetCurrentContext()), "ALC_EXT_EFX")) throw new IllegalStateException("no EFX");
        filter = EXTEfx.alGenFilters();
        EXTEfx.alFilteri(filter, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
        // The only final int of a channel is its OpenAL name. Looked up by shape, which release names do not change.
        for (Field field : Channel.class.getDeclaredFields()) {
            if (field.getType() != int.class || Modifier.isStatic(field.getModifiers()) || !Modifier.isFinal(field.getModifiers())) continue;
            field.setAccessible(true);
            source = field;
            return;
        }
        throw new NoSuchFieldException("Channel.source");
    }
}
