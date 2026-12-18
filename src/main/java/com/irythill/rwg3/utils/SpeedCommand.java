package com.irythill.rwg3.utils;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;

import com.irythill.rwg3.world.RwgCubicWorldType;

/** Changes the invoking player's active movement speed relative to the vanilla default. */
public final class SpeedCommand extends CommandBase {

    private static final float DEFAULT_FLY_SPEED = 0.05f;
    private static final float DEFAULT_WALK_SPEED = 0.1f;
    private static final double MAX_MULTIPLIER = 10d;
    private static final double MAX_LOCAL_FLIGHT_MULTIPLIER = 1000d;

    @Override
    public String getCommandName() {
        return "speed";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/speed <multiplier>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] arguments) {
        if (arguments.length != 1) throw new WrongUsageException(getCommandUsage(sender));

        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        double maximum = isLocalRwgPlayer(player) ? MAX_LOCAL_FLIGHT_MULTIPLIER : MAX_MULTIPLIER;
        double multiplier = parseDoubleBounded(sender, arguments[0], 0d, maximum);
        if (!Double.isFinite(multiplier)) throw new WrongUsageException(getCommandUsage(sender));
        float speed = (float) (multiplier * DEFAULT_FLY_SPEED);

        player.capabilities.setFlySpeed(speed);
        player.sendPlayerAbilities();
        sender.addChatMessage(new ChatComponentText("Flying speed set to " + arguments[0] + "x."));
    }

    private static boolean isLocalRwgPlayer(EntityPlayerMP player) {
        MinecraftServer server = MinecraftServer.getServer();
        return server.isSinglePlayer() && player.getCommandSenderName()
            .equals(server.getServerOwner())
            && player.dimension == 0
            && player.worldObj.getWorldInfo()
                .getTerrainType() instanceof RwgCubicWorldType;
    }
}
