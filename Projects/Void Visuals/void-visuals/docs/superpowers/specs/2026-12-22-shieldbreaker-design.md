# Shieldbreaker: design

**Why:** disable a blocking player's shield without swapping to an axe by hand. Approved by the user on 2026-12-22.

- PvP → Shieldbreaker, off by default.
- Acts only when the player attacks someone whose shield would block that hit. Never attacks on its own.
- Switches to an axe in the hotbar, lets the hit land, switches back.
- Settings: Switch Back, Only With Sword. No axe in the hotbar: a normal attack.
- **Not included:** anything meant to hide it from anti-cheats or staff.

**Approaches:** switching inside the attack call (picked: one hit, no delay) or over several ticks (slower, more state).
