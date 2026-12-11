package com.example.createeasybelts.compat;

import com.example.createeasybelts.CreateEasyBelts;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * JEI plugin providing hover-to-plan integration and click-to-view recipes
 * for the Production Rate Planner.
 */
@JeiPlugin
public class EasyBeltsJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID = CreateEasyBelts.asResource("jei_plugin");
    private static volatile IJeiRuntime jeiRuntime;

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        jeiRuntime = runtime;
    }

    @Override
    public void onRuntimeUnavailable() {
        jeiRuntime = null;
    }

    public static ItemStack getHoveredItem() {
        IJeiRuntime runtime = jeiRuntime;
        if (runtime == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = runtime.getIngredientListOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
        if (stack != null && !stack.isEmpty()) {
            return stack;
        }
        stack = runtime.getBookmarkOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
        return stack != null ? stack : ItemStack.EMPTY;
    }

    public static boolean showRecipesFor(Item item) {
        IJeiRuntime runtime = jeiRuntime;
        if (runtime == null) {
            return false;
        }
        var focus = runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(item));
        runtime.getRecipesGui().show(focus);
        return true;
    }
}
