import { ref, watch } from 'vue';

export function loadTabValue<T>(key: string, fallback: T, validate: (value: unknown) => value is T): T {
    try {
        const raw = sessionStorage.getItem(key);
        if (raw === null) return fallback;

        const parsed: unknown = JSON.parse(raw);
        return validate(parsed) ? parsed : fallback;
    } catch {
        return fallback;
    }
}

export function saveTabValue(key: string, value: unknown) {
    try {
        sessionStorage.setItem(key, JSON.stringify(value));
    } catch {
        // Browser dapat memblokir penyimpanan. Simulasi tetap berjalan di memori.
    }
}

export function isObject(value: unknown): value is Record<string, unknown> {
    return typeof value === 'object' && value !== null && !Array.isArray(value);
}

export function isPositiveId(value: unknown): value is number {
    return typeof value === 'number' && Number.isSafeInteger(value) && value >= 1;
}

export function isTimestamp(value: unknown): value is string {
    return typeof value === 'string' && Number.isFinite(Date.parse(value));
}

export function arrayOf<T>(isItem: (value: unknown) => value is T) {
    return (value: unknown): value is T[] => Array.isArray(value) && value.every(isItem);
}

export function tabRef<T>(key: string, fallback: T, validate: (value: unknown) => value is T) {
    const state = ref(loadTabValue(key, fallback, validate));
    watch(state, (value) => saveTabValue(key, value), { deep: true, flush: 'sync' });
    return state;
}
