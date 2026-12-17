package borealis.client.module.combat;

import java.util.ArrayList;

import borealis.client.module.Category;
import borealis.client.module.Module;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderCrystal;

/**
 * Removes an end crystal on your screen the moment you hit it, instead of
 * waiting for the server to say it exploded, so your next crystal can go
 * down straight away.
 */
public class CrystalOptimizer extends Module {

	private final ArrayList<Integer> hit = new ArrayList<Integer>();

	public CrystalOptimizer() {
		super("CrystalOptimizer", "Crystals vanish as soon as you hit them, for faster crystal PvP", Category.COMBAT);
	}

	@Override
	public void onAttack(Entity target) {
		if (target instanceof EntityEnderCrystal && !mc.player.isSpectator()) hit.add(target.getEntityId());
	}

	@Override
	public void onUpdate() {
		if (hit.isEmpty() || mc.world == null) return;
		for (int id : hit) {
			Entity e = mc.world.getEntityByID(id);
			if (e instanceof EntityEnderCrystal) {
				e.setDead();
				mc.world.removeEntityFromWorld(id);
			}
		}
		hit.clear();
	}

	@Override
	public void onWorldChange() {
		hit.clear();
	}
}
