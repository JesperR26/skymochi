# Cosmetics server

Players with SkyMochi can only see each other's capes and names if there is a place that keeps them. This is that place: one small [Cloudflare Worker](https://developers.cloudflare.com/workers/). It fits in the free plan.

## Start it

1. Make a free account at [cloudflare.com](https://dash.cloudflare.com/sign-up).
2. Click this button and follow the steps. All suggested values are fine.

   [![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/JesperR26/skymochi)
3. Open the address you get, which ends in `workers.dev`. It should say that the server is running.
4. Put that address in [`service.json`](service.json), for example `"url": "https://skymochi.yourname.workers.dev"`, and commit it.

The mod reads `service.json` when it starts, so nobody has to install anything again. To try an address first, type it in the mod under Cosmetics, Sharing, Server.

## What it keeps

The player id and the chosen look, nothing else. A look disappears when a player stops sharing, or half a year after the last change.

Every change is signed with the chat key that Mojang gives each player, so nobody can change the look of somebody else. The mod always downloads the whole list, so the server does not know who is near whom.

## Remove a rude name

Add a secret called `ADMIN_KEY` to the Worker in Cloudflare, under Settings, Variables and Secrets. Then:

```
curl -X POST -H "Authorization: Bearer YOUR_KEY" https://skymochi.yourname.workers.dev/ban/PLAYER-ID
```

`/unban/PLAYER-ID` allows that player again. Other players see the difference within about ten minutes.
