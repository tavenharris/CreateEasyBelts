package com.example.createeasybelts.client;

import com.example.createeasybelts.compat.JeiCompat;
import com.example.createeasybelts.goggles.RecipeChainSolver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Interactive Target Rate Planner GUI ("I want X items/min -> how many machines, RPM, SU, and raw inputs?").
 */
public class ProductionPlannerScreen extends Screen {

    private static final int[] RPM_PRESETS = {16, 32, 64, 128, 256};
    private static final int[] RATE_PRESETS = {15, 30, 60, 120};

    private Map<Item, List<RecipeChainSolver.RecipeOption>> recipeIndex = Map.of();
    private List<Item> allCraftableItems = List.of();
    private List<Item> filteredItems = List.of();

    private Item selectedItem = Items.BREAD;
    private double targetRate = 30.0;
    private int selectedRpm = 64;
    private final Map<Item, Integer> recipeOverrides = new HashMap<>();

    private RecipeChainSolver.PlanResult currentPlan;

    private EditBox searchBox;
    private EditBox rateBox;
    private int itemScroll = 0;
    private int stepScroll = 0;

    private final List<CycleButtonArea> cycleButtons = new ArrayList<>();
    private final List<StepRowArea> stepRows = new ArrayList<>();

    private record CycleButtonArea(int x, int y, int w, int h, Item item) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private record StepRowArea(int x, int y, int w, int h, Item item) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    public ProductionPlannerScreen() {
        super(Component.literal("Production Rate Planner"));
    }

    public ProductionPlannerScreen(Item initialItem) {
        this();
        if (initialItem != null && initialItem != Items.AIR) {
            this.selectedItem = initialItem;
        }
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && recipeIndex.isEmpty()) {
            recipeIndex = RecipeChainSolver.indexRecipes(mc.level.getRecipeManager(), mc.level.registryAccess());
            allCraftableItems = recipeIndex.keySet().stream()
                    .sorted(Comparator.comparing(item -> item.getDescription().getString()))
                    .toList();
            if (!recipeIndex.containsKey(selectedItem) && !allCraftableItems.isEmpty()) {
                selectedItem = allCraftableItems.get(0);
            }
        }

        int panelW = Math.min(440, width - 24);
        int panelH = Math.min(260, height - 24);
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;

        searchBox = new EditBox(font, left + 8, top + 24, 130, 16, Component.literal("Search"));
        searchBox.setHint(Component.literal("Search item..."));
        searchBox.setResponder(text -> {
            itemScroll = 0;
            updateFilter(text);
        });
        addRenderableWidget(searchBox);

        rateBox = new EditBox(font, left + 152, top + 24, 52, 16, Component.literal("Rate"));
        rateBox.setValue(String.valueOf((int) targetRate));
        rateBox.setResponder(text -> {
            try {
                double parsed = Double.parseDouble(text.trim());
                if (parsed > 0 && parsed <= 100000) {
                    targetRate = parsed;
                    recompute();
                }
            } catch (NumberFormatException ignored) {
            }
        });
        addRenderableWidget(rateBox);

        // Rate presets
        int rx = left + 208;
        for (int preset : RATE_PRESETS) {
            addRenderableWidget(Button.builder(Component.literal(String.valueOf(preset)), btn -> {
                targetRate = preset;
                rateBox.setValue(String.valueOf(preset));
                recompute();
            }).bounds(rx, top + 24, 24, 16).build());
            rx += 26;
        }

        // RPM presets
        int mx = left + 318;
        for (int rpm : RPM_PRESETS) {
            addRenderableWidget(Button.builder(Component.literal(String.valueOf(rpm)), btn -> {
                selectedRpm = rpm;
                recompute();
            }).bounds(mx, top + 24, 22, 16).build());
            mx += 23;
        }

