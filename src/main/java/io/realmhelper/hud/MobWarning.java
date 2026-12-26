package io.realmhelper.hud;

import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/**
 * Warns about hostile mobs that are near but out of view, with arrows around the crosshair and a glow
 * on the edge of the screen. Only mobs in plain line of sight count, so it cannot see through walls.
 */
public final class MobWarning {
	private static final int RANGE = 16;
	/** Mobs closer to the middle of the view than this are on screen already. */
	private static final double IN_VIEW = 55;
	private static final int MAX_ARROWS = 6;
	private static final int RING = 46;

	private List<Mob> threats = List.of();

	public void tick(Minecraft minecraft) {
		threats = minecraft.player == null ? List.of() : threatsTo(minecraft.player);
	}

	public void clear() {
		threats = List.of();
	}

	/** Hostile mobs near the player with nothing solid between them, nearest first, in every direction. */
	public static List<Mob> threatsTo(LocalPlayer player) {
		// Mobs ignore players in creative and spectator mode.
		if (player.getAbilities().invulnerable || player.isDeadOrDying()) {
			return List.of();
		}
		return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RANGE, RANGE / 2.0, RANGE), mob ->
				isHostile(mob) && mob.isAlive() && !mob.isInvisible() && mob.distanceTo(player) <= RANGE && player.hasLineOfSight(mob))
				.stream().sorted(Comparator.comparingDouble(player::distanceToSqr)).toList();
	}

	/** Endermen and zombified piglins only count while they are attacking. */
	private static boolean isHostile(Mob mob) {
		return mob instanceof Enemy && (!(mob instanceof NeutralMob) || mob.isAggressive());
	}

	public void draw(Minecraft minecraft, GuiGraphicsExtractor graphics) {
		Vec3 eye = minecraft.gameRenderer.mainCamera().position();
		float yaw = minecraft.gameRenderer.mainCamera().yaw();
		float partial = graphics.deltaTracker().getGameTimeDeltaPartialTick(true);
		int drawn = 0;
		for (Mob mob : threats) {
			Vec3 at = mob.getPosition(partial);
			double angle = Mth.degreesDifference(yaw, (float) (Math.toDegrees(Math.atan2(at.z - eye.z, at.x - eye.x)) - 90));
			if (!mob.isAlive() || Math.abs(angle) < IN_VIEW) {
				continue;
			}
			float distance = mob.distanceTo(minecraft.player);
			// 0 at the edge of the range, 1 when close enough to hit you.
			float danger = Math.clamp((RANGE - distance) / (RANGE - 3F), 0F, 1F);
			int color = ARGB.srgbLerp(danger, 0xFFFFD040, 0xFFFF2020);
			if (drawn == 0) {
				drawGlow(graphics, angle, danger, mob instanceof Creeper && distance < 7);
				String label = mob.getType().getDescription().getString() + "  " + Math.round(distance) + "m";
				graphics.centeredText(minecraft.font, label, graphics.guiWidth() / 2, graphics.guiHeight() / 2 + 24, color);
			}
			drawArrow(graphics, angle, color);
			if (++drawn == MAX_ARROWS) {
				break;
			}
		}
	}

	/** Lights the bottom of the screen for mobs behind, or the left or right edge for mobs beside you. */
	private static void drawGlow(GuiGraphicsExtractor graphics, double angle, float danger, boolean pulse) {
		float strength = 0.25F + 0.45F * danger;
		if (pulse) {
			strength *= 0.7F + 0.3F * (float) Math.sin(System.nanoTime() / 1e9 * 9);
		}
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		if (Math.abs(angle) > 120) {
			graphics.fillGradient(0, height * 2 / 3, width, height, 0x00FF0000, ARGB.color(Math.round(strength * 255), 0xFF0000));
			return;
		}
		int depth = width / 8;
		int step = 4;
		for (int x = 0; x < depth; x += step) {
			int color = ARGB.color(Math.round(strength * 255 * (1 - (float) x / depth)), 0xFF0000);
			if (angle < 0) {
				graphics.fill(x, 0, x + step, height, color);
			} else {
				graphics.fill(width - x - step, 0, width - x, height, color);
			}
		}
	}

	/** An arrow on a ring around the crosshair: up is ahead, down is behind. */
	private static void drawArrow(GuiGraphicsExtractor graphics, double angle, int color) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(graphics.guiWidth() / 2F, graphics.guiHeight() / 2F);
		graphics.pose().rotate((float) Math.toRadians(angle));
		for (int row = 0; row < 9; row++) {
			graphics.fill(-row - 2, row - RING - 2, row + 2, row - RING - 1, 0xFF000000);
		}
		for (int row = 0; row < 7; row++) {
			graphics.fill(-row - 1, row - RING - 1, row + 1, row - RING, color);
		}
		graphics.pose().popMatrix();
	}
}
