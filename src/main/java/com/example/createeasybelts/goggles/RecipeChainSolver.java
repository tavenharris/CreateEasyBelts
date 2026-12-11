package com.example.createeasybelts.goggles;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Solves a target item production rate (items/min) into a tree of Create machines,
 * machine counts at a chosen RPM, Stress Units (SU), belt speed requirements, and raw inputs.
 */
public final class RecipeChainSolver {

    private static final int MAX_DEPTH = 8;

    private RecipeChainSolver() {
    }

    public enum MachineKind {
        MILLSTONE("Millstone", AllBlocks.MILLSTONE::get),
        CRUSHING_WHEEL("Crushing Wheels", AllBlocks.CRUSHING_WHEEL::get),
        PRESS("Mechanical Press", AllBlocks.MECHANICAL_PRESS::get),
        MIXER("Mechanical Mixer", AllBlocks.MECHANICAL_MIXER::get),
        SAW("Mechanical Saw", AllBlocks.MECHANICAL_SAW::get),
        FAN("Encased Fan", AllBlocks.ENCASED_FAN::get),
        DEPLOYER("Deployer", AllBlocks.DEPLOYER::get),
        SPOUT("Spout", AllBlocks.SPOUT::get),
        DRILL("Mechanical Drill", AllBlocks.MECHANICAL_DRILL::get),
        CRAFTER("Mechanical Crafter", AllBlocks.MECHANICAL_CRAFTER::get),
        CRAFTING("Crafting", () -> Blocks.CRAFTING_TABLE);

        public final String displayName;
        private final Supplier<Block> iconBlock;

        MachineKind(String displayName, Supplier<Block> iconBlock) {
            this.displayName = displayName;
            this.iconBlock = iconBlock;
        }

        public Block getIconBlock() {
            return iconBlock.get();
        }

        public double opsPerMinute(float rpm, int durationTicks) {
            return switch (this) {
                case MILLSTONE -> ThroughputCalculator.cycleRatePerMinute(rpm, Math.max(20, durationTicks));
                case CRUSHING_WHEEL -> ThroughputCalculator.crushingOpsPerMinute(rpm, Math.max(20, durationTicks));
                case PRESS -> ThroughputCalculator.pressOpsPerMinute(rpm);
                case MIXER -> ThroughputCalculator.cycleRatePerMinute(rpm, Math.max(20, durationTicks));
                case SAW -> ThroughputCalculator.cycleRatePerMinute(rpm, Math.max(20, durationTicks));
                case FAN -> Math.abs(rpm) > 0.001f ? 8.0 : 0.0;
                case DEPLOYER, CRAFTER -> ThroughputCalculator.cycleRatePerMinute(rpm, 50);
                case DRILL -> ResourceNodeCompat.calculateDrillCyclesPerMinute(rpm, ResourceNodeCompat.getHardness());
                case SPOUT -> 20.0;
                case CRAFTING -> 60.0;
            };
        }

        public double stressImpactPerMachine(float rpm) {
            if (this == CRAFTING || this == SPOUT) {
                return 0.0;
            }
            try {
                double impact = BlockStressValues.getImpact(iconBlock.get());
                return impact * Math.abs(rpm);
            } catch (IllegalStateException | NullPointerException e) {
                return 0.0;
            }
        }
    }

    public record IngredientCost(Item item, int count) {
    }

    public record RecipeOption(
            MachineKind machine,
            Item outputItem,
            double outputCount,
            int durationTicks,
            List<IngredientCost> inputs,
            Optional<String> sourceLabel
    ) {
        public RecipeOption(
                MachineKind machine,
                Item outputItem,
                double outputCount,
                int durationTicks,
                List<IngredientCost> inputs
        ) {
            this(machine, outputItem, outputCount, durationTicks, inputs, Optional.empty());
        }
    }

    public record ProductionStep(
            Item outputItem,
            double targetPerMin,
            MachineKind machine,
            int recipeIndex,
            int alternativeCount,
            double exactMachines,
            int machineCount,
            double stressUnits,
            double minBeltRpm,
            int depth,
            Optional<String> sourceLabel
    ) {
    }

    public record PlanResult(
            List<ProductionStep> steps,
            Map<Item, Double> rawInputsPerMin,
            double totalStressUnits,
            int totalMachines
    ) {
    }

    @FunctionalInterface
    public interface RecipeLookup {
        List<RecipeOption> findRecipes(Item outputItem);
    }

    public static PlanResult solve(
            Item targetItem,
            double targetPerMin,
            float rpm,
            Map<Item, Integer> recipeOverrides,
            RecipeLookup lookup
    ) {
        List<ProductionStep> steps = new ArrayList<>();
        Map<Item, Double> rawInputs = new LinkedHashMap<>();
        Set<Item> visiting = new HashSet<>();

        solveRecursive(targetItem, targetPerMin, rpm, 0, visiting, recipeOverrides, lookup, steps, rawInputs);

        double totalSu = 0.0;
        int totalMachines = 0;
        for (ProductionStep step : steps) {
            totalSu += step.stressUnits();
            totalMachines += step.machineCount();
        }
        return new PlanResult(List.copyOf(steps), Map.copyOf(rawInputs), totalSu, totalMachines);
    }

