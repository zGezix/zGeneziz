package com.example.isekaistatus.combo.ef;

import net.minecraft.client.Minecraft;
import yesman.epicfight.api.client.forgeevent.PrepareModelEvent;
import yesman.epicfight.client.mesh.HumanoidMesh;

/** มุมมองบุคคลที่ 1 ของ Epic Fight: ซ่อนหัว/หมวกของตัวเอง แต่ยังเห็นแขนขาท่าต่อยตามปกติ */
public final class EfFirstPersonFix {
    public static void onPrepare(PrepareModelEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || e.getEntityPatch() == null) return;
        if (e.getEntityPatch().getOriginal() != mc.player) return;
        if (!mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != mc.player) return;
        if (e.getMesh() instanceof HumanoidMesh mesh) {
            mesh.head.setHidden(true);
            mesh.hat.setHidden(true);
        }
    }

    private EfFirstPersonFix() {}
}
