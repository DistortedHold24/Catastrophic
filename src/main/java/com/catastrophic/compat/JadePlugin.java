package com.catastrophic.compat;

import com.catastrophic.client.JadeView;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Jade makes this on both sides, but only asks for the view on the client. */
@WailaPlugin
public final class JadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        JadeView.register(registration);
    }
}
