package snownee.jade.api;

public interface IWailaPlugin {
    default void registerClient(IWailaClientRegistration registration) {}
}
