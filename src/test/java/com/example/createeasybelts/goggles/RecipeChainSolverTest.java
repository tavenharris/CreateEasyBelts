package com.example.createeasybelts.goggles;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RecipeChainSolverTest {

    @Test
    void solvesMultiStepChainAndRawInputs() {
        // Mock: Bread <- Fan(1 Dough) <- Mixer(1 Flour) <- Millstone(1 Wheat)
        Item dough = Items.SLIME_BALL;
        Item flour = Items.SUGAR;

        RecipeChainSolver.RecipeLookup lookup = item -> {
            if (item == Items.BREAD) {
                return List.of(new RecipeChainSolver.RecipeOption(
                        RecipeChainSolver.MachineKind.FAN, Items.BREAD, 1.0, 150,
                        List.of(new RecipeChainSolver.IngredientCost(dough, 1))
                ));
            }
            if (item == dough) {
                return List.of(new RecipeChainSolver.RecipeOption(
                        RecipeChainSolver.MachineKind.MIXER, dough, 1.0, 100,
                        List.of(new RecipeChainSolver.IngredientCost(flour, 1))
                ));
            }
            if (item == flour) {
                return List.of(new RecipeChainSolver.RecipeOption(
                        RecipeChainSolver.MachineKind.MILLSTONE, flour, 1.0, 150,
                        List.of(new RecipeChainSolver.IngredientCost(Items.WHEAT, 1))
                ));
            }
            return List.of();
        };

        RecipeChainSolver.PlanResult result = RecipeChainSolver.solve(
                Items.BREAD, 30.0, 64.0f, Map.of(), lookup
        );

        assertEquals(3, result.steps().size());
        // Fan at 8.0 ops/min -> ceil(30 / 8) = 4 Fans
        assertEquals(4, result.steps().get(0).machineCount());
        assertEquals(30.0, result.rawInputsPerMin().get(Items.WHEAT), 0.001);
        assertTrue(result.totalMachines() >= 4);
    }

    @Test
    void preventsInfiniteCycles() {
        RecipeChainSolver.RecipeLookup cyclic = item -> List.of(
                new RecipeChainSolver.RecipeOption(
                        RecipeChainSolver.MachineKind.CRAFTING, item, 1.0, 50,
                        List.of(new RecipeChainSolver.IngredientCost(Items.IRON_INGOT, 1))
                )
        );

        RecipeChainSolver.PlanResult result = RecipeChainSolver.solve(
                Items.IRON_INGOT, 10.0, 64.0f, Map.of(), cyclic
        );

        assertEquals(1, result.steps().size());
        assertEquals(10.0, result.rawInputsPerMin().get(Items.IRON_INGOT), 0.001);
    }

    @Test
    void drillRateMatchesCreateResourceNodeFormula() {
        assertEquals(0.0, ResourceNodeCompat.calculateDrillCyclesPerMinute(0.0f, 24.0f), 0.001);
        // At 64 RPM, hardness 24.0: breakSpeed = 0.64, progressPerStep = 1 -> 10 steps,
        // ticksPerStep = (int)(24.0 / 0.64) + 1 = 38 -> ticksPerCycle = 380 -> 1200 / 380 = 3.15789
        assertEquals(1200.0 / 380.0, ResourceNodeCompat.calculateDrillCyclesPerMinute(64.0f, 24.0f), 0.001);
        // Higher RPM produces faster cycles
        assertTrue(ResourceNodeCompat.calculateDrillCyclesPerMinute(256.0f, 24.0f)
                > ResourceNodeCompat.calculateDrillCyclesPerMinute(64.0f, 24.0f));
    }

    @Test
    void solvesIronSheetFromResourceNodeDrill() {
        Item ironNode = Items.BEDROCK;
        Item ironSheet = Items.HEAVY_WEIGHTED_PRESSURE_PLATE;

        RecipeChainSolver.RecipeLookup lookup = item -> {
            if (item == ironSheet) {
                return List.of(new RecipeChainSolver.RecipeOption(
                        RecipeChainSolver.MachineKind.PRESS, ironSheet, 1.0, 0,
                        List.of(new RecipeChainSolver.IngredientCost(Items.IRON_INGOT, 1))
                ));
            }
            if (item == Items.IRON_INGOT) {
                return List.of(new RecipeChainSolver.RecipeOption(
                        RecipeChainSolver.MachineKind.FAN, Items.IRON_INGOT, 1.0, 150,
                        List.of(new RecipeChainSolver.IngredientCost(Items.RAW_IRON, 1))
                ));
            }
            if (item == Items.RAW_IRON) {
                return List.of(new RecipeChainSolver.RecipeOption(
                        RecipeChainSolver.MachineKind.DRILL, Items.RAW_IRON, 1.0, 0,
                        List.of(new RecipeChainSolver.IngredientCost(ironNode, 1))
                ));
            }
            return List.of();
        };

        RecipeChainSolver.PlanResult result = RecipeChainSolver.solve(
                ironSheet, 30.0, 64.0f, Map.of(), lookup
        );

        assertEquals(3, result.steps().size());
        assertEquals(RecipeChainSolver.MachineKind.DRILL, result.steps().get(2).machine());
        assertTrue(result.steps().get(2).machineCount() >= 1);
        assertEquals(30.0, result.rawInputsPerMin().get(ironNode), 0.001);
    }
}
