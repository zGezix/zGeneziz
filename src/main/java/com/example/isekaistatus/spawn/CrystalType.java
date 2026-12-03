package com.example.isekaistatus.spawn;

/** คริสตัลจุดเกิดของโลกทั้งสี่ */
public enum CrystalType {
    CYBER("cyber", "โลกไซเบอร์", 0x00E5FF, 5),
    FANTASY("fantasy", "โลกแฟนตาซี", 0xE07AFF, 4),
    DEMON("demon", "โลกเทพ/ปีศาจ", 0xC0101A, 4),
    MONSTER("monster", "โลกมอนสเตอร์", 0xFFB300, 4);

    public final String id;
    public final String displayName;
    public final int color;
    /** ความสูงของ hitbox (บล็อก) */
    public final int height;

    CrystalType(String id, String displayName, int color, int height) {
        this.height = height;
        this.id = id;
        this.displayName = displayName;
        this.color = color;
    }

    public static CrystalType byId(String id) {
        for (CrystalType t : values()) if (t.id.equals(id)) return t;
        return FANTASY;
    }
}
