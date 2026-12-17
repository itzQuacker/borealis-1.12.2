package net.minecraft.backport.core;

import net.minecraft.block.properties.IProperty;

/** A block with properties its blockstate file doesn't list (they don't change how it looks). */
public interface HiddenProps {
	IProperty<?>[] bpHiddenProps();
}
