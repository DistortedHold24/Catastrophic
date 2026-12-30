package snownee.jade.api.callback;

import net.minecraft.world.phys.HitResult;
import snownee.jade.api.Accessor;

@FunctionalInterface
public interface JadeRayTraceCallback {
    Accessor<?> onRayTrace(HitResult hit, Accessor<?> accessor, Accessor<?> original);
}
