package reobf.proghatches.item;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;

import appeng.me.cache.CraftingGridCache;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import reobf.proghatches.item.patterngen.PatternGeneratorDelivery;
import reobf.proghatches.item.patterngen.PatternGeneratorTarget;
import reobf.proghatches.lang.LangManager;

/**
 * Moves encoded patterns between pattern containers.
 * <p>
 * Sneak + right-click cuts every pattern out of the clicked container and appends it to this
 * tool, regardless of how many patterns the tool already holds. A plain right-click pastes as
 * many stored patterns as the clicked container can accept; leftovers stay in the tool, so a
 * second container can be filled afterwards. {@link PatternGeneratorTarget} resolves the click,
 * which covers PH pattern hatches, GT crafting input buffers, AE2 interfaces and plain
 * inventories.
 */
public class ItemPatternCutTool extends Item {

    private static final String LANG = "proghatches.pattern_cut_tool.";

    public ItemPatternCutTool() {
        setMaxStackSize(1);
    }

    /**
     * onItemUseFirst rather than onItemUse: a pattern container normally opens its GUI on a plain
     * right click, and that decision happens before onItemUse would run. Returning true here on
     * the server is what keeps the clicked GUI closed without swallowing the click on the client.
     */
    @Override
    public boolean onItemUseFirst(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ) {
        if (world.isRemote || player == null) return false;
        PatternGeneratorTarget target = PatternGeneratorTarget.resolve(world, x, y, z, hitX, hitY, hitZ);
        if (target == null || target.inventory == null) return false;
        if (!target.mayEdit(player)) {
            say(player, EnumChatFormatting.RED, "chat.denied");
            return true;
        }
        return player.isSneaking() ? cut(player, stack, target) : paste(player, stack, target);
    }

    private static boolean cut(EntityPlayer player, ItemStack tool, PatternGeneratorTarget target) {
        int capacity = target.patternCapacity();
        if (capacity <= 0) return false;
        List<ItemStack> stored = PatternCutToolStorage.load(tool);
        int moved;
        CraftingGridCache.pauseRebuilds();
        try {
            moved = PatternCutToolTransfer.cutTo(target.inventory, capacity, stored);
        } finally {
            CraftingGridCache.unpauseRebuilds();
        }
        if (moved == 0) {
            say(player, EnumChatFormatting.GOLD, "chat.cut.none");
            return true;
        }
        PatternCutToolStorage.save(tool, stored);
        markTargetDirty(target);
        syncHeldItem(player);
        say(player, EnumChatFormatting.GREEN, "chat.cut", moved, stored.size());
        return true;
    }

    private static boolean paste(EntityPlayer player, ItemStack tool, PatternGeneratorTarget target) {
        List<ItemStack> stored = PatternCutToolStorage.load(tool);
        if (stored.isEmpty()) return false;
        int capacity = target.patternCapacity();
        if (capacity <= 0) return false;
        int placed;
        CraftingGridCache.pauseRebuilds();
        try {
            placed = PatternCutToolTransfer.pasteFrom(target.inventory, target::patternCapacity, stored);
        } finally {
            CraftingGridCache.unpauseRebuilds();
        }
        if (placed == 0) return false; // full or no valid slot: let the container open normally
        PatternCutToolStorage.save(tool, stored);
        markTargetDirty(target);
        syncHeldItem(player);
        say(player, EnumChatFormatting.GREEN, "chat.paste", placed, stored.size());
        return true;
    }

    private static void markTargetDirty(PatternGeneratorTarget target) {
        PatternGeneratorDelivery.markTargetDirty(target.tile, target.inventory);
    }

    /** Item NBT changes are not sent by the container update on their own. */
    private static void syncHeldItem(EntityPlayer player) {
        try {
            player.inventory.markDirty();
            if (player instanceof EntityPlayerMP serverPlayer && serverPlayer.inventoryContainer != null) {
                serverPlayer.inventoryContainer.detectAndSendChanges();
            }
        } catch (Throwable ignored) {}
    }

    private static void say(EntityPlayer player, EnumChatFormatting color, String key, Object... args) {
        IChatComponent component = new ChatComponentTranslation(LANG + key, args);
        component.getChatStyle()
            .setColor(color);
        player.addChatMessage(component);
    }

    @SideOnly(Side.CLIENT)
    @Override
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add(
            LangManager.translateToLocalFormatted(
                "item.pattern_cut_tool.name.tooltip.0",
                PatternCutToolStorage.count(stack)));
        lines.add(LangManager.translateToLocal("item.pattern_cut_tool.name.tooltip.1"));
        lines.add(LangManager.translateToLocal("item.pattern_cut_tool.name.tooltip.2"));
        super.addInformation(stack, player, lines, advanced);
    }
}