    private static void solveRecursive(
            Item item,
            double ratePerMin,
            float rpm,
            int depth,
            Set<Item> visiting,
            Map<Item, Integer> recipeOverrides,
            RecipeLookup lookup,
            List<ProductionStep> steps,
            Map<Item, Double> rawInputs
    ) {
        if (ratePerMin <= 0.0001 || depth > MAX_DEPTH || visiting.contains(item)) {
            rawInputs.merge(item, ratePerMin, Double::sum);
            return;
        }

        List<RecipeOption> options = lookup.findRecipes(item);
        if (options.isEmpty()) {
            rawInputs.merge(item, ratePerMin, Double::sum);
            return;
        }

        int chosenIndex = Math.floorMod(recipeOverrides.getOrDefault(item, 0), options.size());
        RecipeOption option = options.get(chosenIndex);

        double opsNeededPerMin = ratePerMin / Math.max(0.01, option.outputCount());
        double opsPerMachine = option.machine().opsPerMinute(rpm, option.durationTicks());
        double exactMachines = opsPerMachine > 0.0001 ? opsNeededPerMin / opsPerMachine : 0.0;
        int machineCount = opsPerMachine > 0.0001 ? Math.max(1, (int) Math.ceil(exactMachines - 1e-6)) : 0;
        double su = option.machine().stressImpactPerMachine(rpm) * machineCount;
        double minBeltRpm = Math.max(1.0, ratePerMin / 2.5);

        steps.add(new ProductionStep(
                item,
                ratePerMin,
                option.machine(),
                chosenIndex,
                options.size(),
                exactMachines,
                machineCount,
                su,
                minBeltRpm,
                depth,
                option.sourceLabel()
        ));

        visiting.add(item);
        for (IngredientCost input : option.inputs()) {
            double inputRate = opsNeededPerMin * input.count();
            solveRecursive(input.item(), inputRate, rpm, depth + 1, visiting, recipeOverrides, lookup, steps, rawInputs);
        }
        visiting.remove(item);
    }

    /**
     * Builds an indexed recipe lookup from Minecraft/Create's {@link RecipeManager}.
     */
    public static Map<Item, List<RecipeOption>> indexRecipes(RecipeManager recipeManager, RegistryAccess registryAccess) {
        Map<Item, List<RecipeOption>> index = new HashMap<>();

        for (RecipeHolder<?> holder : recipeManager.getRecipes()) {
            Recipe<?> recipe = holder.value();
            ItemStack result = recipe.getResultItem(registryAccess);
            if (result.isEmpty() || result.getItem() == Items.AIR) {
                continue;
            }

            MachineKind machine = classifyRecipe(recipe);
            if (machine == null) {
                continue;
            }

            int duration = recipe instanceof ProcessingRecipe<?, ?> proc ? proc.getProcessingDuration() : 50;
            double outCount = result.getCount();
            if (recipe instanceof ProcessingRecipe<?, ?> proc && !proc.getRollableResults().isEmpty()) {
                ProcessingOutput firstOut = proc.getRollableResults().get(0);
                outCount = firstOut.getStack().getCount() * firstOut.getChance();
            }

            List<IngredientCost> inputs = collapseIngredients(recipe.getIngredients());
            if (inputs.isEmpty()) {
                continue;
            }

            index.computeIfAbsent(result.getItem(), k -> new ArrayList<>())
                    .add(new RecipeOption(machine, result.getItem(), outCount, duration, inputs));
        }

        ResourceNodeCompat.appendNodeRecipes(index);

        // Prioritize Create processing machines over generic crafting
        for (List<RecipeOption> list : index.values()) {
            list.sort((a, b) -> Integer.compare(machinePriority(a.machine()), machinePriority(b.machine())));
        }

        return index;
    }

    private static int machinePriority(MachineKind kind) {
        return switch (kind) {
            case MILLSTONE, PRESS, MIXER, SAW, CRUSHING_WHEEL, FAN, DEPLOYER, SPOUT, DRILL -> 0;
            case CRAFTER -> 1;
            case CRAFTING -> 2;
        };
    }

    private static MachineKind classifyRecipe(Recipe<?> recipe) {
        RecipeType<?> type = recipe.getType();
        if (type == AllRecipeTypes.MILLING.getType()) {
            return MachineKind.MILLSTONE;
        }
        if (type == AllRecipeTypes.CRUSHING.getType()) {
            return MachineKind.CRUSHING_WHEEL;
        }
        if (type == AllRecipeTypes.PRESSING.getType() || type == AllRecipeTypes.COMPACTING.getType()) {
            return MachineKind.PRESS;
        }
        if (type == AllRecipeTypes.MIXING.getType()) {
            return MachineKind.MIXER;
        }
        if (type == AllRecipeTypes.CUTTING.getType()) {
            return MachineKind.SAW;
        }
        if (type == AllRecipeTypes.SPLASHING.getType() || type == AllRecipeTypes.HAUNTING.getType()
                || type == RecipeType.SMOKING || type == RecipeType.BLASTING) {
            return MachineKind.FAN;
        }
        if (type == AllRecipeTypes.DEPLOYING.getType()) {
            return MachineKind.DEPLOYER;
        }
        if (type == AllRecipeTypes.FILLING.getType()) {
            return MachineKind.SPOUT;
        }
        if (type == AllRecipeTypes.MECHANICAL_CRAFTING.getType()) {
            return MachineKind.CRAFTER;
        }
        if (type == RecipeType.CRAFTING) {
            return MachineKind.CRAFTING;
        }
        return null;
    }

    private static List<IngredientCost> collapseIngredients(List<Ingredient> ingredients) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (Ingredient ing : ingredients) {
            ItemStack[] stacks = ing.getItems();
            if (stacks.length == 0) {
                continue;
            }
            Item representative = stacks[0].getItem();
            if (representative != Items.AIR) {
                counts.merge(representative, 1, Integer::sum);
            }
        }
        List<IngredientCost> list = new ArrayList<>(counts.size());
        for (Map.Entry<Item, Integer> entry : counts.entrySet()) {
            list.add(new IngredientCost(entry.getKey(), entry.getValue()));
        }
        return list;
    }
}
