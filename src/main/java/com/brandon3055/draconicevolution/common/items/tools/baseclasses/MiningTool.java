package com.brandon3055.draconicevolution.common.items.tools.baseclasses;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MaterialLiquid;
import net.minecraft.client.Minecraft;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.server.S18PacketEntityTeleport;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.world.BlockEvent;

import com.brandon3055.draconicevolution.common.handler.ConfigHandler;
import com.brandon3055.draconicevolution.common.lib.References;
import com.brandon3055.draconicevolution.common.utils.IConfigurableItem;
import com.brandon3055.draconicevolution.common.utils.IUpgradableItem;
import com.brandon3055.draconicevolution.common.utils.InfoHelper;
import com.brandon3055.draconicevolution.common.utils.ItemConfigField;
import com.brandon3055.draconicevolution.common.utils.ItemNBTHelper;
import com.brandon3055.draconicevolution.integration.ModHelper;

/**
 * Created by Brandon on 2/01/2015. Modified by bartimaeusnek on 23/05/2018
 */
public abstract class MiningTool extends ToolBase implements IUpgradableItem {

    /** The player area mining right now. Only used on the server thread. */
    private static EntityPlayer areaMiner;

    public MiningTool(ToolMaterial material) {
        super(0, material, null);
    }

    public Map<Block, Integer> getObliterationList(ItemStack stack) {
        Map<Block, Integer> blockMap = new HashMap<Block, Integer>();

        NBTTagCompound compound = ItemNBTHelper.getCompound(stack);

        if (compound.hasNoTags()) return blockMap;
        for (int i = 0; i < 9; i++) {
            NBTTagCompound tag = new NBTTagCompound();
            if (compound.hasKey("Item" + i)) tag = compound.getCompoundTag("Item" + i);

            if (tag.hasNoTags()) continue;

            ItemStack stack1 = ItemStack.loadItemStackFromNBT(tag);

            if (stack1 != null && stack1.getItem() instanceof ItemBlock)
                blockMap.put(Block.getBlockFromItem(stack1.getItem()), stack1.getItemDamage());
        }

        return blockMap;
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, int x, int y, int z, EntityPlayer player) {
        int radius = IConfigurableItem.ProfileHelper.getInteger(stack, References.DIG_AOE, 0);
        int depth = IConfigurableItem.ProfileHelper.getInteger(stack, References.DIG_DEPTH, 1) - 1;

        return getEnergyStored(stack) >= energyPerOperation && (radius > 0)
                ? breakAOEBlocks(stack, x, y, z, radius, depth, player)
                : super.onBlockStartBreak(stack, x, y, z, player);
    }

    @Override
    public boolean onBlockDestroyed(ItemStack stack, World p_150894_2_, Block p_150894_3_, int p_150894_4_,
            int p_150894_5_, int p_150894_6_, EntityLivingBase p_150894_7_) {
        if (IConfigurableItem.ProfileHelper.getInteger(stack, References.DIG_AOE, 0) == 0)
            extractEnergy(stack, energyPerOperation, false);
        return super.onBlockDestroyed(
                stack,
                p_150894_2_,
                p_150894_3_,
                p_150894_4_,
                p_150894_5_,
                p_150894_6_,
                p_150894_7_);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        ToolHandler.updateGhostBlocks(player, world);
        return super.onItemRightClick(stack, world, player);
    }

