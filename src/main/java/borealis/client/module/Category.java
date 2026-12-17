package borealis.client.module;

public enum Category {
	COMBAT("Combat"), MOVEMENT("Movement"), PLAYER("Player"), RENDER("Render"),
	/** Modules for DonutSMP-style servers (called Bagel SMP on Eaglercraft). */
	BAGEL("Bagel SMP"), MISC("Misc");

	private final String displayName;

	Category(String displayName) {
		this.displayName = displayName;
	}

	public String getDisplayName() {
		return displayName;
	}
}
