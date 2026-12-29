# 3D models

All 3D models are drawn by Aqua itself: smooth shapes, real metal, wood, cloth and glass, soft shadows in
the corners, and a shine that follows the view. Nothing here changes reach, timing or what you can do. Other
players do not see it.

## Knives (`knives`)

Any item can be a knife. In *CS Knife* open **Choose an item**, click something from your hotbar, then a knife and a
finish. Every item keeps its own; *Not a knife* leaves an item as it is and *Use default* forgets the choice. Your saved
choice from before keeps working as the default.

- New shapes: Kukri, Kunai, Tanto, Switchblade, Bowie and Dragon Fang.
- New finishes: Folded Steel, Marble Swirl, Widow Web, Aurora, Heat Tempered, Carbon, Pearl, Magma and Galaxy.
- The butterfly knife and the switchblade really open, close and spin when you draw or inspect them.
- *Pull-out animation* (on): every knife has its own way of coming out. Each also has two swings, a use move and an
  inspect of its own. They only change the picture: damage, reach and attack speed are the game's.
- Only the knife is drawn. *Show my hand* (off) adds your own arm, with your skin; *Pull-out sound* (on) is a quiet click only you hear.
- *Enchanted shine* (off) adds a moving shine if the sword is enchanted.

## 3D Weapons (`weapon_models`, Player)

Shows swords, axes, tools, maces, spears, tridents, bows, crossbows and shields as 3D models. The colour and
metal follow the item: wood, stone, copper, iron, gold, diamond or netherite.

- Styles: Classic, Katana, Royal, Neon, Crystal and Runic.
- *Pickaxe* → **Star Wand** turns every pickaxe into a smiling golden star on a pink staff with a ribbon and a pearl ring. The quickest way there is
  *Closet* → *Blades* → **Star Wand**; to put it on something else, open *CS Knife*, click the item from your hotbar and then **Star Wand**.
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
