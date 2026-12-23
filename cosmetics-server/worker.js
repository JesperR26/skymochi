// Keeps what SkyMochi players wear. One Durable Object holds the whole list, and every answer is cached for a minute.
import { DurableObject } from "cloudflare:workers";

// Mojang signs the chat key of every player with one of these. Published at api.minecraftservices.com/publickeys.
const MOJANG_KEYS = [
	"MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAylB4B6m5lz7jwrcFz6Fd/fnfUhcvlxsTSn5kIK/2aGG1C3kMy4VjhwlxF6BFUSnfxhNswPjh3ZitkBxEAFY25uzkJFRwHwVA9mdwjashXILtR6OqdLXXFVyUPIURLOSWqGNBtb08EN5fMnG8iFLgEJIBMxs9BvF3s3/FhuHyPKiVTZmXY0WY4ZyYqvoKR+XjaTRPPvBsDa4WI2u1zxXMeHlodT3lnCzVvyOYBLXL6CJgByuOxccJ8hnXfF9yY4F0aeL080Jz/3+EBNG8RO4ByhtBf4Ny8NQ6stWsjfeUIvH7bU/4zCYcYOq4WrInXHqS8qruDmIl7P5XXGcabuzQstPf/h2CRAUpP/PlHXcMlvewjmGU6MfDK+lifScNYwjPxRo4nKTGFZf/0aqHCh/EAsQyLKrOIYRE0lDG3bzBh8ogIMLAugsAfBb6M3mqCqKaTMAf/VAjh5FFJnjS+7bE+bZEV0qwax1CEoPPJL1fIQjOS8zj086gjpGRCtSy9+bTPTfTR/SJ+VUB5G2IeCItkNHpJX2ygojFZ9n5Fnj7R9ZnOM+L8nyIjPu3aePvtcrXlyLhH/hvOfIOjPxOlqW+O5QwSFP4OEcyLAUgDdUgyW36Z5mB285uKW/ighzZsOTevVUG2QwDItObIV6i8RCxFbN2oDHyPaO5j1tTaBNyVt8CAwEAAQ==",
	"MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAt4t9NPuu7cktclnaH7eZj0omkLcJHeLz5MKsyJEntHZ0INtuBjSSul3Pp3pBeJN8k3ADdcdBLUN90bcAi7WsQqTx3Ft363q3W7TbM8j2iTEdp/0uVspoRt/DP1tkaWFs/w2WwUv9jbVoBUzfUc4pSTIxRwdjmqjZQfvjwKNDbOx3IhP2H0WXodbISejPi1wBZqNW4m1rnZAXp/EpUguxA8mobCa4vUCBkyFDyXdl69/wUSJHyCPmgcMJ364OlAhIqtwVPShBZObvrK/f0BYk6ShJD3N7TFDatSYsIIdcTKRknaIm91s+EsMrdB9U4Yw+ZJ/pyCB4S3vk8zfDCnb0DWIxYH3/EMzaxl77djmTmMzi/JDITup5z3jfWtRZmrAhU2/+W5IO5hEpo3/bCS9PXIY5xb41Lmp2ZO8dXKtyD66Chchy0W129n8vPl2GIruOdrxsjZAHnneyAb9jm0uaGaphwnEnuecX/qgHY6ZMtayvLLsPst8PO6R1vufMy8WqjK+j7LnC1krL7CPDg0NEhyQTmw5l+NCNjSlvB1juM9V4PARg0bYCOkGXm7ydRCjSSH8CJXZpwnd5cBB5WKAX3KPzutRgMi/LFwNSMZzFuUyXaYOZPpD259yqph1LmGqegEdDriACVU+dVEONFMm8eIuBofe7ljmsAFKW9BINwK0CAwEAAQ==",
];

const MAX_BODY = 48 * 1024;
const MAX_OUTFIT = 1024;
const MAX_PICTURE = 32 * 1024;
const PICTURE_WIDTH = 160;
const PICTURE_HEIGHT = 256;
const MAX_CLOCK_DIFFERENCE = 10 * 60_000;
const CACHE_SECONDS = 60;
// Not forever, so a picture that is refused later on disappears again.
const PICTURE_CACHE_SECONDS = 60 * 60;
const FORGET_AFTER = 180 * 24 * 60 * 60_000;

