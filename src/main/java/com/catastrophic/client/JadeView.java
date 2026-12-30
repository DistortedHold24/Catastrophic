package com.catastrophic.client;

import com.catastrophic.Config;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import snownee.jade.api.Accessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.ui.IElement;

/** What Jade tells a player: no more than they could see and remember by themselves, and nothing truer than what they believe. */
public final class JadeView {
    /** After everybody else, so that nothing is added to what has been taken away. */
    private static final int LAST = Integer.MAX_VALUE;
    private static final ResourceLocation NAME = new ResourceLocation("jade", "object_name");

    private JadeView() {}

    public static void register(IWailaClientRegistration registration) {
        registration.addRayTraceCallback(LAST, (hit, seen, original) -> seen == null || hidden(seen) ? null : seen);
        registration.addTooltipCollectedCallback(LAST, JadeView::read);
    }

    @Nullable
    private static HealthState mind() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null || player.isSpectator() ? null : HealthCapability.get(player);
    }

    /** Things keep the same number as in the inventory: a forgotten stone is forgotten in the wall as well. */
    private static int number(Accessor<?> seen) {
        if (seen.getTarget() instanceof Entity entity) return entity instanceof Player ? entity.getUUID().hashCode() : entity.getType().hashCode();
        return seen.getPickedResult().getItem().hashCode();
    }

    private static boolean hidden(Accessor<?> seen) {
        HealthState s = mind();
        return s != null && (Config.JADE_BLIND.get() && (s.unconscious || s.blindness() > 0.5F || Forgetting.dark()) || Config.JADE_FORGETS.get() && Forgetting.gone(number(seen), 22));
    }

    private static void read(ITooltip tooltip, Accessor<?> seen) {
        HealthState s = mind();
        if (s == null) return;
        boolean stranger = seen.getTarget() instanceof Player;
        if (Config.JADE_FORGETS.get() && Forgetting.gone(number(seen), stranger ? 12 : 3)) {
            tooltip.clear();
            tooltip.add(Component.translatable(stranger ? "tooltip.catastrophic.stranger" : "tooltip.catastrophic.forgotten").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        // A mind that sees what is not there reads what is not there, and changes its opinion every few seconds.
        float loose = Math.max(Phantoms.strength(s), s.tripping());
        int mixed = Math.floorMod((number(seen) * 0x9E3779B9 ^ Minecraft.getInstance().player.tickCount / 120 * 0x85EBCA6B) * 0x2C1B3C6D >>> 8, 10_000);
        if (!Config.JADE_MIXES.get() || loose <= 0.2F || mixed % 100 >= loose * 70) {
            // Contents, progress and whatever add-ons know take a clear head and good eyes. The name is left.
            if (Config.JADE_DETAILS.get() && (loose > 0.2F || s.brain.memoryLoss() > 3 || s.blindness() > 0.25F || s.consciousness < 60)) {
                List<IElement> name = List.copyOf(tooltip.get(NAME));
                tooltip.clear();
                name.forEach(tooltip::add);
            }
            return;
        }
        tooltip.clear();
        BuiltInRegistries.ITEM.getHolder(mixed * 7919 % BuiltInRegistries.ITEM.size()).ifPresent(item -> tooltip.add(item.value().getDescription()));
    }
}
