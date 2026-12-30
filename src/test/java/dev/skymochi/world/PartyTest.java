package dev.skymochi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PartyTest {
	@BeforeEach
	void start() {
		Party.clear();
	}

	@Test
	void followsWhoComesAndGoes() {
		Party.onChat("[MVP+] Mochi joined the party.");
		Party.onChat("Party Finder > Rice joined the dungeon group! (Mage Level 32)");
		Party.onChat("Party > [VIP] Bean: ready?");
		assertEquals(List.of("Bean", "Mochi", "Rice"), List.copyOf(Party.members()));
		Party.onChat("Rice has left the party.");
		Party.onChat("[VIP] Bean has been removed from the party.");
		assertEquals(List.of("Mochi"), List.copyOf(Party.members()));
		assertTrue(Party.has("mochi"));
		Party.onChat("The party was disbanded because all invites expired and the party was empty.");
		assertTrue(Party.members().isEmpty());
	}

	@Test
	void readsTheList() {
		Party.onChat("Bean joined the party.");
		Party.onChat("Party Members (4)");
		Party.onChat("Party Leader: [MVP++] Mochi ●");
		Party.onChat("Party Members: [VIP] Rice ● Sugar ● [MVP+] Red_Bean ●");
		assertEquals(List.of("Mochi", "Red_Bean", "Rice", "Sugar"), List.copyOf(Party.members()));
		// The mod takes icons out of chat first.
		Party.onChat("Party Members (4)");
		Party.onChat("Party Members: [VIP] Rice Sugar [MVP+] Red_Bean");
		assertEquals(List.of("Red_Bean", "Rice", "Sugar"), List.copyOf(Party.members()));
	}

	@Test
	void joiningSomeoneStartsANewParty() {
		Party.onChat("Bean joined the party.");
		Party.onChat("You have joined [MVP+] Mochi's party!");
		Party.onChat("You'll be partying with: [VIP] Rice, Sugar");
		assertEquals(List.of("Mochi", "Rice", "Sugar"), List.copyOf(Party.members()));
	}

	@Test
	void doesNotListenToOthers() {
		Party.onChat("[MVP+] Mochi: Bean joined the party.");
		Party.onChat("From Mochi: You'll be partying with: Bean");
		assertFalse(Party.has("Bean"));
		assertTrue(Party.members().isEmpty());
	}
}