// The type of every value an outfit may have. A number means text of at most that length, a list holds at most that many numbers.
const FIELDS = {
	cape: 24, picture: 64, name: 48, badge: 4, badgeAfter: 4, hat: 24, wings: 24,
	nameColors: [12], letterColors: [24],
	capeColor1: "number", capeColor2: "number", nameMotion: "number", nameSpeed: "number", nameSpread: "number", nameLetters: "number", nameShadow: "number",
	badgeColor: "number", height: "number", width: "number", head: "number", hatColor: "number", wingsColor: "number",
	nameSteps: "boolean", nameReverse: "boolean", bold: "boolean", italic: "boolean", underline: "boolean", strike: "boolean", magic: "boolean",
	upsideDown: "boolean", spin: "boolean",
};

const HASH = /^[0-9a-f]{64}$/;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;

class Refused extends Error {
	constructor(status, message) {
		super(message);
		this.status = status;
	}
}

function bytes(base64) {
	return Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));
}

async function verify(spki, hash, signature, data) {
	const key = await crypto.subtle.importKey("spki", spki, { name: "RSASSA-PKCS1-v1_5", hash }, false, ["verify"]);
	return crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, signature, data);
}

/** What Mojang signed: the player id, when the key expires, and the key. */
function certificate(id, expires, key) {
	const out = new Uint8Array(24 + key.length);
	out.set(id.replaceAll("-", "").match(/../g).map((h) => parseInt(h, 16)));
	new DataView(out.buffer).setBigInt64(16, BigInt(expires));
	out.set(key, 24);
	return out;
}

/** Makes sure that this player signed the text called {@code kind}, and returns who, when and what. */
async function check(request, kind, now, keys) {
	const { id, time, signature, key, keyExpires, keySignature } = request ?? {};
	const signedText = request?.[kind];
	if (typeof id !== "string" || !UUID.test(id) || typeof signedText !== "string" || signedText.length > MAX_OUTFIT) throw new Refused(400, "Bad request");
	if (!Number.isSafeInteger(time) || !Number.isSafeInteger(keyExpires)) throw new Refused(400, "Bad request");
	if (Math.abs(now - time) > MAX_CLOCK_DIFFERENCE) throw new Refused(403, "The clock of this computer is off");
	if (keyExpires < now) throw new Refused(403, "The key has expired");
	let signed = false;
	try {
		const spki = bytes(key);
		const claim = certificate(id, keyExpires, spki);
		let trusted = false;
		for (const k of keys) trusted ||= await verify(bytes(k), "SHA-1", bytes(keySignature), claim);
		const message = new TextEncoder().encode(`SkyMochi ${kind}\n${id}\n${time}\n${signedText}`);
		signed = trusted && (await verify(spki, "SHA-256", bytes(signature), message));
	} catch {
		throw new Refused(400, "Unreadable key");
	}
	if (!signed) throw new Refused(403, "This is not signed by that player");
	return { id, time, text: signedText };
}

function fits(v, rule) {
	if (Array.isArray(rule)) return Array.isArray(v) && v.length <= rule[0] && v.every(Number.isInteger);
	if (typeof rule === "number") return typeof v === "string" && v.length <= rule;
	return typeof v === rule && (rule !== "number" || Number.isInteger(v));
}

/** Only a JPEG of exactly the size of a cape gets in. */
async function checkPicture(data, hash) {
	let picture;
	try {
		picture = bytes(data);
	} catch {
		throw new Refused(400, "Unreadable picture");
	}
	const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", picture));
	const actual = [...digest].map((b) => b.toString(16).padStart(2, "0")).join("");
	const size = jpegSize(picture);
	if (picture.length > MAX_PICTURE || actual !== hash || size?.[0] !== PICTURE_WIDTH || size[1] !== PICTURE_HEIGHT) throw new Refused(400, "This is not a cape");
	return picture;
}

