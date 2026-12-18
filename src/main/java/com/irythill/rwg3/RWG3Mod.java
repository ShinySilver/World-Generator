package com.irythill.rwg3;

import net.minecraftforge.common.config.Configuration;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.irythill.rwg3.utils.SpeedCommand;
import com.irythill.rwg3.world.biome.BiomeCatalog;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

@Mod(
    modid = RWG3Mod.MODID,
    version = Tags.VERSION,
    name = "RWG3",
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required-after:cubicchunks;required-after:endlessids;after:BiomesOPlenty")
public final class RWG3Mod {

    public static final String MODID = "rwg3";
    public static final Logger LOG = LogManager.getLogger(MODID);

    private int biomeBaseId;

    @SidedProxy(clientSide = "com.irythill.rwg3.ClientProxy", serverSide = "com.irythill.rwg3.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        var config = new Configuration(event.getSuggestedConfigurationFile());
        config.load();
        biomeBaseId = config.get("biomes", "baseId", 300)
            .getInt();
        if (config.hasChanged()) config.save();
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        BiomeCatalog.register(biomeBaseId);
        proxy.init();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new SpeedCommand());
    }
}
