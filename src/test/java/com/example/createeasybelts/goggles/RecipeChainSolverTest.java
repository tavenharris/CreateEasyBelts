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
}
