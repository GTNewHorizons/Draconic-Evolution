package com.brandon3055.draconicevolution.common.container;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.ForgeHooks;

/** For block screens with buttons and no slots. */
public class ContainerButtonScreen extends Container {

    private final TileEntity tile;

    public ContainerButtonScreen(TileEntity tile) {
        this.tile = tile;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return player.worldObj == tile.getWorldObj()
                && player.getDistanceSq(tile.xCoord + 0.5, tile.yCoord + 0.5, tile.zCoord + 0.5) <= 64
                && player.worldObj.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) == tile;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int slot) {
        return null;
    }

    /** The tile at this position if the player has its screen open, otherwise null. */
    public static TileEntity getOpenTile(EntityPlayer player, int x, int y, int z) {
        if (!(player.openContainer instanceof ContainerButtonScreen container)
                || !ForgeHooks.canInteractWith(player, container)
                || !player.worldObj.blockExists(x, y, z)) {
            return null;
        }
        TileEntity tile = player.worldObj.getTileEntity(x, y, z);
        return tile == container.tile ? tile : null;
    }
}
