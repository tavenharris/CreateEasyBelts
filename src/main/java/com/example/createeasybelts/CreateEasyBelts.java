package com.example.createeasybelts;

import com.example.createeasybelts.data.ModAttachments;
import com.example.createeasybelts.network.SyncSelectionPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(CreateEasyBelts.ID)
public class CreateEasyBelts {
    public static final String ID = "createeasybelts";
    public static final Logger LOGGER = LogManager.getLogger(ID);

    public CreateEasyBelts(IEventBus modBus) {
        ModAttachments.register(modBus);
        modBus.addListener(SyncSelectionPayload::register);
    }

    public static ResourceLocation asResource(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
