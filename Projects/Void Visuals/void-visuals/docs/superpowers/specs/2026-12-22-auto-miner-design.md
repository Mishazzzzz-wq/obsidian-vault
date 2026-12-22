# Auto Miner: design

Approved by the user on 2026-12-22 ("Build Auto Miner"), with mob handling added on request.

- Utility → Auto Miner, off by default, with the anti-cheat warning. Blocks come from the Block ESP list page.
- `BlockFinder` finds the nearest chosen block in loaded chunks; `MinePlanner` plans a walk-and-dig route (A*, a slice per tick);
  `Digging` holds the safety and tool rules; `MobGuard` fights; `AutoMiner` follows the route.
- Never digs straight down, into fluids, next to lava, or through containers.
- Stops on hotkey, low health, non-mob damage, dangerous mobs, full inventory and worn-out tools. Optional log out on low health.
- **Not included:** any reaction to staff, placing blocks, exploring.
