# Banner source

`brand/banner.png` and `brand/banner.gif` are drawn from a fresh run of the service. The build packages the jar, starts
it on `127.0.0.1`, sends a request to each of its six addresses and draws those requests. A local stand-in takes the
place of OpenAI and the key is made up, so the run costs nothing and shows nothing about whether OpenAI accepts the
calls the service makes. The build stops if an address refuses its request.

It needs Node 20 or later, `ffmpeg`, a Chrome or `chrome-headless-shell` executable, and JDK 22 with Maven, which the
repository's Flox environment provides.

```sh
cd brand/source
npm ci
CHROME=/path/to/chrome flox activate -d ../.. -- npm run build
```

`avatar.png` is the organization's mark. Geist Mono comes from the `@fontsource-variable` package and Libre Franklin from `LibreFranklin.ttf`, both
under the SIL Open Font License 1.1; see `LibreFranklin-OFL.txt`.
