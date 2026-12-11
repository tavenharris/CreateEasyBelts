package com.example.createeasybuilding;

import com.example.createeasybuilding.data.ModAttachments;
import com.example.createeasybuilding.network.SyncSelectionPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(CreateEasyBuilding.ID)
public class CreateEasyBuilding {
    public static final String ID = "createeasybuilding";
    public static final Logger LOGGER = LogManager.getLogger(ID);

    public CreateEasyBuilding(IEventBus modBus) {
        ModAttachments.register(modBus);
        modBus.addListener(SyncSelectionPayload::register);
    }

    public static ResourceLocation asResource(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
