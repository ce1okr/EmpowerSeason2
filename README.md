# Ability SMP plugin (Paper 26.3, Java 25)

## Build and install
1. Put these files in a GitHub repository, keeping the folder paths.
2. Open the **Actions** tab and wait for "Build plugin" to finish.
3. Open that run, download the **AbilitySMP** artifact and unzip it.
4. Put the `.jar` in your server's `plugins` folder and restart.

## Commands
| Command | Who | What it does |
|---|---|---|
| `/empower give <item>` | ops | Gives you an item |
| `/empower give <player> <item>` | ops | Gives a player an item |
| `/empower remove <player>` | ops | Removes a player's ability |
| `/empower check <player>` | ops | Shows a player's ability |
| `/empower reset <ability>` | ops | Locks the ability and allows its First again |
| `/withdraw` | everyone | Turns your ability back into a potion |

Items: `<ability>_ability`, `<ability>_first_ability`, `<ability>_fragment`.
Giving a First Ability unlocks that ability's regular recipe.

## Using a Main ability
- Crouch with an empty main hand and right-click a block or player, or press the swap-hands key (F).
- Speed: crouch twice, then jump.
- Fire, Ocean and Regeneration target the last player you hit.