/** Width and height from the header of a JPEG, or null when it is something else. */
function jpegSize(b) {
	if (b[0] !== 0xff || b[1] !== 0xd8) return null;
	let at = 2;
	while (at + 9 < b.length && b[at] === 0xff) {
		const marker = b[at + 1];
		if (marker >= 0xc0 && marker <= 0xcf && marker !== 0xc4 && marker !== 0xc8 && marker !== 0xcc) return [(b[at + 7] << 8) | b[at + 8], (b[at + 5] << 8) | b[at + 6]];
		at += 2 + ((b[at + 2] << 8) | b[at + 3]);
	}
	return null;
}

/** Lets only known values through, so nobody can store anything else here. */
function clean(text) {
	let given;
	try {
		given = JSON.parse(text);
	} catch {
		throw new Refused(400, "Unreadable outfit");
	}
	const out = {};
	for (const [name, rule] of Object.entries(FIELDS)) {
		const v = given?.[name];
		if (v === undefined) continue;
		if (!fits(v, rule)) throw new Refused(400, `Bad value for ${name}`);
		out[name] = v;
	}
	return out;
}

export class Wardrobe extends DurableObject {
	constructor(ctx, env) {
		super(ctx, env);
		this.sql = ctx.storage.sql;
		this.sql.exec("CREATE TABLE IF NOT EXISTS outfits (id TEXT PRIMARY KEY, outfit TEXT NOT NULL, time INTEGER NOT NULL)");
		this.sql.exec("CREATE TABLE IF NOT EXISTS banned (id TEXT PRIMARY KEY)");
		// The state is "new", "yes" or "no". Of a refused picture only the fingerprint stays, so it cannot come back.
		this.sql.exec("CREATE TABLE IF NOT EXISTS pictures (hash TEXT PRIMARY KEY, id TEXT NOT NULL, state TEXT NOT NULL, data BLOB, time INTEGER NOT NULL)");
	}

	/** Every outfit as one JSON text. */
	list() {
		const parts = [];
		for (const row of this.sql.exec("SELECT id, outfit FROM outfits WHERE outfit <> ''")) parts.push(`${JSON.stringify(row.id)}:${row.outfit}`);
		return `{"players":{${parts.join(",")}}}`;
	}

	/** Returns false for a player who may not share. A request older than the last one changes nothing, so it cannot be replayed. */
	put(id, outfit, time) {
		if (this.isBanned(id)) return false;
		this.sql.exec("DELETE FROM outfits WHERE time < ?", Date.now() - FORGET_AFTER);
		// An outfit that was taken off stays as an empty text, to remember when.
		this.sql.exec(
			`INSERT INTO outfits (id, outfit, time) VALUES (?, ?, ?)
			ON CONFLICT (id) DO UPDATE SET outfit = excluded.outfit, time = excluded.time WHERE excluded.time > outfits.time`,
			id, outfit ? JSON.stringify(outfit) : "", time);
		return true;
	}

	isBanned(id) {
		return this.sql.exec("SELECT id FROM banned WHERE id = ?", id).toArray().length > 0;
	}

	/** Keeps a new picture and returns its state, or null for a player who may not share. */
	putPicture(id, hash, data, state) {
		if (this.isBanned(id)) return null;
		const known = this.sql.exec("SELECT state FROM pictures WHERE hash = ?", hash).toArray()[0];
		if (known) return known.state;
		// One picture waits per player, so nobody can fill the list.
		this.sql.exec("DELETE FROM pictures WHERE id = ? AND state = 'new'", id);
		// Old ones go once nobody wears them anymore.
		this.sql.exec("DELETE FROM pictures WHERE state = 'yes' AND time < ? AND NOT EXISTS (SELECT 1 FROM outfits WHERE instr(outfit, pictures.hash) > 0)", Date.now() - FORGET_AFTER);
		this.sql.exec("INSERT INTO pictures (hash, id, state, data, time) VALUES (?, ?, ?, ?, ?)", hash, id, state, data, Date.now());
		return state;
	}

	/** An approved picture, or null. */
	picture(hash) {
		return this.sql.exec("SELECT data FROM pictures WHERE hash = ? AND state = 'yes'", hash).toArray()[0]?.data ?? null;
	}

