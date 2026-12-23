# 3D models

All 3D models are drawn by Aqua itself: smooth shapes, real metal, wood, cloth and glass, soft shadows in
the corners, and a shine that follows the view. Nothing here changes reach, timing or what you can do. Other
players do not see it.

## Knives (`knives`)

Every knife is a new, detailed model. Your saved choice keeps working.

- New shapes: Kukri, Kunai, Tanto, Switchblade, Bowie and Dragon Fang.
- New finishes: Folded Steel, Marble Swirl, Widow Web, Aurora, Heat Tempered, Carbon, Pearl, Magma and Galaxy.
- The butterfly knife and the switchblade really open, close and spin when you draw or inspect them.
- *Open when drawn* (on) plays the opening move when you switch to the knife.
- *Enchanted shine* (off) adds a moving shine if the sword is enchanted.

## 3D Weapons (`weapon_models`, Player)

Shows swords, axes, tools, maces, spears, tridents, bows, crossbows and shields as 3D models. The colour and
metal follow the item: wood, stone, copper, iron, gold, diamond or netherite.

- Styles: Classic, Katana, Royal, Neon, Crystal and Runic.
- Each kind of item can be switched off on its own.
- It works in first person and third person. Other players, dropped items and inventory slots are off at first.
- You can still see how far a bow is drawn, whether a crossbow is loaded, and whether a shield is up.
- Items with a look from a resource pack or server, and shields with a banner, keep their own look.
- If Knives is on too, the knife wins for the items it covers.

## 3D Skins (`character_skin`)

All twelve characters are new models with faces that blink and look around, and with capes, scarves, hair,
tails and wings that move as you move. They walk, sneak, sit, swim, glide and swing with your player. With
*3D Hand* on, the arm in first person is the character's own.

## Speed

Models are built once in the background and then stay in the graphics card's memory. Until a model is ready
you see the normal item or player. Far away players use a simpler version. With Iris the models are drawn
through the game's own path, which is slower but works with shader packs.

For developers: `tools/modelview/run.sh out.png "char:KNIGHT"` draws models to a picture without the game.
