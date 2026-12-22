package dev.skymochi.skills;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SkillTableTest {
	@Test
	void knownLevels() {
		assertEquals(60, SkillTable.maxLevel());
		assertEquals(50, SkillTable.need(0));
		double sum = 0;
		for (int i = 0; i < 60; i++) sum += SkillTable.need(i);
		assertEquals(111_672_425, sum);
		assertEquals(0, SkillTable.need(60));
	}

	@Test
	void remainingUsesProgress() {
		assertEquals(SkillTable.need(49) - 1000, SkillTable.remaining(49, 1000, 50));
		assertEquals(0, SkillTable.remaining(50, 0, 40));
	}

	@Test
	void levelFromTheBar() {
		for (int i = 0; i < 60; i++) assertEquals(i, SkillTable.levelFromNext(SkillTable.need(i)));
	}
}