	waiting() {
		return this.sql.exec("SELECT hash, id, data FROM pictures WHERE state = 'new' ORDER BY time LIMIT 50").toArray();
	}

	judge(hash, approved) {
		this.sql.exec(approved ? "UPDATE pictures SET state = 'yes' WHERE hash = ? AND data IS NOT NULL" : "UPDATE pictures SET state = 'no', data = NULL WHERE hash = ?", hash);
	}

	ban(id, banned) {
		this.sql.exec("DELETE FROM outfits WHERE id = ?", id);
		if (banned) this.sql.exec("DELETE FROM pictures WHERE id = ?", id);
		this.sql.exec(banned ? "INSERT OR IGNORE INTO banned (id) VALUES (?)" : "DELETE FROM banned WHERE id = ?", id);
	}
}

async function same(a, b) {
	const [x, y] = await Promise.all([a, b].map(async (s) => new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)))));
	return x.every((v, i) => v === y[i]);
}

function json(body, status = 200, headers = {}) {
	return new Response(typeof body === "string" ? body : JSON.stringify(body), { status, headers: { "Content-Type": "application/json", ...headers } });
}

async function list(url, wardrobe, ctx) {
	const cacheKey = new Request(`${url.origin}/outfits`);
	const cached = await caches.default.match(cacheKey);
	if (cached) return cached;
	const fresh = json(await wardrobe.list(), 200, { "Cache-Control": `public, max-age=${CACHE_SECONDS}` });
	ctx.waitUntil(caches.default.put(cacheKey, fresh.clone()));
	return fresh;
}

async function body(request) {
	const text = await request.text();
	if (text.length > MAX_BODY) throw new Refused(413, "Too large");
	try {
		return JSON.parse(text);
	} catch {
		throw new Refused(400, "Bad request");
	}
}

function playerKeys(env) {
	return env.PLAYER_KEYS ? env.PLAYER_KEYS.split(",") : MOJANG_KEYS;
}

async function put(request, env, wardrobe) {
	const { id, text, time } = await check(await body(request), "outfit", Date.now(), playerKeys(env));
	if (!(await wardrobe.put(id, text === "" ? null : clean(text), time))) throw new Refused(403, "This player may not share");
	return json({ ok: true });
}

async function putPicture(request, env, wardrobe) {
	const sent = await body(request);
	const { id, text } = await check(sent, "cape", Date.now(), playerKeys(env));
	const state = await wardrobe.putPicture(id, text, await checkPicture(sent.data, text), env.AUTO_APPROVE === "yes" ? "yes" : "new");
	if (!state) throw new Refused(403, "This player may not share");
	return json({ approved: state === "yes", refused: state === "no" });
}

async function picture(request, hash, wardrobe, ctx) {
	const cached = await caches.default.match(request);
	if (cached) return cached;
	const data = await wardrobe.picture(hash);
	if (!data) return json({ error: "Not found" }, 404);
	const found = new Response(data, { headers: { "Content-Type": "image/jpeg", "Cache-Control": `public, max-age=${PICTURE_CACHE_SECONDS}`, "X-Content-Type-Options": "nosniff" } });
	ctx.waitUntil(caches.default.put(request, found.clone()));
	return found;
}

/** Only for the owner, who has the secret ADMIN_KEY. */
async function checkOwner(request, env) {
	const token = (request.headers.get("Authorization") ?? "").replace(/^Bearer /, "");
	if (!env.ADMIN_KEY || !(await same(token, env.ADMIN_KEY))) throw new Refused(403, "Wrong key");
}

async function owner(request, env, wardrobe, action, what) {
	await checkOwner(request, env);
	if (action === "approve" || action === "refuse") await wardrobe.judge(what, action === "approve");
	else await wardrobe.ban(what, action === "ban");
	return json({ ok: true });
}

async function waiting(request, env, wardrobe) {
	await checkOwner(request, env);
	const all = await wardrobe.waiting();
	return json(all.map((p) => ({ hash: p.hash, id: p.id, data: btoa(String.fromCharCode(...new Uint8Array(p.data))) })), 200, { "Cache-Control": "no-store" });
}