    public boolean breakAOEBlocks(ItemStack stack, int x, int y, int z, int breakRadius, int breakDepth,
            EntityPlayer player) {
        Map<Block, Integer> blockMap = IConfigurableItem.ProfileHelper.getBoolean(stack, References.OBLITERATE, false)
                ? getObliterationList(stack)
                : new HashMap<Block, Integer>();
        Block block = player.worldObj.getBlock(x, y, z);
        int meta = player.worldObj.getBlockMetadata(x, y, z);
        boolean effective = false;

        if (block != null) {
            for (String s : getToolClasses(stack)) {
                if (block.isToolEffective(s, meta) || func_150893_a(stack, block) > 1F) effective = true;
            }
        }

        if (!effective) return true;

        float refStrength = ForgeHooks.blockStrength(block, player, player.worldObj, x, y, z);

        MovingObjectPosition mop = ToolHandler.raytraceFromEntity(player.worldObj, player, 4.5d);
        if (mop == null) {
            ToolHandler.updateGhostBlocks(player, player.worldObj);
            return true;
        }
        int sideHit = mop.sideHit;

        int xMax = breakRadius;
        int xMin = breakRadius;
        int yMax = breakRadius;
        int yMin = breakRadius;
        int zMax = breakRadius;
        int zMin = breakRadius;
        int yOffset = 0;

        switch (sideHit) {
            case 0:
                yMax = breakDepth;
                yMin = 0;
                zMax = breakRadius;
                break;
            case 1:
                yMin = breakDepth;
                yMax = 0;
                zMax = breakRadius;
                break;
            case 2:
                xMax = breakRadius;
                zMin = 0;
                zMax = breakDepth;
                yOffset = breakRadius - 1;
                break;
            case 3:
                xMax = breakRadius;
                zMax = 0;
                zMin = breakDepth;
                yOffset = breakRadius - 1;
                break;
            case 4:
                xMax = breakDepth;
                xMin = 0;
                zMax = breakRadius;
                yOffset = breakRadius - 1;
                break;
            case 5:
                xMin = breakDepth;
                xMax = 0;
                zMax = breakRadius;
                yOffset = breakRadius - 1;
                break;
        }

        if (IConfigurableItem.ProfileHelper.getBoolean(stack, References.BASE_SAFE_AOE, false)) {
            for (int xPos = x - xMin; xPos <= x + xMax; xPos++) {
                for (int yPos = y + yOffset - yMin; yPos <= y + yOffset + yMax; yPos++) {
                    for (int zPos = z - zMin; zPos <= z + zMax; zPos++) {
                        TileEntity te = player.worldObj.getTileEntity(xPos, yPos, zPos);
                        if (te != null) {
                            if (player.worldObj.isRemote) {
                                player.addChatComponentMessage(new ChatComponentTranslation("msg.de.baseSafeAOW.txt"));
                            } else {
                                ((EntityPlayerMP) player).playerNetServerHandler
                                        .sendPacket(new S23PacketBlockChange(x, y, z, player.worldObj));
                            }
                            return true;
                        }
                    }
                }
            }
        }

        Map<Integer, Float> strengths = new HashMap<>();
        if (!player.worldObj.isRemote) areaMiner = player;
        try {
            for (int xPos = x - xMin; xPos <= x + xMax; xPos++) {
                for (int yPos = y + yOffset - yMin; yPos <= y + yOffset + yMax; yPos++) {
                    for (int zPos = z - zMin; zPos <= z + zMax; zPos++) {
                        breakExtraBlock(
                                stack,
                                player.worldObj,
                                xPos,
                                yPos,
                                zPos,
                                breakRadius * ((breakDepth / 2) + 1),
                                player,
                                refStrength,
                                strengths,
                                Math.abs(x - xPos) <= 1 && Math.abs(y - yPos) <= 1 && Math.abs(z - zPos) <= 1,
                                blockMap);
                    }
                }
            }
        } finally {
            if (!player.worldObj.isRemote) areaMiner = null;
        }
        List<EntityItem> items = player.worldObj.getEntitiesWithinAABB(
                EntityItem.class,
                AxisAlignedBB.getBoundingBox(
                        x - xMin,
                        y + yOffset - yMin,
                        z - zMin,
                        x + xMax + 1,
                        y + yOffset + yMax + 1,
                        z + zMax + 1));
        for (EntityItem item : items) {
            if (!player.worldObj.isRemote) {
                // Drops that skipped storeDrops, such as spilled inventories.
                if (!item.isDead && item.age == 0 && player.inventory.addItemStackToInventory(item.getEntityItem())) {
                    item.setDead();
                    continue;
                }
                item.setLocationAndAngles(player.posX, player.posY, player.posZ, 0, 0);
                ((EntityPlayerMP) player).playerNetServerHandler.sendPacket(new S18PacketEntityTeleport(item));
                item.delayBeforeCanPickup = 0;
                if (ConfigHandler.rapidlyDespawnMinedItems) item.lifespan = 100;
            }
        }

        return true;
    }

    /**
     * Stores area mining drops in the inventory without spawning an item entity for each of them. Whatever does not fit
     * stays in the event and drops normally.
     */
    public static void storeDrops(BlockEvent.HarvestDropsEvent event) {
        if (event.world.isRemote || areaMiner == null
                || event.harvester != areaMiner
                || event.dropChance < 1F
                || !event.world.getGameRules().getGameRuleBooleanValue("doTileDrops"))
            return;
        event.drops.removeIf(areaMiner.inventory::addItemStackToInventory);
    }

