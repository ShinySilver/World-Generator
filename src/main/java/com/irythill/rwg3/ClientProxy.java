package com.irythill.rwg3;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.irythill.rwg3.world.RwgCubicWorldType;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;

public final class ClientProxy extends CommonProxy {

    private static final String COMPASS_GRANTED = "rwg3DevNaturesCompassGranted";

    private String profileWorld = System.getProperty("rwg3.profileWorld");

    @Override
    public void init() {
        super.init();
        if (profileWorld != null || Boolean.getBoolean("rwg3.dev.giveNaturesCompass")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void startProfileWorld(TickEvent.ClientTickEvent event) {
        if (profileWorld == null || event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        if (!(client.currentScreen instanceof GuiMainMenu)) return;
        String world = profileWorld;
        profileWorld = null;
        if (!client.getSaveLoader()
            .canLoadWorld(world)) {
            throw new IllegalStateException("Profile world is missing: " + world);
        }
        client.launchIntegratedServer(world, world, null);
    }

    @SubscribeEvent
    public void giveDevCompass(PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP player) || !player.capabilities.isCreativeMode
            || !(player.worldObj.getWorldInfo()
                .getTerrainType() instanceof RwgCubicWorldType))
            return;

        NBTTagCompound data = player.getEntityData();
        NBTTagCompound persisted = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(COMPASS_GRANTED)) return;

        Item compass = GameRegistry.findItem("naturescompass", "NaturesCompass");
        if (compass == null) return;
        if (!player.inventory.hasItem(compass) && !player.inventory.addItemStackToInventory(new ItemStack(compass))) {
            return;
        }

        persisted.setBoolean(COMPASS_GRANTED, true);
        data.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }
}
