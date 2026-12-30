package snownee.jade.api;

import snownee.jade.api.callback.JadeRayTraceCallback;
import snownee.jade.api.callback.JadeTooltipCollectedCallback;

public interface IWailaClientRegistration {
    void addRayTraceCallback(int priority, JadeRayTraceCallback callback);

    void addTooltipCollectedCallback(int priority, JadeTooltipCollectedCallback callback);
}
