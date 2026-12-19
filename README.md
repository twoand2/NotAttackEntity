# Not Attack Entity

Source code of the Minecraft mod **Not Attack Entity** by two2.

Look at an entity within reach and press H: protect this one -> protect all of this kind -> protection off.

## Layout
- `core/` – loader-independent logic and resources (lang, sounds)
- `common-mc/` – shared Minecraft code for 1.18.2–1.21.1
- `common-mc-26/` – shared Minecraft code for 26.x
- `NotAttackEntity-<mc>-<loader>/` – thin per-version projects
- `mod.properties` – shared mod info, `build-all.ps1` – builds every version

## License
Code: GPL-3.0-only (see `LICENSE`).
The sound files (`guard_one.ogg`, `guard_all.ogg`, `guard_off.ogg`) are edited Pixabay clips, **not** under the GPL (Pixabay Content License). They are not in this repository; they are only included in the released jars. See `core/src/main/resources/CREDITS_notattackentity.txt`.
A build from this repository works without them (the sounds are just silent).
