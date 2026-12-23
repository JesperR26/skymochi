package dev.skymochi.leaderboard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BoardsTest {
	@Test
	void readsBoardList() {
		List<Boards.Board> b = Boards.parseBoards("""
			{"leaderboards":{"combat":{"title":"Combat","category":"Skills","intervalType":"Current"},
			"combat-weekly":{"title":"Combat Weekly","category":"Skills","intervalType":"Weekly"},
			"networth-normal":{"title":"Networth","category":"General"}}}""");
		assertEquals(List.of("networth-normal", "combat"), b.stream().map(Boards.Board::id).toList());
	}

	@Test
	void readsPageAndRanks() {
		Boards.Page p = Boards.parsePage("x", 20, """
			{"id":"x","maxEntries":5000,"entries":[{"ign":"Someone","profile":"Mango","uuid":"0","amount":1234.5},{"ign":null,"amount":7}]}""");
		assertEquals(new Boards.Entry("Someone", "Mango", 1234.5), p.entries().get(0));
		assertEquals("?", p.entries().get(1).name());
		assertEquals(Map.of("a", 12), Boards.parseRanks("{\"ranks\":{\"a\":{\"rank\":12},\"b\":{\"rank\":-1}}}"));
	}

	@Test
	void readsOwnSpot() {
		Boards.Spot s = Boards.parseSpot("""
			{"rank":120,"amount":50.5,"minAmount":3,"upcomingPlayers":[{"ign":"Above","profile":"Kiwi","amount":60}]}""");
		assertEquals(new Boards.Spot(120, 50.5, new Boards.Entry("Above", "Kiwi", 60), 3), s);
		assertEquals(-1, Boards.parseSpot("{\"rank\":-1,\"upcomingPlayers\":[]}").rank());
	}
}
