package dev.hoi.client.ui;

public final class UiPriorityControls {
    private UiPriorityControls() {}
    public static boolean shifted() {
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT);
    }
    public static boolean controlled() {
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LCONTROL)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RCONTROL);
    }
    public static String tooltip(boolean up, boolean detailed) {
        String summary = dev.hoi.client.ui.industry.IndustryEquipmentDesigns.sourceText(UiCommandLabels.text(up ? "PRODUCTION_INCREASE_PRIORITY_LABEL" : "PRODUCTION_DECREASE_PRIORITY_LABEL", ""));
        return detailed ? dev.hoi.protocol.ProtocolTooltip.delayed(summary, "\n\n", UiCommandLabels.text("PRODUCTION_PRIORITY_DELAYED", "")) : summary;
    }
}