/** A small page to look at new capes. It holds nothing secret: the list only loads with the right key. */
const REVIEW_PAGE = `<!DOCTYPE html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>SkyMochi capes</title>
<style>
body { font: 16px system-ui, sans-serif; background: #171320; color: #f3ecf7; margin: 2rem auto; max-width: 960px; padding: 0 1rem }
#list { display: flex; flex-wrap: wrap; gap: 1rem; margin-top: 1rem }
.cape { background: #201b2c; border-radius: 12px; padding: 12px; width: 184px }
.cape img { width: 160px; height: 256px; display: block; margin: 0 auto 8px }
.cape a { color: #b18cff; font-size: 13px }
button, input { font: inherit; border: 0; border-radius: 8px; padding: 6px 12px; margin: 6px 4px 0 0; background: #3d3452; color: inherit }
button.yes { background: #ff8fb8; color: #15101a }
</style>
<h1>New capes</h1>
<form><input type="password" placeholder="Your ADMIN_KEY" autocomplete="current-password" required> <button class="yes">Show</button></form>
<p id="note"></p><div id="list"></div>
<script>
const list = document.getElementById("list"), note = document.getElementById("note"), field = document.querySelector("input");
const ask = (path, method) => fetch(path, { method, headers: { Authorization: "Bearer " + field.value } });
function button(text, path, card, style) {
	const b = document.createElement("button");
	b.textContent = text;
	b.className = style;
	b.onclick = async () => { if ((await ask(path, "POST")).ok) card.remove(); else note.textContent = "That did not work"; };
	card.append(b);
}
document.querySelector("form").onsubmit = async (e) => {
	e.preventDefault();
	const answer = await ask("/waiting", "GET");
	if (!answer.ok) { note.textContent = "Wrong key"; return; }
	const all = await answer.json();
	note.textContent = all.length ? "Nobody else sees these until you approve them." : "Nothing is waiting.";
	list.replaceChildren(...all.map((p) => {
		const card = document.createElement("div"), img = new Image(), who = document.createElement("a");
		card.className = "cape";
		img.src = "data:image/jpeg;base64," + p.data;
		img.alt = "Cape";
		who.href = "https://namemc.com/profile/" + p.id;
		who.rel = "noreferrer";
		who.target = "_blank";
		who.textContent = "Who is this?";
		card.append(img, who, document.createElement("br"));
		button("Approve", "/approve/" + p.hash, card, "yes");
		button("Refuse", "/refuse/" + p.hash, card, "");
		button("Ban player", "/ban/" + p.id, card, "");
		return card;
	}));
};
</script></html>`;

export default {
	async fetch(request, env, ctx) {
		const url = new URL(request.url);
		const wardrobe = env.WARDROBE.get(env.WARDROBE.idFromName("all"));
		try {
			if (request.method === "GET" && url.pathname === "/") return new Response("The SkyMochi cosmetics server is running.");
			if (request.method === "GET" && url.pathname === "/outfits") return await list(url, wardrobe, ctx);
			if (request.method === "PUT" && url.pathname === "/outfit") return await put(request, env, wardrobe);
			if (request.method === "PUT" && url.pathname === "/cape") return await putPicture(request, env, wardrobe);
			const cape = url.pathname.match(/^\/cape\/([0-9a-f]{64})$/);
			if (request.method === "GET" && cape) return await picture(request, cape[1], wardrobe, ctx);
			if (request.method === "GET" && url.pathname === "/review") {
				return new Response(REVIEW_PAGE, { headers: { "Content-Type": "text/html; charset=utf-8", "X-Frame-Options": "DENY", "Referrer-Policy": "no-referrer" } });
			}
			if (request.method === "GET" && url.pathname === "/waiting") return await waiting(request, env, wardrobe);
			const [, action, what] = url.pathname.match(/^\/(ban|unban|approve|refuse)\/([0-9a-f-]+)$/) ?? [];
			if (request.method === "POST" && action && (action.endsWith("ban") ? UUID : HASH).test(what)) return await owner(request, env, wardrobe, action, what);
			return json({ error: "Not found" }, 404);
		} catch (e) {
			if (e instanceof Refused) return json({ error: e.message }, e.status);
			throw e;
		}
	},
};
