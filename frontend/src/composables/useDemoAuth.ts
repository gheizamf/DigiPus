import { computed, readonly, ref } from 'vue';
import { ApiError, fetchProfile, login, logout } from '@/service/digipusApi';

interface Session {
    name: string;
    email: string;
    role: 'member' | 'staff';
    verified: boolean;
}

type AuthResult = { ok: true } | { ok: false; message: string };

const session = ref<Session | null>(null);
const member = computed(() => session.value?.role === 'member' ? session.value : null);
const isStaff = computed(() => session.value?.role === 'staff');
const memberId = computed(() => member.value?.email ?? null);
const signedIn = computed(() => member.value !== null);
let restoring: Promise<AuthResult> | undefined;

function failure(error: unknown, fallback: string): AuthResult {
    return {
        ok: false,
        message: error instanceof ApiError && error.status === 0 ? error.message : fallback
    };
}

async function refreshSession(): Promise<AuthResult> {
    try {
        const profile = await fetchProfile();
        session.value = {
            name: profile.name,
            email: profile.email,
            role: profile.role === 'STAFF' ? 'staff' : 'member',
            verified: profile.verified
        };
        return { ok: true };
    } catch (error) {
        session.value = null;
        if (error instanceof ApiError && error.status === 401) return { ok: true };
        return failure(error, 'Sesi tidak dapat diperiksa. Pastikan backend berjalan.');
    }
}

function initializeSession() {
    restoring ??= refreshSession();
    return restoring;
}

async function signIn(email: string, password: string): Promise<AuthResult> {
    try {
        await login(email, password);
        const result = await refreshSession();
        if (!result.ok) return result;
        return session.value
            ? { ok: true }
            : { ok: false, message: 'Sesi belum terbentuk. Periksa cookie sesi dan profil backend demo.' };
    } catch (error) {
        if (error instanceof ApiError && error.status === 401) {
            return { ok: false, message: 'Email atau kata sandi tidak cocok, atau akun belum aktif.' };
        }
        if (error instanceof ApiError && error.status === 403) {
            return { ok: false, message: 'Token login ditolak. Coba kirim kembali formulir.' };
        }
        return failure(error, 'Login gagal. Pastikan Spring Boot dan PostgreSQL berjalan.');
    }
}

async function signOut(): Promise<AuthResult> {
    try {
        await logout();
        session.value = null;
        return { ok: true };
    } catch (error) {
        if (error instanceof ApiError && error.status === 401) {
            session.value = null;
            return { ok: true };
        }
        return failure(error, 'Sesi belum berhasil diakhiri. Coba keluar lagi.');
    }
}

export function useDemoAuth() {
    return {
        member: readonly(member),
        session: readonly(session),
        memberId,
        signedIn,
        isStaff,
        initializeSession,
        refreshSession,
        signIn,
        signOut
    };
}
