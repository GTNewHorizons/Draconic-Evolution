package com.brandon3055.draconicevolution.common.utils;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;

import cpw.mods.fml.common.FMLCommonHandler;

public class PlayerUtils {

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
        return player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) <= 64 && player.worldObj.blockExists(x, y, z)
                && player.worldObj.canMineBlock(player, x, y, z);
    }
}
