package com.openclient;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

import java.util.Map;

/** Early-start hook. Only used to remove the 30 FPS limit on the title screen. */
@IFMLLoadingPlugin.MCVersion("1.8.9")
@IFMLLoadingPlugin.TransformerExclusions({"com.openclient.OpenCore", "com.openclient.FpsTransformer", "com.openclient.LoadTransformer", "com.openclient.SkyTransformer", "com.openclient.OldAnimTransformer", "com.openclient.LeafTransformer", "com.openclient.SplashSetup", "com.openclient.SplashTransformer", "com.openclient.SplashHook"})
public class OpenCore implements IFMLLoadingPlugin {
    public OpenCore() { System.setProperty("openclient.core", "1"); System.out.println("[OpenClient] coremod loaded (title FPS + loading screen hooks are active)"); }
    @Override public String[] getASMTransformerClass() { return new String[]{"com.openclient.FpsTransformer", "com.openclient.LoadTransformer", "com.openclient.SkyTransformer", "com.openclient.SplashTransformer", "com.openclient.OldAnimTransformer", "com.openclient.LeafTransformer"}; }
    @Override public String getModContainerClass() { return null; }
    @Override public String getSetupClass() { return null; }
    @Override public void injectData(Map<String, Object> data) {
        try {
            Object dir = data.get("mcLocation");
            if (dir instanceof java.io.File) SplashSetup.run((java.io.File) dir);
        } catch (Throwable ignored) {}
    }
    @Override public String getAccessTransformerClass() { return null; }
}
