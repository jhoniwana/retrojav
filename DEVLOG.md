# Devlog

A running list of notes from porting the J2ME games and building the browser runtime. Mostly so I remember why some bits work the way they do.

## Why this exists

These were the first video games I ever played, and I still have a soft spot for them. I wanted a way to open a browser and play them again without installing an emulator — and to keep the ports around for anyone else who remembers them. So retrojav is a static page, and each game is a single HTML file rebuilt from a public J2ME archive with the toolkit in `tools/j2me-web-port/`.

## Things that broke on the way

- **God of War: Betrayal had no Kratos or enemies.** The background and menus rendered, but the whole world layer was missing. In the MIDP `Graphics` shim the clip was being translated along with the camera (`translate()` shifted the clip too), which pushed all sprite draws off-screen. The clip should stay in device pixels; `setClip`/`clipRect` take coordinates in the current coordinate system and `getClip*` return them the same way. Fixing that brought the sprites back.
- **UNO's bitmap font was falling apart.** `drawLine` used stroke paths and some 1px lines disappeared. Drawing horizontal/vertical 1px lines with `fillRect` made the glyphs pixel-exact.
- **N.O.V.A. was cropped.** It is a landscape `320×240` game, not a portrait `240×320` port. The catalog entry and canvas size now match the game.
- **Collider 4D and Armadillo Gold Rush are local-source ports.** They were the starting points and are not on MyAbandonware, so `rebuild_existing.py` skips them; build those from their local archives with the same `build.sh`.
- **Covers were a mess at first.** The old generator cropped wide artwork to fill the top area, some games ended up with a blank dark cover, and long names could be squeezed or dropped. The new `make_cover` keeps the screenshot/art contained on a blurred backdrop, auto-fits the complete title, and falls back to a simple pastel monogram cover when a game has no usable art (`refresh_covers.py` regenerates them).
- **Rebuilding from cache was hitting the network.** `rebuild_existing.py` still fetched the store page before checking the ZIP cache, so a DNS hiccup broke a 49-game rebuild. Offline rebuilds now use only the cached archive.
- **Performance is boring on purpose.** Surfaces use `WeakRef` plus a Java `JSObject` handle, `drawRegion` doesn't allocate a canvas per sprite, `drawRGB` keeps bounded grow-only buffers, and the loop targets ~30 FPS with dirty-only presentation. The notes and numbers are in `tools/j2me-web-port/PERFORMANCE.md`.
- **The long Android test is still on my list.** The desktop probe and forced-GC checks pass, but a real 15-minute run on a phone (heat, memory, same-feel check) is still pending.

## Current state

49 games are in the catalog. A few things I'd still like to do when time allows: finish the Android run, add a couple more games from the `batch_port.py` queue, and improve sound/gamepad handling where the phone ports expect more buttons than the browser pad shows.
