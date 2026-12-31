package com.brandon3055.draconicevolution.common.network;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.brandon3055.draconicevolution.common.ModItems;
import com.brandon3055.draconicevolution.common.handler.ConfigHandler;
import com.brandon3055.draconicevolution.common.utils.ItemNBTHelper;
import com.brandon3055.draconicevolution.common.utils.Teleporter;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class TeleporterPacket implements IMessage {

    public static final int ADDDESTINATION = 0;
    public static final int REMOVEDESTINATION = 1;
    public static final int UPDATENAME = 2;
    public static final int UPDATELOCK = 3;
    public static final int CHANGESELECTION = 4;
    public static final int UPDATEOFFSET = 5;
    public static final int ADDFUEL = 6;
    public static final int UPDATEDESTINATION = 7;
    public static final int TELEPORT = 8;
    public static final int SCROLL = 9;
    public static final int MOVELOCATION = 10;

    public static final int MAX_LOCATIONS = 100;
    public static final int MAX_NAME_LENGTH = 40;

    private int data = 0;
    private boolean dataB;
    private byte function = -1;
    private String name;

    public TeleporterPacket() {}

    public TeleporterPacket(int function, int data, boolean b) {
        this.data = data;
        this.function = (byte) function;
        this.dataB = b;
    }

    public TeleporterPacket(String name, int function) {
        this.name = name;
        this.function = (byte) function;
    }

    public TeleporterPacket(String name, int function, int data) {
        this.data = data;
        this.name = name;
        this.function = (byte) function;
    }

    @Override
    public void toBytes(ByteBuf bytes) {
        bytes.writeByte(function);
        if (function == ADDDESTINATION) {
            ByteBufUtils.writeUTF8String(bytes, name);
        }

        if (function == UPDATELOCK || function == MOVELOCATION) {
            bytes.writeInt(data);
            bytes.writeBoolean(dataB);
        }

        if (function == UPDATEOFFSET || function == CHANGESELECTION
                || function == REMOVEDESTINATION
                || function == ADDFUEL
                || function == UPDATEDESTINATION
                || function == SCROLL) {
            bytes.writeInt(data);
        }

        if (function == UPDATENAME) {
            ByteBufUtils.writeUTF8String(bytes, name);
            bytes.writeInt(data);
        }

        if (function == TELEPORT) {
            bytes.writeInt(data);
        }
    }

    @Override
    public void fromBytes(ByteBuf bytes) {
        function = bytes.readByte();
        if (function == ADDDESTINATION) {
            name = ByteBufUtils.readUTF8String(bytes);
        }

        if (function == UPDATELOCK || function == MOVELOCATION) {
            data = bytes.readInt();
            dataB = bytes.readBoolean();
        }

        if (function == UPDATEOFFSET || function == CHANGESELECTION
                || function == REMOVEDESTINATION
                || function == ADDFUEL
                || function == UPDATEDESTINATION
                || function == SCROLL) {
            data = bytes.readInt();
        }

        if (function == UPDATENAME) {
            name = ByteBufUtils.readUTF8String(bytes);
            data = bytes.readInt();
        }

        if (function == TELEPORT) {
            data = bytes.readInt();
        }
    }

    public static class Handler implements IMessageHandler<TeleporterPacket, IMessage> {

        @Override
        public IMessage onMessage(TeleporterPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ItemStack teleporter = player.getHeldItem();
            if (teleporter == null || teleporter.getItem() != ModItems.teleporterMKII) return null;

            NBTTagCompound compound = teleporter.getTagCompound();
            if (compound == null) compound = new NBTTagCompound();
            NBTTagList list = (NBTTagList) compound.getTag("Locations");
            if (list == null) list = new NBTTagList();

            if (message.function == UPDATEDESTINATION || message.function == UPDATELOCK
                    || message.function == REMOVEDESTINATION
                    || message.function == UPDATENAME
                    || message.function == TELEPORT) {
                if (message.data < 0 || message.data >= list.tagCount()) return null;
            }

            if (message.name != null && message.name.length() > MAX_NAME_LENGTH) return null;

            if (message.function == ADDDESTINATION) {
                if (list.tagCount() >= MAX_LOCATIONS) return null;
                NBTTagCompound tag = new NBTTagCompound();
                Teleporter.TeleportLocation location = new Teleporter.TeleportLocation();
                location.setName(message.name);
                setToPlayer(location, player);
                location.writeToNBT(tag);
                list.appendTag(tag);
                compound.setTag("Locations", list);
                teleporter.setTagCompound(compound);
            }

            if (message.function == SCROLL) {
                int selected = ItemNBTHelper.getShort(teleporter, "Selection", (short) 0);
                int selectionOffset = ItemNBTHelper.getInteger(teleporter, "SelectionOffset", 0);
                int maxSelect = Math.min(list.tagCount() - 1, 11);
                int maxOffset = Math.max(list.tagCount() - 12, 0);

                if (message.data > 0 && selected < maxSelect) {
                    ItemNBTHelper.setShort(teleporter, "Selection", (short) (selected + 1));
                    return null;
                }
                if (message.data > 0 && selectionOffset < maxOffset) {
                    ItemNBTHelper.setInteger(teleporter, "SelectionOffset", selectionOffset + 1);
                    return null;
                }
                if (message.data < 0 && selected > 0) {
                    ItemNBTHelper.setShort(teleporter, "Selection", (short) (selected - 1));
                    return null;
                }
                if (message.data < 0 && selectionOffset > 0) {
                    ItemNBTHelper.setInteger(teleporter, "SelectionOffset", selectionOffset - 1);
                    return null;
                }
            }

            if (message.function == UPDATEDESTINATION) {
                NBTTagCompound tag = list.getCompoundTagAt(message.data);
                Teleporter.TeleportLocation location = new Teleporter.TeleportLocation();
                location.readFromNBT(tag);
                setToPlayer(location, player);
                location.writeToNBT(tag);
                list.func_150304_a(message.data, tag);
                compound.setTag("Locations", list);
                teleporter.setTagCompound(compound);
            }

            if (message.function == UPDATELOCK) {
                list.getCompoundTagAt(message.data).setBoolean("WP", message.dataB);
                compound.setTag("Locations", list);
                teleporter.setTagCompound(compound);
            }

            if (message.function == REMOVEDESTINATION) {
                list.removeTag(message.data);
                compound.setTag("Locations", list);
                teleporter.setTagCompound(compound);
            }

            if (message.function == UPDATENAME) {
                list.getCompoundTagAt(message.data).setString("Name", message.name);
                compound.setTag("Locations", list);
                teleporter.setTagCompound(compound);
            }

            if (message.function == TELEPORT) {
                int fuel = ItemNBTHelper.getInteger(teleporter, "Fuel", 0);
                if (!player.capabilities.isCreativeMode) {
                    if (fuel <= 0) return null;
                    ItemNBTHelper.setInteger(teleporter, "Fuel", fuel - 1);
                }
                Teleporter.TeleportLocation destination = new Teleporter.TeleportLocation();
                destination.readFromNBT(list.getCompoundTagAt(message.data));
                destination.sendEntityToCoords(player);
            }

            if (message.function == MOVELOCATION) {
                int selected = ItemNBTHelper.getShort(teleporter, "Selection", (short) 0);
                int selectionOffset = ItemNBTHelper.getInteger(teleporter, "SelectionOffset", 0);
                int maxSelect = Math.min(list.tagCount() - 1, 11);
                int maxOffset = Math.max(list.tagCount() - 12, 0);
                if (selected < 0 || selected > maxSelect || selectionOffset < 0 || selectionOffset > maxOffset) {
                    return null;
                }

                if (message.dataB) // up
                {
                    if (selected > 0) {
                        NBTTagCompound temp = list.getCompoundTagAt(selected + selectionOffset);
                        list.func_150304_a(
                                selected + selectionOffset,
                                list.getCompoundTagAt(selected + selectionOffset - 1));
                        list.func_150304_a(selected + selectionOffset - 1, temp);
                        compound.setTag("Locations", list);
                        teleporter.setTagCompound(compound);
                        ItemNBTHelper.setShort(
                                teleporter,
                                "Selection",
                                (short) (ItemNBTHelper.getShort(teleporter, "Selection", (short) 0) - 1));
                    }
                } else // down
                {
                    if (selected < maxSelect) {
                        NBTTagCompound temp = list.getCompoundTagAt(selected + selectionOffset);
                        list.func_150304_a(
                                selected + selectionOffset,
                                list.getCompoundTagAt(selected + selectionOffset + 1));
                        list.func_150304_a(selected + selectionOffset + 1, temp);
                        compound.setTag("Locations", list);
                        teleporter.setTagCompound(compound);
                        ItemNBTHelper.setShort(
                                teleporter,
                                "Selection",
                                (short) (ItemNBTHelper.getShort(teleporter, "Selection", (short) 0) + 1));
                    }
                }
            }

            if (message.function == ADDFUEL) {
                int fuel = ItemNBTHelper.getInteger(teleporter, "Fuel", 0);
                int count = 0;
                for (int i = 0; i < message.data; i++) {
                    if (player.inventory.hasItem(Items.ender_pearl)) {
                        player.inventory.consumeInventoryItem(Items.ender_pearl);
                        count++;
                    } else break;
                }
                ItemNBTHelper.setInteger(teleporter, "Fuel", fuel + (ConfigHandler.teleporterUsesPerPearl * count));
            }

            if (message.function == CHANGESELECTION) {
                ItemNBTHelper.setShort(teleporter, "Selection", (short) message.data);
            }

            if (message.function == UPDATEOFFSET) {
                ItemNBTHelper.setInteger(teleporter, "SelectionOffset", message.data);
            }
            return null;
        }

        private static void setToPlayer(Teleporter.TeleportLocation location, EntityPlayerMP player) {
            location.setXCoord(player.posX);
            location.setYCoord(player.posY);
            location.setZCoord(player.posZ);
            location.setPitch(player.rotationPitch);
            location.setYaw(player.rotationYaw);
            location.setDimension(player.dimension);
            location.setDimentionName(player.worldObj.provider.getDimensionName());
        }
    }
}
