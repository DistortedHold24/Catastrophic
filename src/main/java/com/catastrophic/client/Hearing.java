package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.catastrophic.health.HealthState;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.client.event.sound.PlayStreamingSourceEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;

/**
 * After a blow to the head, or close to fainting, the world sounds as if through a wall. The mod's own sounds stay clear,
 * they come from inside. The deaf hear neither.
 */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT)
final class Hearing {
    /** 0 normal, just below 1 nearly deaf to high sounds, 1 deaf. Written by the game, read by the sound thread. */
    private static volatile float dull;
    /** What the sounds that already play were last told. */
    private static float told;
    /** The OpenAL names of everything that plays, and whether it is one of the mod's own. */
    private static final Map<Integer, Boolean> PLAYING = new HashMap<>();
    private static int filter;
    private static Field source;
    private static boolean broken;

    private Hearing() {}

    static void listen(HealthState s) {
        dull = s.deafness >= HealthState.DEAF ? 1 : s.unconscious ? 0.92F : Mth.clamp(Math.max((50 - s.consciousness) / 45, s.deafness / 100), 0, 0.97F);
        if (Math.abs(dull - told) > 0.03F || dull != told && (dull == 1 || dull == 0)) retune();
    }

    /** Music and rain go on for minutes, so they have to follow. */
    private static synchronized void retune() {
        told = dull;
        if (broken || source == null) return;
        PLAYING.keySet().removeIf(each -> !AL10.alIsSource(each));
        PLAYING.forEach(Hearing::muffle);
        AL10.alGetError();
    }

    // Both run on the sound thread, right after a sound started.
    @SubscribeEvent
    static void start(PlaySoundSourceEvent event) {
        start(event.getSound(), event.getChannel());
    }

    @SubscribeEvent
    static void start(PlayStreamingSourceEvent event) {
        start(event.getSound(), event.getChannel());
    }

    private static synchronized void start(SoundInstance sound, Channel channel) {
        if (broken) return;
        try {
            if (source == null) prepare();
            int name = source.getInt(channel);
            boolean own = sound.getLocation().getNamespace().equals(Catastrophic.MOD_ID);
            PLAYING.put(name, own);
            AL10.alGetError();
            muffle(name, own);
            AL10.alGetError();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true; // No effects extension on this sound card: everything simply stays clear.
            LogUtils.getLogger().info("Muffled hearing is off: {}", e.toString());
        }
    }

    private static void muffle(int name, boolean own) {
        float d = own && dull < 1 ? 0 : dull;
        if (d >= 0.05F) {
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, d >= 1 ? 0 : 1 - d * 0.45F - Math.max(0, d - 0.7F) * 1.6F);
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, (float) Math.pow(1 - d, 2));
        }
        AL11.alSourcei(name, EXTEfx.AL_DIRECT_FILTER, d < 0.05F ? EXTEfx.AL_FILTER_NULL : filter);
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