    protected void breakExtraBlock(ItemStack stack, World world, int x, int y, int z, int totalSize,
            EntityPlayer player, float refStrength, Map<Integer, Float> strengths, boolean breakSound,
            Map<Block, Integer> blockMap) {
        Block block = world.getBlock(x, y, z);
        if (block.isAir(world, x, y, z)) return;

        if (block.getMaterial() instanceof MaterialLiquid
                || (block.getBlockHardness(world, x, y, x) == -1 && !player.capabilities.isCreativeMode))
            return;

        int meta = world.getBlockMetadata(x, y, z);

        boolean effective = false;

        for (String s : getToolClasses(stack)) {
            if (block.isToolEffective(s, meta) || func_150893_a(stack, block) > 1F) effective = true;
        }

        if (!effective) return;

        // Measured once per kind of block, as every measurement asks all other mods. A tile entity can change the
        // hardness and an empty tool is slower, so those are always measured.
        float strength = block.hasTileEntity(meta) || getEnergyStored(stack) < energyPerOperation
                ? ForgeHooks.blockStrength(block, player, world, x, y, z)
                : strengths.computeIfAbsent(
                        Block.getIdFromBlock(block) << 16 | meta,
                        key -> ForgeHooks.blockStrength(block, player, world, x, y, z));

        if (!player.canHarvestBlock(block) || !ForgeHooks.canHarvestBlock(block, player, meta)
                || refStrength / strength > 10f && !player.capabilities.isCreativeMode)
            return;

        int exp = 0;
        if (!world.isRemote) {
            BlockEvent.BreakEvent event = ForgeHooks
                    .onBlockBreakEvent(world, world.getWorldInfo().getGameType(), (EntityPlayerMP) player, x, y, z);
            if (event.isCanceled()) {
                ((EntityPlayerMP) player).playerNetServerHandler.sendPacket(new S23PacketBlockChange(x, y, z, world));
                return;
            }
            exp = event.getExpToDrop();
        }

        int scaledPower = energyPerOperation + (totalSize * (energyPerOperation / 10));

        if (player.capabilities.isCreativeMode || (blockMap.containsKey(block) && blockMap.get(block) == meta)) {

            block.onBlockHarvested(world, x, y, z, meta, player);
            if (block.removedByPlayer(world, player, x, y, z, false))
                block.onBlockDestroyedByPlayer(world, x, y, z, meta);

            if (!world.isRemote) {
                ((EntityPlayerMP) player).playerNetServerHandler.sendPacket(new S23PacketBlockChange(x, y, z, world));
            }

            if ((blockMap.containsKey(block) && blockMap.get(block) == meta)) extractEnergy(stack, scaledPower, false);
            if (breakSound) world.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(block) + (meta << 12));
            return;
        }

        extractEnergy(stack, scaledPower, false);

        if (!world.isRemote) {

            // Same order as ItemInWorldManager.tryHarvestBlock.
            block.onBlockHarvested(world, x, y, z, meta, player);
            // LittleTiles refuses removal here and expects area tools to harvest the whole block directly.
            boolean littleTiles = ModHelper.isLittleTiles(block);
            if (littleTiles || block.removedByPlayer(world, player, x, y, z, true)) {
                block.onBlockDestroyedByPlayer(world, x, y, z, meta);
                if (block.getMaterial() == Material.ice) harvestIce(world, player, block, x, y, z, meta);
                else block.harvestBlock(world, player, x, y, z, meta);
                if (littleTiles) world.setBlockToAir(x, y, z);
                player.addExhaustion(-0.025F);
                if (exp > 0) player.addExperience(exp);
            } else {
                // The client already removed the block. Successful breaks are synced by the world.
                ((EntityPlayerMP) player).playerNetServerHandler.sendPacket(new S23PacketBlockChange(x, y, z, world));
            }

        } else {
            if (breakSound) world.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(block) + (meta << 12));
            if (block.removedByPlayer(world, player, x, y, z, false)) {
                block.onBlockDestroyedByPlayer(world, x, y, z, meta);
            }

