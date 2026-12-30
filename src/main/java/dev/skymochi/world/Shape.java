package dev.skymochi.world;

/**
 * How one entity looks right now.
 *
 * @param name how big its name is
 * @param lift how many blocks it moves up, for names above someone who got bigger
 * @param pivot the height it grows from. Mostly the ground, but the head for items on invisible armor stands
 * @param glow the color of its outline, or 0
 */
public record Shape(float width, float height, float name, float held, boolean hidden, boolean ghost, int glow, float lift, float pivot) {
	static final Shape NORMAL = new Shape(1, 1, 1, 1, false, false, 0, 0, 0);

	/** Lets the game carry a shape from where it looks at an entity to where it draws it. */
	public interface Shaped {
		Shape skymochi$shape();

		void skymochi$shape(Shape shape);
	}

	boolean sized() {
		return width != 1 || height != 1;
	}
}
