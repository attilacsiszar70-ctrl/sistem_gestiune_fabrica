// Actualizările live din Firestore, prin biblioteca oficială Firebase: se transmit doar documentele modificate.
import { initializeApp } from 'firebase/app';
import { initializeFirestore, memoryLocalCache, memoryLruGarbageCollector, persistentLocalCache, persistentMultipleTabManager, clearIndexedDbPersistence, connectFirestoreEmulator, collection, onSnapshot, terminate } from 'firebase/firestore';
import { initializeAuth, indexedDBLocalPersistence, browserLocalPersistence, browserSessionPersistence, setPersistence, connectAuthEmulator, signInWithEmailAndPassword, signOut } from 'firebase/auth';

let app, auth, db, local;

// Cu „Ține-mă minte” datele rămân în browser până la deconectare: la reîncărcarea paginii se cer
// doar modificările, nu tot istoricul, iar limita zilnică de citiri este comună cu telefoanele.
const PASTREAZA = 'fabrica_pastreaza_datele';

// Legătura cu serverul: colecțiile care nu au primit răspuns de la server în timp util
const ASTEPTARE_MS = 12000;
const asteptari = new Map(), faraRaspuns = new Set();
let laSchimbareaStarii = () => {}, ultimaStare = true;
export function laStare(f) { laSchimbareaStarii = f; f(ultimaStare); }
function anunta() {
  const legat = faraRaspuns.size === 0;
  if (legat !== ultimaStare) laSchimbareaStarii(ultimaStare = legat);
}
function raspuns(colectie) {
  clearTimeout(asteptari.get(colectie)); asteptari.delete(colectie); faraRaspuns.delete(colectie); anunta();
}
function asteapta(colectie) {
  if (asteptari.has(colectie)) return;
  asteptari.set(colectie, setTimeout(() => { faraRaspuns.add(colectie); anunta(); }, ASTEPTARE_MS));
}

export function configureaza(projectId, apiKey, emulator) {
  local = emulator;
  app = initializeApp({ projectId, apiKey, authDomain: projectId + '.firebaseapp.com' }, emulator ? 'proba' : undefined);
  auth = initializeAuth(app, { persistence: [indexedDBLocalPersistence, browserLocalPersistence, browserSessionPersistence] });
  if (local) connectAuthEmulator(auth, 'http://127.0.0.1:9797', { disableWarnings: true });
}

function baza() {
  if (!db) {
    db = initializeFirestore(app, { localCache: localStorage.getItem(PASTREAZA)
      ? persistentLocalCache({ tabManager: persistentMultipleTabManager() })
      : memoryLocalCache({ garbageCollector: memoryLruGarbageCollector() }) });
    if (local) connectFirestoreEmulator(db, '127.0.0.1', 8787);
  }
  return db;
}

export function conecteaza(email, parola, tineMinte, gata) {
  if (tineMinte) localStorage.setItem(PASTREAZA, '1'); else localStorage.removeItem(PASTREAZA);
  setPersistence(auth, tineMinte ? indexedDBLocalPersistence : browserSessionPersistence)
    .then(() => signInWithEmailAndPassword(auth, email, parola))
    .then(() => gata(''), e => gata(e.code || String(e)));
}

export function uidPastrat(gata) {
  auth.authStateReady().then(() => gata(auth.currentUser ? auth.currentUser.uid : ''), () => gata(''));
}

export function deconecteaza() {
  // Datele fabricii nu rămân în browser după deconectare
  localStorage.removeItem(PASTREAZA);
  const veche = db;
  db = undefined;
  signOut(auth).catch(() => {});
  if (veche) terminate(veche).then(() => clearIndexedDbPersistence(veche)).catch(() => {});
}

export function asculta(colectie, peSchimbari, peEroare) {
  let primul = true;
  asteapta(colectie);
  const opreste = onSnapshot(collection(baza(), colectie), { includeMetadataChanges: true }, s => {
    if (s.metadata.fromCache) asteapta(colectie); else raspuns(colectie);
    // Fără răspuns de la server, „gol” nu înseamnă că nu există date
    if (primul && s.metadata.fromCache && s.empty) return;
    const schimbari = s.docChanges();
    if (!primul && !schimbari.length) return;
    primul = false;
    // Valorile sunt luate în formatul cu tipuri (întreg / zecimal), pe care JavaScript l-ar pierde
    peSchimbari(JSON.stringify(schimbari.map(({ type, doc }) => type === 'removed'
      ? { id: doc.id }
      : { id: doc.id, fields: doc._document.data.value.mapValue.fields || {} })));
  }, e => { raspuns(colectie); peEroare(e.code || String(e)); });
  return () => { opreste(); raspuns(colectie); };
}

export function opreste(ascultare) { ascultare(); }