        updateFilter(searchBox.getValue());
        recompute();
    }

    private void updateFilter(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            filteredItems = allCraftableItems;
        } else {
            filteredItems = allCraftableItems.stream()
                    .filter(item -> item.getDescription().getString().toLowerCase(Locale.ROOT).contains(q))
                    .toList();
        }
    }

    private void recompute() {
        currentPlan = RecipeChainSolver.solve(
                selectedItem,
                targetRate,
                selectedRpm,
                recipeOverrides,
                item -> recipeIndex.getOrDefault(item, List.of())
        );
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Handled explicitly once at the start of render() so super.render() doesn't blur our panel
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);

        int panelW = Math.min(440, width - 24);
        int panelH = Math.min(260, height - 24);
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;

        // Backdrop
        g.fill(left, top, left + panelW, top + panelH, 0xD814161E);
        g.renderOutline(left, top, panelW, panelH, 0xFF4B8BBE);

        g.drawString(font, "Production Rate Planner", left + 10, top + 8, 0xFFFFFFFF, true);
        g.drawString(font, "Rate / min", left + 152, top + 14, 0xFFB0B8C8, false);
        g.drawString(font, "Shaft RPM (active: " + selectedRpm + ")", left + 318, top + 14, 0xFF66D9EF, false);

        // Left item list
        int listLeft = left + 8;
        int listTop = top + 46;
        int listW = 130;
        int listH = panelH - 56;
        g.fill(listLeft, listTop, listLeft + listW, listTop + listH, 0x800B0D12);
        g.renderOutline(listLeft, listTop, listW, listH, 0xFF333948);

        int itemRowH = 20;
        int maxItemRows = listH / itemRowH;
        for (int i = 0; i < maxItemRows && itemScroll + i < filteredItems.size(); i++) {
            Item item = filteredItems.get(itemScroll + i);
            int ry = listTop + 2 + i * itemRowH;
            boolean isSel = item == selectedItem;
            boolean hovered = mouseX >= listLeft && mouseX <= listLeft + listW && mouseY >= ry && mouseY < ry + itemRowH;
            if (isSel) {
                g.fill(listLeft + 1, ry, listLeft + listW - 1, ry + itemRowH - 1, 0x604B8BBE);
            } else if (hovered) {
                g.fill(listLeft + 1, ry, listLeft + listW - 1, ry + itemRowH - 1, 0x30FFFFFF);
            }
            g.renderItem(new ItemStack(item), listLeft + 3, ry + 1);
            String name = font.plainSubstrByWidth(item.getDescription().getString(), listW - 24);
            g.drawString(font, name, listLeft + 22, ry + 6, isSel ? 0xFFFFFFFF : 0xFFD0D0D0, false);
        }

        // Right steps panel
        int rightLeft = left + 146;
        int rightTop = top + 46;
        int rightW = panelW - 154;
        int rightH = panelH - 96;
        g.fill(rightLeft, rightTop, rightLeft + rightW, rightTop + rightH, 0x800B0D12);
        g.renderOutline(rightLeft, rightTop, rightW, rightH, 0xFF333948);

        cycleButtons.clear();
        stepRows.clear();
        if (currentPlan != null) {
            int stepRowH = 24;
            int maxStepRows = rightH / stepRowH;
            List<RecipeChainSolver.ProductionStep> steps = currentPlan.steps();

            for (int i = 0; i < maxStepRows && stepScroll + i < steps.size(); i++) {
                RecipeChainSolver.ProductionStep step = steps.get(stepScroll + i);
                int ry = rightTop + 3 + i * stepRowH;
                int indent = Math.min(3, step.depth()) * 10;
                int maxTextW = rightW - 23 - indent - (step.alternativeCount() > 1 ? 34 : 8);

                g.renderItem(new ItemStack(step.outputItem()), rightLeft + 4 + indent, ry + 2);
                String itemLabel = step.outputItem().getDescription().getString();
                if (step.sourceLabel().isPresent()) {
                    itemLabel += " (" + step.sourceLabel().get() + ")";
                }
                String outText = String.format(Locale.ROOT, "%.1f/m %s", step.targetPerMin(), itemLabel);
                outText = font.plainSubstrByWidth(outText, maxTextW);
                g.drawString(font, outText, rightLeft + 23 + indent, ry + 2,
                        step.sourceLabel().isPresent() ? 0xFFFFD866 : 0xFFFFFFFF, false);

                String machineText = String.format(Locale.ROOT, "%dx %s (%.0f SU, belt >=%.0f RPM)",
                        step.machineCount(), step.machine().displayName, step.stressUnits(), step.minBeltRpm());
                machineText = font.plainSubstrByWidth(machineText, maxTextW);
                g.drawString(font, machineText, rightLeft + 23 + indent, ry + 12, 0xFF66D9EF, false);

                stepRows.add(new StepRowArea(rightLeft, ry, rightW - (step.alternativeCount() > 1 ? 32 : 4), stepRowH, step.outputItem()));

                if (step.alternativeCount() > 1) {
                    int bx = rightLeft + rightW - 28;
                    int by = ry + 3;
                    g.fill(bx, by, bx + 24, by + 14, 0xFF2B3242);
                    g.renderOutline(bx, by, 24, 14, 0xFF66D9EF);
                    String altLabel = (step.recipeIndex() + 1) + "/" + step.alternativeCount();
                    g.drawCenteredString(font, altLabel, bx + 12, by + 3, 0xFFFFFFFF);
                    cycleButtons.add(new CycleButtonArea(bx, by, 24, 14, step.outputItem()));
                }
            }

            // Bottom summary box
            int sumTop = rightTop + rightH + 4;
            int sumH = 38;
            g.fill(rightLeft, sumTop, rightLeft + rightW, sumTop + sumH, 0x800B0D12);
            g.renderOutline(rightLeft, sumTop, rightW, sumH, 0xFF333948);

            String summary = String.format(Locale.ROOT, "Total: %d Machine(s)  |  %.0f SU @ %d RPM",
                    currentPlan.totalMachines(), currentPlan.totalStressUnits(), selectedRpm);
            g.drawString(font, summary, rightLeft + 6, sumTop + 5, 0xFF55FF55, false);

            StringBuilder rawSb = new StringBuilder("Raw Inputs: ");
            int count = 0;
            for (Map.Entry<Item, Double> entry : currentPlan.rawInputsPerMin().entrySet()) {
                if (count++ > 0) rawSb.append(", ");
                rawSb.append(String.format(Locale.ROOT, "%.1f/m %s",
                        entry.getValue(), entry.getKey().getDescription().getString()));
                if (count >= 3) {
                    if (currentPlan.rawInputsPerMin().size() > 3) rawSb.append("...");
                    break;
                }
            }
            String rawText = font.plainSubstrByWidth(rawSb.toString(), rightW - 12);
            g.drawString(font, rawText, rightLeft + 6, sumTop + 20, 0xFFFFD866, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        int panelW = Math.min(440, width - 24);
        int panelH = Math.min(260, height - 24);
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;

        int listLeft = left + 8;
        int listTop = top + 46;
        int listW = 130;
        int listH = panelH - 56;
        if (mouseX >= listLeft && mouseX <= listLeft + listW && mouseY >= listTop && mouseY <= listTop + listH) {
            int row = (int) ((mouseY - listTop - 2) / 20);
            int idx = itemScroll + row;
            if (idx >= 0 && idx < filteredItems.size()) {
                selectedItem = filteredItems.get(idx);
                stepScroll = 0;
                recompute();
                return true;
            }
        }

        for (CycleButtonArea area : cycleButtons) {
            if (area.contains(mouseX, mouseY)) {
                recipeOverrides.merge(area.item(), 1, Integer::sum);
                recompute();
                return true;
            }
        }
        for (StepRowArea row : stepRows) {
            if (row.contains(mouseX, mouseY) && JeiCompat.showRecipesFor(row.item())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int panelW = Math.min(440, width - 24);
        int panelH = Math.min(260, height - 24);
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;

        if (mouseX >= left + 8 && mouseX <= left + 138) {
            int maxScroll = Math.max(0, filteredItems.size() - ((panelH - 56) / 20));
            itemScroll = Math.max(0, Math.min(maxScroll, itemScroll - (int) Math.signum(scrollY)));
            return true;
        }
        if (currentPlan != null && mouseX >= left + 146) {
            int maxScroll = Math.max(0, currentPlan.steps().size() - ((panelH - 96) / 24));
            stepScroll = Math.max(0, Math.min(maxScroll, stepScroll - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
