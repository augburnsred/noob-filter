package com.noobfilter;

import com.google.inject.Provides;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MessageNode;
import net.runelite.api.Player;
import net.runelite.api.Renderable;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.OverheadTextChanged;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.client.callback.Hooks;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Noob Filter",
	description = "Shows [note] Username (combat level) over players, with notes and level-based hiding",
	tags = {"names", "notes", "overlay", "filter", "combat"}
)
public class NoobFilterPlugin extends Plugin
{
	private static final Pattern ENTRY = Pattern.compile("\\[([^,\\]]+),([^\\]]*)]");
	private static final int MAX_REMEMBERED_NAMES = 2000;

	/** normalized names of players currently known to be hidden (client thread only) */
	private final Set<String> hiddenNames = new HashSet<>();

	@Inject
	private Client client;

	@Inject
	private NoobFilterConfig config;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private NoobFilterOverlay overlay;

	@Inject
	private Hooks hooks;

	private final Hooks.RenderableDrawListener drawListener = this::drawRenderable;

	/** normalized username -> note */
	private volatile Map<String, String> noteByName = new LinkedHashMap<>();

	@Override
	protected void startUp()
	{
		rebuildNoteMap();
		overlayManager.add(overlay);
		hooks.registerRenderableDrawListener(drawListener);
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
		hooks.unregisterRenderableDrawListener(drawListener);
	}

	@Provides
	NoobFilterConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(NoobFilterConfig.class);
	}

	// ------------------------------------------------------------ note list

	static String normalize(String name)
	{
		return name.replace(' ', ' ').replace('_', ' ').replace('-', ' ').trim().toLowerCase();
	}

	private void rebuildNoteMap()
	{
		Map<String, String> map = new LinkedHashMap<>();
		Matcher m = ENTRY.matcher(config.nameList());
		while (m.find())
		{
			map.put(normalize(m.group(1)), m.group(2).trim());
		}
		noteByName = map;
	}

	String getNote(Player player)
	{
		String name = player.getName();
		return name == null ? "" : noteByName.getOrDefault(normalize(name), "");
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!NoobFilterConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}
		if ("nameList".equals(event.getKey()))
		{
			rebuildNoteMap();
		}
		// rules changed: forget who was hidden, it is rebuilt on the next tick
		hiddenNames.clear();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			hiddenNames.clear();
		}
	}

	// ------------------------------------------------------------ mute

	/** Remember who is currently hidden, so their chat stays muted after they leave the screen. */
	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (!config.muteHidden())
		{
			return;
		}

		Player local = client.getLocalPlayer();
		for (Player player : client.getTopLevelWorldView().players())
		{
			if (player == null || player == local || player.getName() == null)
			{
				continue;
			}
			String key = normalize(player.getName());
			if (isNameHidden(player) || isModelHidden(player))
			{
				hiddenNames.add(key);
			}
			else
			{
				hiddenNames.remove(key);
			}
		}

		if (hiddenNames.size() > MAX_REMEMBERED_NAMES)
		{
			hiddenNames.clear();
		}
	}

	private boolean shouldMute(String rawName)
	{
		if (!config.muteHidden() || rawName == null || !isActive())
		{
			return false;
		}

		String key = normalize(Text.removeTags(rawName));
		Player local = client.getLocalPlayer();
		if (local != null && local.getName() != null && key.equals(normalize(local.getName())))
		{
			return false;
		}
		return hiddenNames.contains(key) || hasHiddenNote(noteByName.getOrDefault(key, ""));
	}

	@Subscribe
	public void onScriptCallbackEvent(ScriptCallbackEvent event)
	{
		if (!"chatFilterCheck".equals(event.getEventName()) || !config.muteHidden())
		{
			return;
		}

		int[] intStack = client.getIntStack();
		int size = client.getIntStackSize();
		if (ChatMessageType.of(intStack[size - 2]) != ChatMessageType.PUBLICCHAT)
		{
			return;
		}

		MessageNode node = client.getMessages().get(intStack[size - 1]);
		if (node != null && shouldMute(node.getName()))
		{
			intStack[size - 3] = 0; // 0 = do not show the message
		}
	}

	@Subscribe
	public void onOverheadTextChanged(OverheadTextChanged event)
	{
		if (event.getActor() instanceof Player && shouldMute(event.getActor().getName()))
		{
			event.getActor().setOverheadText(" ");
		}
	}

	// ------------------------------------------------------------ state

	/** False while the plugin should act as if it were disabled. */
	boolean isActive()
	{
		if (client.getLocalPlayer() == null)
		{
			return false;
		}
		if (config.onlyInWilderness() && !isInWilderness())
		{
			return false;
		}
		return config.minFps() <= 0 || client.getFPS() >= config.minFps();
	}

	private boolean isInWilderness()
	{
		WorldPoint wp = client.getLocalPlayer().getWorldLocation();
		if (wp == null)
		{
			return false;
		}
		int x = wp.getX();
		int y = wp.getY();
		return x >= 2944 && x <= 3391 && ((y >= 3523 && y <= 3967) || (y >= 9923 && y <= 10367));
	}

	boolean isInGrandExchange()
	{
		WorldPoint wp = client.getLocalPlayer().getWorldLocation();
		return wp != null && wp.getPlane() == 0
			&& wp.getX() >= 3140 && wp.getX() <= 3190
			&& wp.getY() >= 3464 && wp.getY() <= 3515;
	}

	// ------------------------------------------------------------ filters

	private boolean isBelowLevel(Player player)
	{
		return config.hideBelowLevel() > 0 && player.getCombatLevel() < config.hideBelowLevel();
	}

	private boolean hasHiddenNote(Player player)
	{
		return hasHiddenNote(getNote(player));
	}

	private boolean hasHiddenNote(String note)
	{
		if (!config.hideNoteEnabled())
		{
			return false;
		}
		String wanted = config.hideNote().trim();
		return !wanted.isEmpty() && wanted.equalsIgnoreCase(note);
	}

	boolean isNameHidden(Player player)
	{
		return (config.hideBelowNames() && isBelowLevel(player)) || hasHiddenNote(player);
	}

	private boolean isModelHidden(Player player)
	{
		return (config.hideBelowModels() && isBelowLevel(player)) || hasHiddenNote(player);
	}

	/** Returns false to stop a renderable being drawn. */
	private boolean drawRenderable(Renderable renderable, boolean drawingUi)
	{
		if (!(renderable instanceof Player))
		{
			return true;
		}

		Player player = (Player) renderable;
		if (player == client.getLocalPlayer() || !isActive())
		{
			return true;
		}
		return !isModelHidden(player);
	}
}
