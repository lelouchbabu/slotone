/**
 * Tiny in-memory TTL cache with stale-on-error support.
 * Entries are per-process; the API stays stateless apart from Cravebox tokens
 * (which are written to disk and are optional).
 */
export class TtlCache {
  constructor() {
    this.entries = new Map();
  }

  get(key) {
    const entry = this.entries.get(key);
    if (!entry) return null;
    return entry;
  }

  set(key, value, ttlMs) {
    this.entries.set(key, { value, expiresAt: Date.now() + ttlMs });
  }

  /**
   * Returns { value, stale } or null.
   * Fresh entries return stale=false; expired entries return stale=true so the
   * caller can decide to serve last-known-good data if upstream fails.
   */
  peek(key) {
    const entry = this.entries.get(key);
    if (!entry) return null;
    return { value: entry.value, stale: entry.expiresAt <= Date.now() };
  }

  delete(key) {
    this.entries.delete(key);
  }

  clear() {
    this.entries.clear();
  }
}

export const cache = new TtlCache();
