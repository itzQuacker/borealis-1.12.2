package net.minecraft.bots;

final class BotDirections {
	private BotDirections() {
	}

	/** yaw/pitch for north, south, east, west, up, down; null for anything else. */
	static float[] of(String s) {
		switch (s) {
		case "north": return new float[] { 180, 0 };
		case "south": return new float[] { 0, 0 };
		case "east": return new float[] { -90, 0 };
		case "west": return new float[] { 90, 0 };
		case "up": return new float[] { 0, -90 };
		case "down": return new float[] { 0, 90 };
		default: return null;
		}
	}
}
