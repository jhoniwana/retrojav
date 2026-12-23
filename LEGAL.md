# Legal notice and preservation policy

## Free, public and non-commercial

**retrojav** is a free, public, non-commercial preservation project. It exists to make old J2ME (Java ME) phone games visible and playable again in modern browsers.

- **No profit:** this site does not sell anything, does not show ads, has no subscriptions, paywalls, affiliate links, sponsorships or other monetization, and generates no revenue of any kind from the games or their assets.
- **Public access:** every game page and every catalog entry is publicly visible and freely accessible. There are no accounts, logins, invite-only sections or paid tiers.
- **No barriers:** no license keys, payments or gated downloads are used on this site.

## Where the game binaries come from

The J2ME games and resources embedded in the browser ports come from **publicly available pages on MyAbandonware**, an abandonware/preservation archive. Each catalog entry links back to its original game page using the `source` field in `assets/app.js`, and the player displays that source link (for example, “Downloaded from MyAbandonware ↗”).

“Abandonware” describes software that is no longer actively sold or supported by its original publisher and is preserved/distributed by public abandonware archives for historical and software-preservation purposes. It **does not** mean the software is in the public domain, free of copyright, or free to redistribute as a matter of law. retrojav does not claim any ownership over those games, their code, artwork, audio, characters or trademarks.

The toolkit in `tools/j2me-web-port/` rebuilds cached, publicly available J2ME archives into browser-compatible HTML for preservation and accessibility. No private leaks, purchased commercial packages, or non-public sources are intentionally used.

## Rights and ownership

All original games, game code, graphics, music, characters, logos, trademarks and other third-party assets remain the property of their respective authors, developers, publishers and rights holders.

- retrojav is **not affiliated with, sponsored by, or endorsed by** MyAbandonware or any game developer, publisher or rights holder.
- Game credits (`developer`, `publisher`, `year`) and source links are shown in the catalog and player for attribution and reference.
- Nothing on this site is intended to transfer ownership, grant a license to third-party game content, or imply endorsement by any rights holder.
- The project's own site code, porting tooling and documentation are made available for transparency, learning and preservation work; they do not cover third-party game assets embedded in the ports.

## Purpose and no warranty

The ports and website are provided **“as is”**, for personal, historical, educational and software-preservation use, without warranties of any kind, express or implied, including merchantability, fitness for a particular purpose, or non-infringement. Compatibility with a specific browser or device is not guaranteed.

## Licenses

- **Original retrojav code, tooling, documentation and site design** in this repository are released under the **MIT License** (see [`LICENSE`](LICENSE)). You are free to reuse, modify and share that original work under the MIT terms.
- **Third-party game binaries, embedded game resources, artwork, music, characters and trademarks are NOT covered by the MIT License.** They remain the property of their respective rights holders and are included only for the non-commercial preservation and browser-play purposes described in this notice.
- Nothing in the MIT License grants any rights to third-party game content, and nothing in this notice grants a commercial license to any game asset.

## Removal and takedown requests

If you are a rights holder (or an authorized representative) and want a game, cover, catalog entry or other content removed, please open an issue on GitHub:

**https://github.com/jhoniwana/retrojav/issues**

Include the game name, URL/slug in the repository, and the basis of the request. Valid removal requests will be honored promptly; the corresponding files and catalog entry will be removed from the live site and repository. MyAbandonware can also request removal or correction of source references.

## Privacy and data

- This is a static website hosted on **GitHub Pages**. There are no accounts, ads, analytics scripts, third-party trackers or backend databases controlled by retrojav.
- Game saves and preferences (RMS records and keypad settings) are stored locally in the browser using `localStorage`; they are not sent to a server by retrojav.
- The site loads no third-party scripts or fonts at runtime; fonts, audio synthesizer, game code and resources are bundled in the repo.
- GitHub Pages/GitHub may process standard web-server logs according to GitHub's own policies; retrojav does not receive or monetize that data.

## Contact

For questions about this policy, attribution, corrections or removal requests, use the repository issue tracker:

**https://github.com/jhoniwana/retrojav/issues**
