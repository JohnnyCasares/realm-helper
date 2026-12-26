package io.realmhelper.hud;

import java.util.Arrays;

import io.realmhelper.places.Place;
import io.realmhelper.places.Places;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * A north-up map of the surface around you. It only shows what a vanilla map item would: no caves, no
 * ores, no mobs and no other players. The picture is a private vanilla map that never leaves the client.
 */
public final class CornerMap {
	private static final int TEXTURE = 128;
	private static final int COLUMNS_PER_TICK = 16;
	/** The picture is moved along once you are this many blocks from its middle. */
	private static final int DRIFT = 8;
	private static final MapId ID = new MapId(Integer.MIN_VALUE + 26);

	private final Places places;
	private final MapRenderState renderState = new MapRenderState();
	private @Nullable MapItemSavedData picture;
	private @Nullable Level level;
	private int centerX;
	private int centerZ;
	private int nextColumn;

	public CornerMap(Places places) {
		this.places = places;
	}

	/** Redraws a strip of the picture, so the whole of it is refreshed every 8 ticks. */
	public void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player == null) {
			level = null;
			picture = null;
			return;
		}
		int x = player.getBlockX();
		int z = player.getBlockZ();
		if (picture == null || level != player.level()) {
			level = player.level();
			picture = MapItemSavedData.createForClient((byte) 0, true, level.dimension());
			centerX = x;
			centerZ = z;
			scan(0, TEXTURE);
		} else {
			if (Math.abs(x - centerX) > DRIFT || Math.abs(z - centerZ) > DRIFT) {
				shift(x - centerX, z - centerZ);
			}
			scan(nextColumn, COLUMNS_PER_TICK);
			nextColumn = (nextColumn + COLUMNS_PER_TICK) % TEXTURE;
		}
		minecraft.getMapTextureManager().update(ID, picture);
	}

	private void shift(int dx, int dz) {
		byte[] old = picture.colors.clone();
		Arrays.fill(picture.colors, (byte) 0);
		for (int z = Math.max(0, -dz); z < Math.min(TEXTURE, TEXTURE - dz); z++) {
			for (int x = Math.max(0, -dx); x < Math.min(TEXTURE, TEXTURE - dx); x++) {
				picture.colors[x + z * TEXTURE] = old[x + dx + (z + dz) * TEXTURE];
			}
		}
		centerX += dx;
		centerZ += dz;
	}

	private void scan(int from, int count) {
		// Under the Nether's roof there is no surface to show, so only your places appear there.
		if (level.dimensionType().hasCeiling()) {
			return;
		}
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int column = from; column < from + count; column++) {
			int northHeight = Integer.MIN_VALUE;
			for (int row = -1; row < TEXTURE; row++) {
				int x = centerX - TEXTURE / 2 + column;
				int z = centerZ - TEXTURE / 2 + row;
				LevelChunk chunk = level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
				if (chunk.isEmpty()) {
					northHeight = Integer.MIN_VALUE;
					continue;
				}
				int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				BlockState state = chunk.getBlockState(pos.set(x, y, z));
				while (state.getMapColor(level, pos) == MapColor.NONE && y > level.getMinY()) {
					state = chunk.getBlockState(pos.set(x, --y, z));
				}
				MapColor color = state.getMapColor(level, pos);
				MapColor.Brightness brightness = MapColor.Brightness.NORMAL;
				if (color == MapColor.WATER) {
					int depth = 0;
					while (depth < 10 && !chunk.getBlockState(pos.set(x, y - depth, z)).getFluidState().isEmpty()) {
						depth++;
					}
					brightness = depth < 4 ? MapColor.Brightness.HIGH : depth < 8 ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW;
				} else if (northHeight != Integer.MIN_VALUE && y != northHeight) {
					brightness = y > northHeight ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW;
				}
				if (row >= 0) {
					picture.colors[column + row * TEXTURE] = color.getPackedId(brightness);
				}
				northHeight = y;
			}
		}
	}

	public void draw(Minecraft minecraft, GuiGraphicsExtractor graphics, int left, int top, int size) {
		LocalPlayer player = minecraft.player;
		if (picture == null || player == null || player.level() != level) {
			return;
		}
		float partial = graphics.deltaTracker().getGameTimeDeltaPartialTick(true);
		double x = Mth.lerp(partial, player.xo, player.getX());
		double z = Mth.lerp(partial, player.zo, player.getZ());

		graphics.fill(left - 2, top - 2, left + size + 2, top + size + 2, 0xFF1E1F22);
		graphics.fill(left, top, left + size, top + size, 0xFF33363C);
		graphics.enableScissor(left, top, left + size, top + size);
		minecraft.getMapRenderer().extractRenderState(ID, picture, renderState);
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) (left + size / 2.0 - TEXTURE / 2.0 + centerX - x), (float) (top + size / 2.0 - TEXTURE / 2.0 + centerZ - z));
		graphics.map(renderState);
		graphics.pose().popMatrix();
		graphics.disableScissor();

		graphics.nextStratum();
		String dimension = level.dimension().identifier().toString();
		int reach = size / 2 - 3;
		for (Place place : places.all()) {
			if (place.shown() && place.dimension().equals(dimension)) {
				// Places beyond the map sit on its edge, in the right direction.
				double dx = place.x() + 0.5 - x;
				double dz = place.z() + 0.5 - z;
				double shrink = Math.max(1, Math.max(Math.abs(dx), Math.abs(dz)) / reach);
				int px = left + size / 2 + (int) Math.round(dx / shrink);
				int py = top + size / 2 + (int) Math.round(dz / shrink);
				graphics.fill(px - 3, py - 3, px + 3, py + 3, 0xFF000000);
				graphics.fill(px - 2, py - 2, px + 2, py + 2, 0xFF000000 | place.color());
			}
		}
		drawArrow(graphics, left + size / 2, top + size / 2, player.getViewYRot(partial));
		graphics.centeredText(minecraft.font, "N", left + size / 2 + 1, top + 1, 0xFFFFFFFF);
	}

	/** An arrow that points up when facing north. */
	private static void drawArrow(GuiGraphicsExtractor graphics, int x, int y, float yaw) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().rotate((float) Math.toRadians(yaw + 180));
		drawArrowHead(graphics, 1, 0xFF000000);
		drawArrowHead(graphics, 0, 0xFFFFFFFF);
		graphics.pose().popMatrix();
	}

	/** Long and narrow with a notched tail, so the front is clear at any angle. */
	private static void drawArrowHead(GuiGraphicsExtractor graphics, int border, int color) {
		for (int row = 0; row < 10; row++) {
			int half = 1 + row / 3 + border;
			int notch = Math.max(0, row - 7 - border);
			int y = row - 6;
			graphics.fill(-half, y - border, -notch, y + 1 + border, color);
			graphics.fill(notch, y - border, half, y + 1 + border, color);
		}
	}
}
