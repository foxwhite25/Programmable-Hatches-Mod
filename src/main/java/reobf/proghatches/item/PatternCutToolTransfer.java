package reobf.proghatches.item;

import java.util.Iterator;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Predicate;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

import appeng.items.misc.ItemEncodedPattern;
import reobf.proghatches.item.patterngen.PatternGeneratorDelivery;

/**
 * Inventory side of the pattern cut tool. Kept separate from the item so cut and paste have
 * exactly one implementation and can be exercised without a world.
 */
public final class PatternCutToolTransfer {

    private PatternCutToolTransfer() {}

    public static boolean isPattern(ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemEncodedPattern;
    }

    /** Moves every encoded pattern in the first {@code capacity} slots into {@code stored}. */
    public static int cutTo(IInventory inventory, int capacity, List<ItemStack> stored) {
        return cutTo(inventory, capacity, stored, PatternCutToolTransfer::isPattern);
    }

    static int cutTo(IInventory inventory, int capacity, List<ItemStack> stored, Predicate<ItemStack> isPattern) {
        if (inventory == null || stored == null || capacity <= 0) return 0;
        int slots = Math.min(capacity, size(inventory));
        int moved = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack current;
            try {
                current = inventory.getStackInSlot(slot);
            } catch (Throwable ignored) {
                continue;
            }
            if (!isPattern.test(current)) continue;
            ItemStack copy = current.copy();
            copy.stackSize = 1;
            try {
                inventory.setInventorySlotContents(slot, null);
            } catch (Throwable ignored) {
                continue;
            }
            stored.add(copy);
            moved++;
        }
        return moved;
    }

    /**
     * Places stored patterns into empty valid slots and removes the placed entries from
     * {@code stored}. Stops at the first pattern that cannot be placed, so leftovers keep their
     * order and can be pasted into another container later.
     */
    public static int pasteFrom(IInventory inventory, int capacity, List<ItemStack> stored) {
        return pasteFrom(inventory, () -> capacity, stored);
    }

    /**
     * Re-reads the capacity for every inserted pattern. PH's super pattern hatch grows its
     * pattern inventory when a page fills, so a cached capacity would stop one page early.
     */
    static int pasteFrom(IInventory inventory, IntSupplier capacity, List<ItemStack> stored) {
        if (inventory == null || stored == null || stored.isEmpty()) return 0;
        int placed = 0;
        Iterator<ItemStack> iterator = stored.iterator();
        while (iterator.hasNext()) {
            int slots = capacity.getAsInt();
            if (slots <= 0) break;
            ItemStack pattern = iterator.next();
            int slot = PatternGeneratorDelivery.findSlot(inventory, pattern, slots);
            if (slot < 0) break;
            if (!PatternGeneratorDelivery.insertAt(inventory, slot, pattern)) break;
            iterator.remove();
            placed++;
        }
        return placed;
    }

    private static int size(IInventory inventory) {
        try {
            return inventory.getSizeInventory();
        } catch (Throwable ignored) {
            return 0;
        }
    }
}
