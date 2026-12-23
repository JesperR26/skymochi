// Keeps what SkyMochi players wear. One Durable Object holds the whole list, and every answer is cached for a minute.
import { DurableObject } from "cloudflare:workers";

// Mojang signs the chat key of every player with one of these. Published at api.minecraftservices.com/publickeys.
const MOJANG_KEYS = [
	"MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAylB4B6m5lz7jwrcFz6Fd/fnfUhcvlxsTSn5kIK/2aGG1C3kMy4VjhwlxF6BFUSnfxhNswPjh3ZitkBxEAFY25uzkJFRwHwVA9mdwjashXILtR6OqdLXXFVyUPIURLOSWqGNBtb08EN5fMnG8iFLgEJIBMxs9BvF3s3/FhuHyPKiVTZmXY0WY4ZyYqvoKR+XjaTRPPvBsDa4WI2u1zxXMeHlodT3lnCzVvyOYBLXL6CJgByuOxccJ8hnXfF9yY4F0aeL080Jz/3+EBNG8RO4ByhtBf4Ny8NQ6stWsjfeUIvH7bU/4zCYcYOq4WrInXHqS8qruDmIl7P5XXGcabuzQstPf/h2CRAUpP/PlHXcMlvewjmGU6MfDK+lifScNYwjPxRo4nKTGFZf/0aqHCh/EAsQyLKrOIYRE0lDG3bzBh8ogIMLAugsAfBb6M3mqCqKaTMAf/VAjh5FFJnjS+7bE+bZEV0qwax1CEoPPJL1fIQjOS8zj086gjpGRCtSy9+bTPTfTR/SJ+VUB5G2IeCItkNHpJX2ygojFZ9n5Fnj7R9ZnOM+L8nyIjPu3aePvtcrXlyLhH/hvOfIOjPxOlqW+O5QwSFP4OEcyLAUgDdUgyW36Z5mB285uKW/ighzZsOTevVUG2QwDItObIV6i8RCxFbN2oDHyPaO5j1tTaBNyVt8CAwEAAQ==",
	"MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAt4t9NPuu7cktclnaH7eZj0omkLcJHeLz5MKsyJEntHZ0INtuBjSSul3Pp3pBeJN8k3ADdcdBLUN90bcAi7WsQqTx3Ft363q3W7TbM8j2iTEdp/0uVspoRt/DP1tkaWFs/w2WwUv9jbVoBUzfUc4pSTIxRwdjmqjZQfvjwKNDbOx3IhP2H0WXodbISejPi1wBZqNW4m1rnZAXp/EpUguxA8mobCa4vUCBkyFDyXdl69/wUSJHyCPmgcMJ364OlAhIqtwVPShBZObvrK/f0BYk6ShJD3N7TFDatSYsIIdcTKRknaIm91s+EsMrdB9U4Yw+ZJ/pyCB4S3vk8zfDCnb0DWIxYH3/EMzaxl77djmTmMzi/JDITup5z3jfWtRZmrAhU2/+W5IO5hEpo3/bCS9PXIY5xb41Lmp2ZO8dXKtyD66Chchy0W129n8vPl2GIruOdrxsjZAHnneyAb9jm0uaGaphwnEnuecX/qgHY6ZMtayvLLsPst8PO6R1vufMy8WqjK+j7LnC1krL7CPDg0NEhyQTmw5l+NCNjSlvB1juM9V4PARg0bYCOkGXm7ydRCjSSH8CJXZpwnd5cBB5WKAX3KPzutRgMi/LFwNSMZzFuUyXaYOZPpD259yqph1LmGqegEdDriACVU+dVEONFMm8eIuBofe7ljmsAFKW9BINwK0CAwEAAQ==",
];

const MAX_BODY = 8192;
const MAX_OUTFIT = 1024;
const MAX_CLOCK_DIFFERENCE = 10 * 60_000;
const CACHE_SECONDS = 60;
const FORGET_AFTER = 180 * 24 * 60 * 60_000;

// The type of every value an outfit may have. A number means text of at most that length.
const FIELDS = {
	cape: 24, name: 48, badge: 4, hat: 24, wings: 24,
	capeColor1: "number", capeColor2: "number", nameStyle: "number", nameColor1: "number", nameColor2: "number",
	height: "number", width: "number", head: "number", hatColor: "number", wingsColor: "number",
	bold: "boolean", italic: "boolean", upsideDown: "boolean", spin: "boolean",
};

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

