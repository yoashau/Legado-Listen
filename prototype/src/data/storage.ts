import { useEffect, useState } from 'react';

let database: Promise<IDBDatabase> | undefined;

function openDatabase() {
  database ??= new Promise((resolve, reject) => {
    const request = indexedDB.open('legado-reader', 1);
    request.onupgradeneeded = () => request.result.createObjectStore('data');
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
  return database;
}

export async function readStored<T>(key: string): Promise<T | undefined> {
  const db = await openDatabase();
  return new Promise((resolve, reject) => {
    const request = db.transaction('data').objectStore('data').get(key);
    request.onsuccess = () => resolve(request.result as T | undefined);
    request.onerror = () => reject(request.error);
  });
}

export async function writeStored(key: string, value: unknown): Promise<void> {
  const db = await openDatabase();
  return new Promise((resolve, reject) => {
    const transaction = db.transaction('data', 'readwrite');
    transaction.objectStore('data').put(value, key);
    transaction.oncomplete = () => resolve();
    transaction.onerror = () => reject(transaction.error);
    transaction.onabort = () => reject(transaction.error);
  });
}

export function readPreference<T>(key: string, fallback: T): T {
  try {
    const value = localStorage.getItem('legado:' + key);
    return value === null ? fallback : JSON.parse(value) as T;
  } catch {
    return fallback;
  }
}

export function writePreference(key: string, value: unknown) {
  try {
    localStorage.setItem('legado:' + key, JSON.stringify(value));
  } catch {
    // Local settings may be unavailable in private browsing.
  }
}

export function usePreference<T>(key: string, initial: () => T) {
  const [value, setValue] = useState(initial);
  useEffect(() => writePreference(key, value), [key, value]);
  return [value, setValue] as const;
}
