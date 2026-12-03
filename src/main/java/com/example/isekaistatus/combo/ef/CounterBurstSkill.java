package com.example.isekaistatus.combo.ef;

import yesman.epicfight.skill.SkillBuilder;
import yesman.epicfight.skill.passive.PassiveSkill;

/**
 * สกิล passive ของ Epic Fight: Counter Burst
 * ใส่ในช่อง passive แล้ว → โดนคอมโบจะได้ชาร์จระเบิดคลื่นพลัง (ตัวระบบอยู่ใน ComboBurst)
 */
public class CounterBurstSkill extends PassiveSkill {
    public CounterBurstSkill(SkillBuilder<? extends PassiveSkill> builder) {
        super(builder);
    }
}
