package com.example.isekaistatus.spawn;

/** คริสตัลจุดเกิดของโลกทั้งสี่ */
public enum CrystalType {
    CYBER("cyber", "โลกไซเบอร์", 0x00E5FF),
    FANTASY("fantasy", "โลกแฟนตาซี", 0xE07AFF),
    DEMON("demon", "โลกเทพ/ปีศาจ", 0xC0101A),
    MONSTER("monster", "โลกมอนสเตอร์", 0xFFB300);

    public final String id;
    public final String displayName;
    public final int color;

    CrystalType(String id, String displayName, int color) {
        this.id = id;
        this.displayName = displayName;
        this.color = color;
    }

    public static CrystalType byId(String id) {
        for (CrystalType t : values()) if (t.id.equals(id)) return t;
        return FANTASY;
    }
}
