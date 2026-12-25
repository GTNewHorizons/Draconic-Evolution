package com.brandon3055.draconicevolution.common.utils;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.Event;

public class PlayerUtils {

    /** The tile each player opened a screen of from far away, with a remote accessor for example. */
    private static final Map<EntityPlayer, WeakReference<TileEntity>> REMOTE_SCREENS = new WeakHashMap<>();

    public static boolean isOp(String paramString) {
        MinecraftServer localMinecraftServer = FMLCommonHandler.instance().getMinecraftServerInstance();
        paramString = paramString.trim();
        for (String str : localMinecraftServer.getConfigurationManager().func_152606_n()) {
            if (paramString.equalsIgnoreCase(str)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the block is loaded, close enough to click and not spawn protected. */
    public static boolean canReachBlock(EntityPlayer player, int x, int y, int z) {
        return isClose(player, x, y, z) && player.worldObj.blockExists(x, y, z)
                && player.worldObj.canMineBlock(player, x, y, z);
    }

    private static boolean isClose(EntityPlayer player, int x, int y, int z) {
        return player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) <= 64;
    }

    /** Call on the server when a player opens a screen that has no container. */
    public static void onScreenOpened(EntityPlayer player, TileEntity tile) {
        if (tile == null || !(player instanceof EntityPlayerMP clicker) || clicker.playerNetServerHandler == null) {
            return;
        }
        // Remote mods click with a stand-in that is always close
        EntityPlayer realPlayer = clicker.playerNetServerHandler.playerEntity;
        if (isClose(realPlayer, tile.xCoord, tile.yCoord, tile.zCoord)) {
            REMOTE_SCREENS.remove(realPlayer);
        } else {
            REMOTE_SCREENS.put(realPlayer, new WeakReference<>(tile));
        }
    }

    private static boolean isRemoteScreen(EntityPlayer player, TileEntity tile) {
        WeakReference<TileEntity> opened = REMOTE_SCREENS.get(player);
        return tile != null && opened != null && opened.get() == tile;
    }

    /** Whether the player could right click the block right now, or has its screen open through a remote mod. */
    public static boolean canUseBlock(EntityPlayer player, int x, int y, int z) {
        if (!player.worldObj.blockExists(x, y, z) || !player.worldObj.canMineBlock(player, x, y, z)) return false;
        if (!isClose(player, x, y, z) && !isRemoteScreen(player, player.worldObj.getTileEntity(x, y, z))) return false;
        PlayerInteractEvent event = ForgeEventFactory
                .onPlayerInteract(player, PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK, x, y, z, 1, player.worldObj);
        return !event.isCanceled() && event.useBlock != Event.Result.DENY;
    }
}
