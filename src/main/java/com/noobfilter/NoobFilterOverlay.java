package com.noobfilter;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

public class NoobFilterOverlay extends Overlay
{
	private static final int HEIGHT_OFFSET = 40;

	private final Client client;
	private final NoobFilterPlugin plugin;
	private final NoobFilterConfig config;

	@Inject
	private NoobFilterOverlay(Client client, NoobFilterPlugin plugin, NoobFilterConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
		setPriority(OverlayPriority.HIGH);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		if (!plugin.isActive() || (config.disableInGe() && plugin.isInGrandExchange()))
		{
			return null;
		}

		Player local = client.getLocalPlayer();
		Font base = FontManager.getRunescapeSmallFont();
		Font noteFont = base.deriveFont((float) config.noteFontSize());
		Font nameFont = base.deriveFont((float) config.nameFontSize());
		Font levelFont = base.deriveFont((float) config.levelFontSize());
		Font oldFont = g.getFont();
		int limit = config.limitNamesEnabled() ? config.limitNames() : Integer.MAX_VALUE;
		int drawn = 0;

		for (Player player : client.getTopLevelWorldView().players())
		{
			if (drawn >= limit)
			{
				break;
			}
			if (player == null || player == local || player.getName() == null || plugin.isNameHidden(player))
			{
				continue;
			}

			Point anchor = player.getCanvasTextLocation(g, "", player.getLogicalHeight() + HEIGHT_OFFSET);
			if (anchor == null)
			{
				continue;
			}

			String note = plugin.getNote(player);
			String noteText = note.isEmpty() ? "" : "[" + note + "] ";
			String nameText = player.getName();
			String levelText = " (" + player.getCombatLevel() + ")";

			int x = anchor.getX() - (width(g, noteFont, noteText) + width(g, nameFont, nameText) + width(g, levelFont, levelText)) / 2;
			int y = anchor.getY();

			x = draw(g, noteFont, noteText, config.noteColor(), x, y);
			x = draw(g, nameFont, nameText, config.nameColor(), x, y);
			draw(g, levelFont, levelText, config.levelColor(), x, y);
			drawn++;
		}

		g.setFont(oldFont);
		return null;
	}

	private static int width(Graphics2D g, Font font, String text)
	{
		if (text.isEmpty())
		{
			return 0;
		}
		FontMetrics fm = g.getFontMetrics(font);
		return fm.stringWidth(text);
	}

	/** Draws text with a shadow, returns the x position after it. */
	private static int draw(Graphics2D g, Font font, String text, Color color, int x, int y)
	{
		if (text.isEmpty())
		{
			return x;
		}
		g.setFont(font);
		g.setColor(Color.BLACK);
		g.drawString(text, x + 1, y + 1);
		g.setColor(color);
		g.drawString(text, x, y);
		return x + g.getFontMetrics().stringWidth(text);
	}
}
