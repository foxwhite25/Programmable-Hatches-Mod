package reobf.proghatches.item.patterngen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import cpw.mods.fml.common.Loader;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.common.items.ItemIntegratedCircuit;

/**
 * Additive GT-Never-Reset pattern metadata. The AE input/output lists are untouched; when
 * {@code gtneverreset} is loaded the encoder appends its recipe-map, virtual circuit and
 * reusable-mold tags for gtnr's pattern buffers.
 */
final class PatternGeneratorGtnr {

    private static final String MOD_ID = "gtneverreset";
    private static final String MOLD_MANAGER = "com.xyp.gtneverreset.common.me.MoldDataManager";
    private static final String KEY_RECIPE_MAP = "gtnrPatternRecipeMap";
    private static final String KEY_CIRCUIT = "gtnrPatternCircuit";
    private static final String KEY_MOLDS = "gtnrPatternMolds";
    private static final int MAX_CIRCUIT = 24;

    private static ItemStack[] moldCatalog;

    private PatternGeneratorGtnr() {}

    static void appendMetadata(NBTTagCompound tag, PatternRecipeEntry entry) {
        if (tag == null || entry == null || entry.recipe == null) return;
        if (!Loader.isModLoaded(MOD_ID)) return;

        String mapId = normalizeMapId(entry.mapId);
        if (mapId != null) tag.setString(KEY_RECIPE_MAP, mapId);

        int circuit = circuit(entry.recipe);
        if (circuit >= 0) tag.setInteger(KEY_CIRCUIT, circuit);

        NBTTagList molds = moldTags(entry.recipe);
        if (molds != null && molds.tagCount() > 0) tag.setTag(KEY_MOLDS, molds);
    }

    private static String normalizeMapId(String mapId) {
        if (mapId == null || mapId.isEmpty()) return null;
        String normalized = mapId;
        if (RecipeMaps.cutterFakeRecipes != null && RecipeMaps.cutterRecipes != null
            && RecipeMaps.cutterFakeRecipes.unlocalizedName.equals(mapId)) {
            normalized = RecipeMaps.cutterRecipes.unlocalizedName;
        }
        return RecipeMap.ALL_RECIPE_MAPS.containsKey(normalized) ? normalized : null;
    }

    private static int circuit(GTRecipe recipe) {
        int found = -1;
        if (recipe.mInputs != null) {
            for (ItemStack stack : recipe.mInputs) {
                int config = circuitConfig(stack);
                if (config == -2) return -1;
                if (config >= 0) {
                    if (found >= 0 && found != config) return -1;
                    found = config;
                }
            }
        }
        for (ItemStack stack : PatternGeneratorRecipes.specialItems(recipe.mSpecialItems)) {
            int config = circuitConfig(stack);
            if (config == -2) return -1;
            if (config >= 0) {
                if (found >= 0 && found != config) return -1;
                found = config;
            }
        }
        return found;
    }

    /** Returns -1 for a non-circuit stack, -2 for an invalid circuit, otherwise its config. */
    private static int circuitConfig(ItemStack stack) {
        if (stack == null || stack.getItem() == null || !(stack.getItem() instanceof ItemIntegratedCircuit)) {
            return -1;
        }
        int damage = stack.getItemDamage();
        return damage >= 0 && damage <= MAX_CIRCUIT ? damage : -2;
    }

    private static NBTTagList moldTags(GTRecipe recipe) {
        List<ItemStack> molds = new ArrayList<>();
        if (recipe.mInputs != null) {
            for (ItemStack stack : recipe.mInputs) {
                if (stack != null && stack.stackSize <= 0) addMold(molds, stack);
            }
        }
        for (ItemStack stack : PatternGeneratorRecipes.specialItems(recipe.mSpecialItems)) {
            addMold(molds, stack);
        }
        if (molds.isEmpty()) return null;

        NBTTagList list = new NBTTagList();
        for (ItemStack mold : molds) {
            ItemStack copy = mold.copy();
            copy.stackSize = 0;
            list.appendTag(copy.writeToNBT(new NBTTagCompound()));
        }
        return list;
    }

    private static void addMold(List<ItemStack> molds, ItemStack stack) {
        if (stack == null || stack.getItem() == null || stack.getItem() instanceof ItemIntegratedCircuit) {
            return;
        }
        if (!isSupportedMold(stack)) return;
        for (ItemStack existing : molds) {
            if (GTUtility.areStacksEqual(existing, stack, false)) return;
        }
        molds.add(stack.copy());
    }

    private static boolean isSupportedMold(ItemStack stack) {
        ItemStack[] catalog = moldCatalog();
        if (catalog.length == 0) return false;
        for (ItemStack candidate : catalog) {
            if (candidate != null && GTUtility.areStacksEqual(candidate, stack, false)) return true;
        }
        return false;
    }

    private static ItemStack[] moldCatalog() {
        if (moldCatalog != null) return moldCatalog;
        ItemStack[] loaded = new ItemStack[0];
        try {
            Class<?> manager = Class.forName(MOLD_MANAGER);
            Object value = manager.getMethod("getMolds")
                .invoke(null);
            if (value instanceof ItemStack[] stacks) loaded = stacks;
        } catch (Throwable ignored) {}
        moldCatalog = loaded;
        return loaded;
    }
}