            Minecraft.getMinecraft().getNetHandler().addToSendQueue(
                    new C07PacketPlayerDigging(2, x, y, z, Minecraft.getMinecraft().objectMouseOver.sideHit));
        }
    }

    /** Harvests ice without leaving water behind, which would flood the mined area. */
    private static void harvestIce(World world, EntityPlayer player, Block block, int x, int y, int z, int meta) {
        player.addStat(StatList.mineBlockStatArray[Block.getIdFromBlock(block)], 1);
        player.addExhaustion(0.025F);
        boolean silk = EnchantmentHelper.getSilkTouchModifier(player)
                && block.canSilkHarvest(world, player, x, y, z, meta);
        int fortune = silk ? 0 : EnchantmentHelper.getFortuneModifier(player);
        ArrayList<ItemStack> drops = new ArrayList<>();
        if (silk) drops.add(new ItemStack(block, 1, meta));
        else drops = block.getDrops(world, x, y, z, meta, fortune);
        float chance = ForgeEventFactory
                .fireBlockHarvesting(drops, world, block, x, y, z, meta, fortune, 1F, silk, player);
        if (!world.getGameRules().getGameRuleBooleanValue("doTileDrops")) return;
        for (ItemStack drop : drops) {
            if (world.rand.nextFloat() <= chance)
                world.spawnEntityInWorld(new EntityItem(world, x + 0.5, y + 0.5, z + 0.5, drop));
        }
    }

    @Override
    public List<EnumUpgrade> getUpgrades(ItemStack itemstack) {
        return new ArrayList<EnumUpgrade>() {

            {
                add(EnumUpgrade.RF_CAPACITY);
                add(EnumUpgrade.DIG_SPEED);
                add(EnumUpgrade.DIG_AOE);
                add(EnumUpgrade.DIG_DEPTH);
            }
        };
    }

    @Override
    public int getMaxUpgradePoints(int upgradeIndex, ItemStack stack) {
        return getMaxUpgradePoints(upgradeIndex);
    }

    @Override
    public float getEfficiency(ItemStack stack) {
        int i = EnumUpgrade.DIG_SPEED.getUpgradePoints(stack);
        if (i == 0) return super.getEfficiency(stack);
        else return (float) i * 3F;
    }

    @Override
    public List<String> getUpgradeStats(ItemStack stack) {
        List<String> strings = new ArrayList<String>();
        int digaoe = 0;
        int depth = 0;
        int attackaoe = 0;
        for (ItemConfigField field : getFields(stack, 0)) {
            if (field.name.equals(References.DIG_AOE)) digaoe = 1 + ((Integer) field.max * 2);
            else if (field.name.equals(References.DIG_DEPTH)) depth = (Integer) field.max;
            else if (field.name.equals(References.ATTACK_AOE)) attackaoe = 1 + ((Integer) field.max * 2);
        }

        strings.add(
                InfoHelper.ITC() + StatCollector.translateToLocal("gui.de.RFCapacity.txt")
                        + ": "
                        + InfoHelper.HITC()
                        + formatNumber(getMaxEnergyStored(stack)));
        strings.add(
                InfoHelper.ITC() + StatCollector.translateToLocal("gui.de.max.txt")
                        + " "
                        + StatCollector.translateToLocal("gui.de.DigAOE.txt")
                        + ": "
                        + InfoHelper.HITC()
                        + formatNumber(digaoe)
                        + "x"
                        + formatNumber(digaoe));
        if (depth > 0) strings.add(
                InfoHelper.ITC() + StatCollector.translateToLocal("gui.de.max.txt")
                        + " "
                        + StatCollector.translateToLocal("gui.de.DigDepth.txt")
                        + ": "
                        + InfoHelper.HITC()
                        + formatNumber(depth));
        strings.add(
                InfoHelper.ITC() + StatCollector.translateToLocal("gui.de.max.txt")
                        + " "
                        + StatCollector.translateToLocal("gui.de.DigSpeed.txt")
                        + ": "
                        + InfoHelper.HITC()
                        + formatNumber(getEfficiency(stack)));
        if (attackaoe > 0) strings.add(
                InfoHelper.ITC() + StatCollector.translateToLocal("gui.de.max.txt")
                        + " "
                        + StatCollector.translateToLocal("gui.de.AttackAOE.txt")
                        + ": "
                        + InfoHelper.HITC()
                        + formatNumber(attackaoe)
                        + "x"
                        + formatNumber(attackaoe));

        return strings;
    }
}
