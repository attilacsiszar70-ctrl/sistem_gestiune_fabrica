// Creează conturile Firebase pentru utilizatorii existenți, cu același nume de utilizator și același PIN.
//
//   node scripts/migreaza-conturi.mjs                      doar verifică și arată ce ar face
//   node scripts/migreaza-conturi.mjs --creeaza            creează conturile (PIN-urile vechi rămân, telefoanele vechi merg în continuare)
//   node scripts/migreaza-conturi.mjs --sterge-pin         șterge PIN-urile din baza de date, după activarea regulilor;
//                                                          cere numele și PIN-ul unui administrator
//
// Se rulează înainte de publicarea regulilor noi din firestore.rules. Poate fi reluat: conturile deja create sunt sărite.
// PIN-urile nu se afișează. Cu --emulator folosește emulatoarele locale (FIRESTORE_EMULATOR_HOST, FIREBASE_AUTH_EMULATOR_HOST).
import { readFileSync } from 'node:fs';
import { randomBytes } from 'node:crypto';
import { createInterface } from 'node:readline';

const arg = new Set(process.argv.slice(2));
const g = JSON.parse(readFileSync(new URL('../app/google-services.json', import.meta.url)));
const emulator = arg.has('--emulator');
if (emulator && !(process.env.FIRESTORE_EMULATOR_HOST && process.env.FIREBASE_AUTH_EMULATOR_HOST)) throw new Error('Emulatoarele nu sunt pornite.');
const proiect = emulator ? process.env.GCLOUD_PROJECT : g.project_info.project_id;
const cheieApi = g.client[0].api_key[0].current_key;
const fs = emulator ? `http://${process.env.FIRESTORE_EMULATOR_HOST}` : 'https://firestore.googleapis.com';
const auth = emulator ? `http://${process.env.FIREBASE_AUTH_EMULATOR_HOST}/identitytoolkit.googleapis.com` : 'https://identitytoolkit.googleapis.com';
const radacina = `projects/${proiect}/databases/(default)/documents`;

let jeton = '';
async function cere(url, corp, metoda = 'POST') {
  const r = await fetch(url, { method: corp ? metoda : 'GET', headers: { 'Content-Type': 'application/json', ...(jeton && url.startsWith(fs) && { Authorization: `Bearer ${jeton}` }) }, body: corp && JSON.stringify(corp) });
  const j = await r.json();
  if (!r.ok) throw new Error(j.error?.message ?? j[0]?.error?.message ?? `HTTP ${r.status}`);
  return j;
}
async function colectie(nume) {
  const docs = [];
  let pagina = '';
  do {
    const j = await cere(`${fs}/v1/${radacina}/${nume}?key=${cheieApi}&pageSize=300${pagina && `&pageToken=${encodeURIComponent(pagina)}`}`);
    docs.push(...(j.documents ?? []).map(d => ({ id: d.name.split('/').pop(), campuri: d.fields ?? {} })));
    pagina = j.nextPageToken ?? '';
  } while (pagina);
  return docs;
}
const text = v => v === undefined ? '' : String(Object.values(v)[0] ?? '').trim();
const scrie = (cale, campuri, inPlus = {}) => ({
  update: { name: `${radacina}/${cale}`, fields: Object.fromEntries(Object.entries(campuri).map(([k, v]) => [k, { stringValue: v }])) },
  updateMask: { fieldPaths: Object.keys(campuri) }, ...inPlus,
});
const executa = writes => cere(`${fs}/v1/${radacina}:commit?key=${cheieApi}`, { writes });

