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

The three additional anime providers are existing CloudStream packages maintained upstream by Phisher98 and are indexed here without modifying their binaries.

## About the requested Anime Extension Source providers

AnimeGG, AnimeHeaven, AnimeParadise, AnimeX, LMAnime and Lucifer Donghua are currently published as TypeScript/JavaScript extensions for a different extension runtime, not as CloudStream `.cs3` packages. They cannot be installed in CloudStream by simply copying their metadata or changing a URL. They need individual Kotlin/CloudStream ports and testing before they can safely be added. DonghuaStream is available in a CloudStream package from another provider, but its package is marked Chinese (`zh`), so it is not included in this English-focused list.

This repository only lists packages that have a compatible CloudStream build and usable package metadata.
