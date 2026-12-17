import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, updateDoc, deleteDoc, collection, query, where, getDocs } from 'firebase/firestore';

const env = await initializeTestEnvironment({ projectId: 'demo-notes', firestore: { rules: readFileSync('firestore.rules', 'utf8') } });
const T = env.authenticatedContext('uidT', { email: 'adresse-de-thomas@exemple.fr' }).firestore();
const C = env.authenticatedContext('uidC', { email: 'adresse-de-cindy@exemple.fr' }).firestore();
const X = env.authenticatedContext('uidX', { email: 'inconnu@exemple.fr' }).firestore();
const A = env.unauthenticatedContext().firestore();
const note = (owner, partage) => ({ owner, partage, auteur: 'thomas', titre: 't', corbeille: 0, items: { i1: { t: 'a', f: false } } });
let ko = 0;
async function cas(nom, p) { try { await p(); console.log('OK   ' + nom); } catch (e) { ko++; console.log('FAIL ' + nom + ' : ' + e.message); } }

await cas('Thomas crée une note privée', () => assertSucceeds(setDoc(doc(T, 'notes/cadeaux'), note('uidT', false))));
await cas('Thomas crée une note partagée', () => assertSucceeds(setDoc(doc(T, 'notes/courses'), note('uidT', true))));
await cas('Thomas relit sa note privée', () => assertSucceeds(getDoc(doc(T, 'notes/cadeaux'))));
await cas('Cindy ne peut PAS lire la note privée', () => assertFails(getDoc(doc(C, 'notes/cadeaux'))));
await cas('Cindy ne peut PAS lister toutes les notes', () => assertFails(getDocs(collection(C, 'notes'))));
await cas('Cindy ne peut PAS lister les notes de Thomas', () => assertFails(getDocs(query(collection(C, 'notes'), where('owner', '==', 'uidT')))));
await cas('Cindy ne peut PAS rendre partagée une note privée', () => assertFails(updateDoc(doc(C, 'notes/cadeaux'), { partage: true })));
await cas('Cindy ne peut PAS modifier ni supprimer la note privée', async () => {
  await assertFails(updateDoc(doc(C, 'notes/cadeaux'), { titre: 'x' })); await assertFails(deleteDoc(doc(C, 'notes/cadeaux'))); });
await cas('Cindy liste les notes partagées, et elles seules', async () => {
  const s = await assertSucceeds(getDocs(query(collection(C, 'notes'), where('partage', '==', true))));
  if (s.docs.map(d => d.id).join() !== 'courses') throw new Error('reçu ' + s.docs.map(d => d.id)); });
await cas('Cindy coche un article de la note partagée', () => assertSucceeds(updateDoc(doc(C, 'notes/courses'), { 'items.i1.f': true })));
await cas('Cindy ne peut PAS rendre privée, jeter ou supprimer la note partagée', async () => {
  await assertFails(updateDoc(doc(C, 'notes/courses'), { partage: false }));
  await assertFails(updateDoc(doc(C, 'notes/courses'), { corbeille: 5 }));
  await assertFails(updateDoc(doc(C, 'notes/courses'), { owner: 'uidC' }));
  await assertFails(deleteDoc(doc(C, 'notes/courses'))); });
await cas('Cindy ne peut PAS créer une note au nom de Thomas', () => assertFails(setDoc(doc(C, 'notes/z'), note('uidT', true))));
await cas('Cindy liste ses propres notes', () => assertSucceeds(getDocs(query(collection(C, 'notes'), where('owner', '==', 'uidC')))));
await cas('Thomas arrête le partage : Cindy perd l’accès', async () => {
  await assertSucceeds(updateDoc(doc(T, 'notes/courses'), { partage: false }));
  await assertFails(getDoc(doc(C, 'notes/courses'))); });
await cas('Un inconnu ou un visiteur n’a accès à rien', async () => {
  await assertSucceeds(updateDoc(doc(T, 'notes/courses'), { partage: true }));
  for (const d of [X, A]) { await assertFails(getDoc(doc(d, 'notes/courses'))); await assertFails(setDoc(doc(d, 'notes/q'), note('uidX', true))); } });
await cas('Thomas supprime sa note', () => assertSucceeds(deleteDoc(doc(T, 'notes/cadeaux'))));
await env.cleanup();
console.log(ko ? ko + ' échec(s)' : 'TOUT EST BON');
process.exit(ko ? 1 : 0);
