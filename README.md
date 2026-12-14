# Noob Filter

Draws `[note] Username (combat level)` over other players, with options to hide
players by combat level or by the note you gave them.

This plugin does not send any data anywhere. Notes are stored in your RuneLite
settings only.

## Settings

**Appearance** - color and font size for the note, the username and the combat level.

**Filters**

| Setting | What it does |
|---|---|
| Hide combat levels under X | Combat level threshold. 0 turns it off. |
| - Name | Hide the name overlay on players below X |
| - Model | Hide the character model of players below X |
| Hide players whose note is X | Hide the name overlay and model of players whose note matches the text in "X (note)" (default `noob`, not case sensitive) |
| Mute hidden players | Hides the public chat (chatbox and overhead text) of players hidden by any rule above. Private, Friends Chat and Clan messages are not touched. |
| Disable names in GE | No name overlays while you are in the Grand Exchange area |

**Notes list** - enter players as `[username,note]`, separated by spaces or new
lines, for example `[Zezima,noob] [Woox,friend]`. The note is shown in front of the
player's name.

**Performance**

| Setting | What it does |
|---|---|
| Limit to X names | Only draws the first X names (off by default, X = 100) |
| Minimum FPS | While your FPS is below this value the plugin pauses itself. 0 turns it off. |

**Wilderness and PvP worlds:** nothing is hidden in the Wilderness or on PvP worlds (names, models and chat all stay visible). The notes labels still show.

## Testing locally

Install JDK 11, then double-click `Launch Noob Filter.bat`. See
https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts to log in to the
development client.
