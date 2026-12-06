# DonghuaNation CloudStream Repository

A CloudStream repository focused on English-language anime and donghua providers.

## Add to CloudStream

Open **Settings → Extensions → Add Repository** and paste:

`https://raw.githubusercontent.com/crazyslasher12/DonghuaNation-cloudstream/builds/repo.json`

## Included providers

- **DonghuaNation** — this repository's own English-language donghua provider.
- **Animexin** — English-language provider.
- **Anizone** — English-language provider.
- **Anichi** — English-language anime provider.
- **Animenosub** — English-language anime provider.
- **AnimePahe** — English-language anime provider.

The five additional anime providers are existing CloudStream packages maintained upstream by Phisher98 and are indexed here without modifying their binaries.

## Native CloudStream ports

All seven native sources are bundled inside the single **DonghuaNation** plugin package. After adding this repository in CloudStream, install or update **DonghuaNation** once; the sources then appear as separate providers in the Extensions list.

The following sources now have native Kotlin/CloudStream provider implementations in this repository:

- **AnimeGG** — English subbed and dubbed catalogue; direct MP4 player resolution.
- **AnimeHeaven** — English subbed catalogue; cookie-keyed MP4 player.
- **AnimeParadise** — public JSON API catalogue, episode list and HLS stream resolver.
- **AnimeX** — GraphQL catalogue and REST-backed sub/dub provider streams.
- **LMAnime** — AnimeStream-theme catalogue and supported Dailymotion/OK.ru player extraction.
- **Lucifer Donghua** — English donghua catalogue and supported Dailymotion/OK.ru player extraction.

These ports are being validated against the upstream sites and the CloudStream build. Availability of individual mirrors depends on the upstream provider; unsupported or blocked mirrors are skipped rather than bypassed.
