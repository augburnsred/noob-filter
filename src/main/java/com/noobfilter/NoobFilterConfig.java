package com.noobfilter;

import java.awt.Color;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup(NoobFilterConfig.GROUP)
public interface NoobFilterConfig extends Config
{
	String GROUP = "noob-filter";

	@ConfigSection(name = "Appearance", description = "Colors and font sizes", position = 0)
	String appearanceSection = "appearance";

	@ConfigSection(name = "Filters", description = "Who gets an overlay or a model", position = 1)
	String filtersSection = "filters";

	@ConfigSection(name = "Notes list - format [username,note]", description = "Enter each player as [username,note], for example [Zezima,noob] [Woox,friend]", position = 2)
	String notesSection = "notes";

	@ConfigSection(name = "Performance", description = "Limits to keep the plugin light", position = 3)
	String performanceSection = "performance";

	// ---- Appearance ----

	@ConfigItem(keyName = "noteColor", name = "Note color", description = "Color of the [note] text", section = appearanceSection, position = 0)
	default Color noteColor()
	{
		return Color.ORANGE;
	}

	@Range(min = 8, max = 40)
	@ConfigItem(keyName = "noteFontSize", name = "Note font size", description = "Font size of the [note] text", section = appearanceSection, position = 1)
	default int noteFontSize()
	{
		return 16;
	}

	@ConfigItem(keyName = "nameColor", name = "Username color", description = "Color of the username", section = appearanceSection, position = 2)
	default Color nameColor()
	{
		return Color.WHITE;
	}

	@Range(min = 8, max = 40)
	@ConfigItem(keyName = "nameFontSize", name = "Username font size", description = "Font size of the username", section = appearanceSection, position = 3)
	default int nameFontSize()
	{
		return 16;
	}

	@ConfigItem(keyName = "levelColor", name = "Combat level color", description = "Color of the (combat level) text", section = appearanceSection, position = 4)
	default Color levelColor()
	{
		return Color.RED;
	}

	@Range(min = 8, max = 40)
	@ConfigItem(keyName = "levelFontSize", name = "Combat level font size", description = "Font size of the (combat level) text", section = appearanceSection, position = 5)
	default int levelFontSize()
	{
		return 16;
	}

	// ---- Filters ----

	@Range(min = 0, max = 126)
	@ConfigItem(keyName = "hideBelowLevel", name = "Hide combat levels under X", description = "Players below this combat level can be hidden with the options below. 0 turns it off.", section = filtersSection, position = 0)
	default int hideBelowLevel()
	{
		return 0;
	}

	@ConfigItem(keyName = "hideBelowNames", name = "- Name", description = "Hide the name overlay on players below the combat level above", section = filtersSection, position = 1)
	default boolean hideBelowNames()
	{
		return false;
	}

	@ConfigItem(keyName = "hideBelowModels", name = "- Model", description = "Hide the character model of players below the combat level above", section = filtersSection, position = 2)
	default boolean hideBelowModels()
	{
		return false;
	}

	@ConfigItem(keyName = "hideNoteEnabled", name = "Hide players whose note is X", description = "Hide the name overlay and character model of players whose note in the list below matches the note entered next", section = filtersSection, position = 3)
	default boolean hideNoteEnabled()
	{
		return false;
	}

	@ConfigItem(keyName = "hideNote", name = "- X (note)", description = "Players whose note matches this text (not case sensitive) are hidden", section = filtersSection, position = 4)
	default String hideNote()
	{
		return "noob";
	}

	@ConfigItem(keyName = "muteHidden", name = "Mute hidden players", description = "Hide the public chat of players who are hidden by the options above (name, model or note)", section = filtersSection, position = 5)
	default boolean muteHidden()
	{
		return false;
	}

	@ConfigItem(keyName = "onlyInWilderness", name = "Active only in wilderness", description = "The plugin does nothing while you are outside the Wilderness", section = filtersSection, position = 6)
	default boolean onlyInWilderness()
	{
		return false;
	}

	@ConfigItem(keyName = "disableInGe", name = "Disable names in GE", description = "Do not draw name overlays while you are in the Grand Exchange area", section = filtersSection, position = 7)
	default boolean disableInGe()
	{
		return false;
	}

	// ---- Notes ----

	@ConfigItem(keyName = "nameList", name = "Note list [username,note]", description = "Format: [username,note]. Separate entries with spaces or new lines, e.g. [Zezima,noob] [Woox,friend]", section = notesSection, position = 0)
	default String nameList()
	{
		return "";
	}

	// ---- Performance ----

	@ConfigItem(keyName = "limitNamesEnabled", name = "Limit to X names", description = "Only draw the first X names to save resources", section = performanceSection, position = 0)
	default boolean limitNamesEnabled()
	{
		return false;
	}

	@Range(min = 1, max = 1000)
	@ConfigItem(keyName = "limitNames", name = "- X (names)", description = "Maximum number of names drawn at once", section = performanceSection, position = 1)
	default int limitNames()
	{
		return 100;
	}

	@Range(min = 0, max = 300)
	@ConfigItem(keyName = "minFps", name = "Minimum FPS", description = "While your FPS is below this value the plugin pauses itself (no names, no hidden models). 0 turns it off.", section = performanceSection, position = 2)
	default int minFps()
	{
		return 0;
	}
}