async function check(request, now, keys) {
	const { id, outfit, time, signature, key, keyExpires, keySignature } = request ?? {};
	if (typeof id !== "string" || !UUID.test(id) || typeof outfit !== "string" || outfit.length > MAX_OUTFIT) throw new Refused(400, "Bad request");
	if (!Number.isSafeInteger(time) || !Number.isSafeInteger(keyExpires)) throw new Refused(400, "Bad request");
	if (Math.abs(now - time) > MAX_CLOCK_DIFFERENCE) throw new Refused(403, "The clock of this computer is off");
	if (keyExpires < now) throw new Refused(403, "The key has expired");
	let signed = false;
	try {
		const spki = bytes(key);
		const claim = certificate(id, keyExpires, spki);
		let trusted = false;
		for (const k of keys) trusted ||= await verify(bytes(k), "SHA-1", bytes(keySignature), claim);
		const message = new TextEncoder().encode(`SkyMochi outfit\n${id}\n${time}\n${outfit}`);
		signed = trusted && (await verify(spki, "SHA-256", bytes(signature), message));
	} catch {
		throw new Refused(400, "Unreadable key");
	}
	if (!signed) throw new Refused(403, "This is not signed by that player");
	return { id, time, outfit: outfit === "" ? null : clean(outfit) };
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
		const fine = typeof rule === "number" ? typeof v === "string" && v.length <= rule : typeof v === rule && (rule !== "number" || Number.isInteger(v));
		if (!fine) throw new Refused(400, `Bad value for ${name}`);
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
	}

	/** Every outfit as one JSON text. */
	list() {
		const parts = [];
		for (const row of this.sql.exec("SELECT id, outfit FROM outfits WHERE outfit <> ''")) parts.push(`${JSON.stringify(row.id)}:${row.outfit}`);
		return `{"players":{${parts.join(",")}}}`;
	}

	/** Returns false for a player who may not share. A request older than the last one changes nothing, so it cannot be replayed. */
	put(id, outfit, time) {
		if (this.sql.exec("SELECT id FROM banned WHERE id = ?", id).toArray().length > 0) return false;
		this.sql.exec("DELETE FROM outfits WHERE time < ?", Date.now() - FORGET_AFTER);
		// An outfit that was taken off stays as an empty text, to remember when.
		this.sql.exec(
			`INSERT INTO outfits (id, outfit, time) VALUES (?, ?, ?)
			ON CONFLICT (id) DO UPDATE SET outfit = excluded.outfit, time = excluded.time WHERE excluded.time > outfits.time`,
			id, outfit ? JSON.stringify(outfit) : "", time);
		return true;
	}

	ban(id, banned) {
		this.sql.exec("DELETE FROM outfits WHERE id = ?", id);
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

async function put(request, env, wardrobe) {
	const text = await request.text();
	if (text.length > MAX_BODY) throw new Refused(413, "Too large");
	let body;
	try {
		body = JSON.parse(text);
	} catch {
		throw new Refused(400, "Bad request");
	}
	const { id, outfit, time } = await check(body, Date.now(), env.PLAYER_KEYS ? env.PLAYER_KEYS.split(",") : MOJANG_KEYS);
	if (!(await wardrobe.put(id, outfit, time))) throw new Refused(403, "This player may not share");
	return json({ ok: true });
}

/** For the owner: POST /ban/<player id> or /unban/<player id>, with the secret ADMIN_KEY as bearer token. */
async function ban(request, env, wardrobe, id, banned) {
	const token = (request.headers.get("Authorization") ?? "").replace(/^Bearer /, "");
	if (!env.ADMIN_KEY || !(await same(token, env.ADMIN_KEY))) throw new Refused(403, "Wrong key");
	await wardrobe.ban(id, banned);
	return json({ ok: true });
}

export default {
	async fetch(request, env, ctx) {
		const url = new URL(request.url);
		const wardrobe = env.WARDROBE.get(env.WARDROBE.idFromName("all"));
		try {
			if (request.method === "GET" && url.pathname === "/") return new Response("The SkyMochi cosmetics server is running.");
			if (request.method === "GET" && url.pathname === "/outfits") return await list(url, wardrobe, ctx);
			if (request.method === "PUT" && url.pathname === "/outfit") return await put(request, env, wardrobe);
			const admin = url.pathname.match(/^\/(ban|unban)\/([0-9a-f-]{36})$/);
			if (request.method === "POST" && admin) return await ban(request, env, wardrobe, admin[2], admin[1] === "ban");
			return json({ error: "Not found" }, 404);
		} catch (e) {
			if (e instanceof Refused) return json({ error: e.message }, e.status);
			throw e;
		}
	},
};
