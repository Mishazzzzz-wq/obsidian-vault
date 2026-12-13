---
tags: [voidvisuals, issues]
---
# Known Issues

#voidvisuals · [[Roadmap]]

- Untested from v1: crystal and anchor visuals, totem pops, Low Fire, Low Shield, Clear View, Damage Tint, Time and Weather Changer, Pale, wings and China hat, Sodium and Iris.
- Emotes and the emote wheel compile but haven't been checked by eye (`cosmetic/Emotes.java`, `cosmetic/EmoteWheelScreen.java`).
- In the menu preview, cosmetics are drawn over the player model and anything behind the body plane is culled; overlapping parts near the body can look slightly off (`ui/widget/PlayerPreview.java`).
- The cosmetics follow the head and body, but not arm or leg swings (they are drawn in the world pass, not on model parts).
