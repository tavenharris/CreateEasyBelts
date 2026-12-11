package com.example.createeasybelts.goggles;

import com.simibubi.create.AllItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Optional integration with {@code createresourcenode} so the Production Rate Planner
 * can solve resource chains all the way down to Mechanical Drills on infinite Resource Nodes.
 */
public final class ResourceNodeCompat {

    public static final String MOD_ID = "createresourcenode";
    private static final float DEFAULT_HARDNESS = 24.0f;
    private static final int DEFAULT_DROP_COUNT = 1;

    private record NodeDef(String nodeId, Item dropItem, int dropMultiplier) {
    }

    private ResourceNodeCompat() {
    }

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    public static float getHardness() {
        try {
            Class<?> cfg = Class.forName("com.createresourcenode.config.ModConfig");
            Method m = cfg.getMethod("getHardness");
            return ((Number) m.invoke(null)).floatValue();
        } catch (Throwable ignored) {
            return DEFAULT_HARDNESS;
        }
    }

    public static int getDropCount() {
        try {
            Class<?> cfg = Class.forName("com.createresourcenode.config.ModConfig");
            Method m = cfg.getMethod("getDropCount");
            return ((Number) m.invoke(null)).intValue();
        } catch (Throwable ignored) {
            return DEFAULT_DROP_COUNT;
        }
    }

    /**
     * Computes drill mine cycles/minute matching CreateResourceNode's
     * {@code NodeRateHelper.calculateItemsPerMinute} break-speed formula.
     */
    public static double calculateDrillCyclesPerMinute(float rpm, float hardness) {
        float absRpm = Math.abs(rpm);
        if (absRpm <= 0.001f || hardness <= 0.0f) {
            return 0.0;
        }

        float breakSpeed = absRpm / 100.0f;
        int progressPerStep = Math.max(1, Math.min(10, (int) (breakSpeed / hardness)));
        int stepsPerCycle = (int) Math.ceil(10.0 / progressPerStep);
        int ticksPerStep = Math.max(1, (int) (hardness / breakSpeed) + 1);
        int ticksPerCycle = stepsPerCycle * ticksPerStep;

        return 1200.0 / ticksPerCycle;
    }

    public static void appendNodeRecipes(Map<Item, List<RecipeChainSolver.RecipeOption>> index) {
        if (!isLoaded()) {
            return;
        }

        int dropCount = getDropCount();
        List<NodeDef> defs = List.of(
                new NodeDef("iron_node", Items.RAW_IRON, 1),
                new NodeDef("copper_node", Items.RAW_COPPER, 1),
                new NodeDef("zinc_node", AllItems.RAW_ZINC.asItem(), 1),
                new NodeDef("gold_node", Items.RAW_GOLD, 1),
                new NodeDef("coal_node", Items.COAL, 1),
                new NodeDef("redstone_node", Items.REDSTONE, 4),
                new NodeDef("lapis_node", Items.LAPIS_LAZULI, 1),
                new NodeDef("emerald_node", Items.EMERALD, 1),
                new NodeDef("quartz_node", Items.QUARTZ, 2)
        );

        for (NodeDef def : defs) {
            ResourceLocation nodeLoc = ResourceLocation.fromNamespaceAndPath(MOD_ID, def.nodeId());
            if (!BuiltInRegistries.ITEM.containsKey(nodeLoc)) {
                continue;
            }
            Item nodeItem = BuiltInRegistries.ITEM.get(nodeLoc);
            if (nodeItem == Items.AIR) {
                continue;
            }

            double outputPerCycle = dropCount * def.dropMultiplier();
            String nodeLabel = "from " + nodeItem.getDescription().getString();
            RecipeChainSolver.RecipeOption option = new RecipeChainSolver.RecipeOption(
                    RecipeChainSolver.MachineKind.DRILL,
                    def.dropItem(),
                    outputPerCycle,
                    0,
                    List.of(new RecipeChainSolver.IngredientCost(nodeItem, 1)),
                    Optional.of(nodeLabel)
            );
            index.computeIfAbsent(def.dropItem(), k -> new ArrayList<>()).add(option);
        }
    }
}
