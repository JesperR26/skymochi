package dev.skymochi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.skymochi.config.Config;
import dev.skymochi.config.Sizes;
import dev.skymochi.config.Undo;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ShareTest {
	private final Set<Share.Part> all = EnumSet.allOf(Share.Part.class);

	@BeforeEach
	@AfterEach
	void fresh() {
		while (Undo.back()) {
		}
		Config c = Config.get();
		c.held = new Config().held;
		c.sizes = new Sizes();
		c.view = new Config().view;
	}

	private static Config changed() {
		Config c = new Config();
		c.held.hand.size = 45;
		c.held.swingStyle = Config.Held.SWING_STAB;
		c.sizes.of(Sizes.Group.BOSSES).height = 250;
		c.sizes.rules.add(new Sizes.Rule(Sizes.Rule.PLAYER, "Mochi"));
		c.view.distance = 80;
		return c;
	}

	@Test
	void sharesOnlyWhatChanged() {
		assertNull(Share.code(new Config(), all));
		Map<Share.Part, JsonElement> parts = Share.open(Share.code(changed(), all));
		assertEquals(EnumSet.of(Share.Part.HAND, Share.Part.SIZES, Share.Part.RULES, Share.Part.CAMERA), parts.keySet());
		assertEquals("1 rule", Share.about(Share.Part.RULES, parts.get(Share.Part.RULES)));
	}

	@Test
	void takesOnlyWhatYouPickAndGoesBack() {
		String code = Share.code(changed(), all);
		Config.get().held.sway = 20;
		Config.get().view.fire = 10;
		Map<Share.Part, JsonElement> parts = Share.open("here it is: " + code + " have fun");
		assertNotNull(parts);
		Share.use(parts, EnumSet.of(Share.Part.SIZES, Share.Part.CAMERA));
		Config c = Config.get();
		assertEquals(250, c.sizes.of(Sizes.Group.BOSSES).height);
		assertEquals(80, c.view.distance);
		assertEquals(10, c.view.fire);
		assertEquals(20, c.held.sway);
		assertEquals(100, c.held.hand.size);
		assertTrue(c.sizes.rules.isEmpty());
		assertTrue(Undo.back());
		assertTrue(Config.get().sizes.of(Sizes.Group.BOSSES).normal());
		assertEquals(40, Config.get().view.distance);
		assertFalse(Undo.back());
	}

	@Test
	void keepsWhatIsYours() {
		Config c = Config.get();
		Config.KeptHand mine = new Config.KeptHand();
		mine.name = "Mine 1";
		c.held.kept.add(mine);
		Share.use(Share.open(Share.code(changed(), all)), all);
		assertEquals(45, Config.get().held.hand.size);
		assertEquals(1, Config.get().held.kept.size());
	}

	@Test
	void refusesNonsense() {
		assertNull(Share.open(null));
		assertNull(Share.open("hello"));
		assertNull(Share.open("SM1:"));
		assertNull(Share.open("SM1:abc"));
		assertNull(Share.open("SM1:" + Share.pack("[1, 2]")));
		assertNull(Share.open("SM1:" + Share.pack("{\"hand\": 5, \"rules\": {}}")));
		assertNull(Share.open("SM1:" + Share.pack("{\"rules\": \"" + "a".repeat(5_000_000) + "\"}")), "a small code that grows huge");
	}

	@Test
	void keepsStrangeValuesInBounds() {
		Share.use(Share.open("SM1:" + Share.pack("{\"sizes\": {\"groups\": {\"PLAYERS\": {\"height\": 99999}, \"NOBODY\": {}}, \"spin\": -5}, \"rules\": [null, {\"who\": \"\"}, {\"who\": \"a\", \"by\": 9}]}")), all);
		Sizes s = Config.get().sizes;
		assertEquals(Sizes.Size.BIGGEST, s.of(Sizes.Group.PLAYERS).height);
		assertEquals(0, s.spin);
		assertEquals(1, s.rules.size());
		assertEquals(2, s.rules.getFirst().by);
	}
}
