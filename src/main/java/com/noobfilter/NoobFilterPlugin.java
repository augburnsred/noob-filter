package com.noobfilter;

import com.google.inject.Provides;
import java.util.Collections;
import java.util.EnumSet;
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
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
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
	private static final Set<WorldType> PVP_WORLD_TYPES = EnumSet.of(
		WorldType.PVP, WorldType.HIGH_RISK, WorldType.DEADMAN, WorldType.PVP_ARENA);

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
		if (!config.muteHidden() || rawName == null || !isActive() || !isHidingAllowed())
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
		return config.minFps() <= 0 || client.getFPS() >= config.minFps();
	}

	/** Hiding (names, models, chat) is never applied in the Wilderness or on PvP worlds. */
	private boolean isHidingAllowed()
	{
		if (!Collections.disjoint(client.getWorldType(), PVP_WORLD_TYPES))
		{
			return false;
		}
		if (client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1)
		{
			return false;
		}
		Widget indicator = client.getWidget(InterfaceID.PvpIcons.WILDERNESSLEVEL);
		return indicator == null || indicator.isSelfHidden();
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
		if (!isHidingAllowed())
		{
			return false;
		}
		return (config.hideBelowNames() && isBelowLevel(player)) || hasHiddenNote(player);
	}

	private boolean isModelHidden(Player player)
	{
		if (!isHidingAllowed())
		{
			return false;
		}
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
