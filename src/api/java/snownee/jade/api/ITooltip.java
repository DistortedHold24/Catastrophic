package snownee.jade.api;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.ui.IElement;

public interface ITooltip {
    void clear();

    default void add(Component line) {}

    default void add(IElement element) {}

    List<IElement> get(ResourceLocation tag);
}