/** Conectează un administrator; PIN-ul nu apare pe ecran și nu se salvează. */
async function conecteazaAdministrator() {
  const rl = createInterface({ input: process.stdin, output: process.stdout, terminal: process.stdin.isTTY });
  const linii = rl[Symbol.asyncIterator]();
  process.stdout.write('Utilizator administrator: ');
  const nume = (await linii.next()).value ?? '';
  process.stdout.write('PIN (nu se vede la tastare): ');
  rl._writeToOutput = () => {};
  const pin = (await linii.next()).value ?? '';
  rl.close();
  console.log();
  const cheie = nume.trim().toLowerCase().normalize('NFD').replace(/\p{Mn}+/gu, '');
  const doc = await cere(`${fs}/v1/${radacina}/autentificare/${encodeURIComponent(cheie)}?key=${cheieApi}`);
  jeton = (await cere(`${auth}/v1/accounts:signInWithPassword?key=${cheieApi}`, { email: text(doc.fields.email), password: `fabrica-${pin.trim()}`, returnSecureToken: true })).idToken;
}
if (arg.has('--sterge-pin')) {
  try { await conecteazaAdministrator(); } catch (e) {
    console.log(/quota/i.test(e.message) ? 'Limita zilnică a bazei de date este atinsă. Încercați după ora 10.' : `Conectarea nu a reușit: ${e.message}`);
    process.exit(1);
  }
}

const utilizatori = await colectie('utilizatori_sistem');
const existente = new Set((await colectie('autentificare')).map(d => d.id));
const vechi = arg.has('--sterge-pin') ? [] : await colectie('utilizatori'); // colecția veche nu mai este accesibilă prin reguli
console.log(`Proiect: ${proiect}. Utilizatori: ${utilizatori.length}. Conturi deja create: ${existente.size}.`);
if (vechi.length) console.log(`Colecția veche "utilizatori" are ${vechi.length} înregistrări; acestea nu se migrează.`);

if (arg.has('--sterge-pin')) {
  const fara = utilizatori.filter(u => u.campuri.pin && !text(u.campuri.uidCont));
  if (fara.length) { console.log(`OPRIT: ${fara.length} utilizatori nu au încă un cont: ${fara.map(u => u.id).join(', ')}`); process.exit(1); }
  const cuPin = utilizatori.filter(u => u.campuri.pin);
  for (const u of cuPin) await executa([{ update: { name: `${radacina}/utilizatori_sistem/${u.id}`, fields: {} }, updateMask: { fieldPaths: ['pin'] }, currentDocument: { exists: true } }]);
  console.log(`PIN-uri șterse din baza de date: ${cuPin.length}.`);
  process.exit(0);
}

const perCheie = new Map();
for (const u of utilizatori) {
  const cheie = (text(u.campuri.username) || u.id).toLowerCase().normalize('NFD').replace(/\p{Mn}+/gu, '');
  perCheie.set(cheie, [...(perCheie.get(cheie) ?? []), u]);
}
let probleme = 0, create = 0;
for (const [cheie, lista] of perCheie) {
  const problema = lista.length > 1 ? `apare de ${lista.length} ori`
    : /[\s/]/.test(cheie) ? 'numele conține spații sau /'
    : !text(lista[0].campuri.pin) && !existente.has(cheie) ? 'nu are PIN'
    : '';
  if (problema) { probleme++; console.log(`  ATENȚIE ${cheie}: ${problema}, sărit`); continue; }
  if (existente.has(cheie)) { console.log(`  ${cheie}: are deja cont`); continue; }
  if (!arg.has('--creeaza')) { console.log(`  ${cheie}: se va crea contul`); continue; }
  const email = `u${randomBytes(10).toString('hex')}@conturi.fabrica.invalid`;
  const cont = await cere(`${auth}/v1/accounts:signUp?key=${cheieApi}`, { email, password: `fabrica-${text(lista[0].campuri.pin)}`, returnSecureToken: true });
  try {
    await executa([
      scrie(`conturi/${cont.localId}`, { utilizator: lista[0].id }),
      scrie(`autentificare/${cheie}`, { email }, { currentDocument: { exists: false } }),
      scrie(`utilizatori_sistem/${lista[0].id}`, { uidCont: cont.localId }, { currentDocument: { exists: true } }),
    ]);
  } catch (e) {
    await cere(`${auth}/v1/accounts:delete?key=${cheieApi}`, { idToken: cont.idToken });
    throw e;
  }
  create++;
  console.log(`  ${cheie}: cont creat`);
}
console.log(`Gata. Create: ${create}. De rezolvat: ${probleme}.`);
