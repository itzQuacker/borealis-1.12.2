package borealis.client.util;

/**
 * A module that owns a chat command, e.g. ".build load". CommandManager finds
 * these automatically, so adding a command needs no edits elsewhere.
 */
public interface CommandModule {

	/** Command word without the prefix, e.g. "build". */
	String command();

	/** One-line usage shown in .help. */
	String usage();

	/** @param args the words after the command word (may be empty) */
	void onCommand(String[] args);
}
