package com.example.isekaistatus.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public class KeyBindings {
    public static final String KEY_CATEGORY = "key.category.isekaistatus";
    public static final String KEY_OPEN_STATUS = "key.isekaistatus.open_status";

    public static final KeyMapping BURST_KEY = new KeyMapping(
            "key.isekaistatus.burst", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, KEY_CATEGORY
    );

    public static final KeyMapping OPEN_STATUS_KEY = new KeyMapping(
            KEY_OPEN_STATUS, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, KEY_CATEGORY
    );

    public static final KeyMapping CALL_ACCEPT_KEY = new KeyMapping(
            "key.isekaistatus.call_accept", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, KEY_CATEGORY
    );

    public static final KeyMapping CALL_END_KEY = new KeyMapping(
            "key.isekaistatus.call_end", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, KEY_CATEGORY
    );
}
