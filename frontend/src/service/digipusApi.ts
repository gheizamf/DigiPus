import { rememberCatalogBook } from '@/data/books';
import type { Book, BookInput } from '@/data/books';

export { rememberCatalogBook as rememberBookForLibrary };

export async function libraryRequest<T>(path: string, method = 'GET', body?: object): Promise<T> {
    const headers = method === 'GET' ? new Headers() : await csrfHeaders();
    if (body !== undefined) headers.set('Content-Type', 'application/json');
    const response = await request(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    if (response.status === 204) return undefined as T;
    return readJson<T>(response);
}

type ApiRole = 'MEMBER' | 'STAFF';

export interface ApiProfile {
    email: string;
    name: string;
    role: ApiRole;
    verified: boolean;
}

interface CsrfResponse {
    headerName: string;
    token: string;
}

type ApiBook = Omit<Book, 'isbn'> & { isbn?: string | null };

interface CatalogResponse {
    items: ApiBook[];
    page: number;
    size: number;
    hasNext: boolean;
}

export class ApiError extends Error {
    constructor(public readonly status: number, message: string) {
        super(message);
    }
}

async function request(path: string, options: RequestInit = {}): Promise<Response> {
    const headers = new Headers(options.headers);
    headers.set('Accept', 'application/json');

    let response: Response;

    try {
        response = await fetch(path, {
            ...options,
            headers,
            credentials: 'same-origin',
            cache: 'no-store'
        });
    } catch (error) {
        if (options.signal?.aborted) throw error;
        throw new ApiError(0, 'Tidak bisa terhubung ke API DigiPus.');
    }

    if (!response.ok) {
        const message = response.status >= 500
            ? 'API DigiPus belum siap. Pastikan Spring Boot dan PostgreSQL berjalan.'
            : 'Permintaan ke API tidak berhasil.';
        const body = await response.json().catch(() => null) as { message?: unknown } | null;
        throw new ApiError(response.status,
            response.status < 500 && typeof body?.message === 'string' ? body.message : message
        );
    }

    return response;
}

async function readJson<T>(response: Response): Promise<T> {
    if (!response.headers.get('content-type')?.includes('application/json')) {
        throw new ApiError(0, 'Respons API tidak valid. Periksa konfigurasi proxy Vite.');
    }

    return response.json() as Promise<T>;
}

export async function csrfHeaders(): Promise<Headers> {
    const token = await readJson<CsrfResponse>(await request('/api/session/csrf'));

    if (!token.headerName || !token.token) {
        throw new ApiError(0, 'Token sesi dari server tidak valid.');
    }

    return new Headers({ [token.headerName]: token.token });
}

export async function login(email: string, password: string): Promise<void> {
    const headers = await csrfHeaders();

    const response = await request('/api/session/login', {
        method: 'POST',
        headers,
        body: new URLSearchParams({ username: email, password })
    });

    if (response.status !== 204) throw new ApiError(0, 'Respons login tidak valid.');
}

export async function logout(): Promise<void> {
    const response = await request('/api/session/logout', {
        method: 'POST',
        headers: await csrfHeaders()
    });

    if (response.status !== 204) throw new ApiError(0, 'Respons logout tidak valid.');
}

export async function fetchProfile(): Promise<ApiProfile> {
    const profile = await readJson<ApiProfile>(await request('/api/session/me'));

    if (typeof profile.email !== 'string' || typeof profile.name !== 'string' ||
        (profile.role !== 'MEMBER' && profile.role !== 'STAFF') ||
        typeof profile.verified !== 'boolean') {
        throw new ApiError(0, 'Profil dari server tidak valid.');
    }

    return profile;
}

function toBook(book: ApiBook): Book {
    return { ...book, isbn: book.isbn ?? undefined };
}

export async function fetchCatalog(
    q: string,
    category: string,
    page: number,
    signal?: AbortSignal
) {
    const query = new URLSearchParams({ q, category, page: String(page), size: '12' });
    const response = await request('/api/books?' + query.toString(), { signal });
    const result = await readJson<CatalogResponse>(response);
    return { ...result, items: result.items.map(toBook) };
}

export async function fetchReaderInfo(id: string, signal?: AbortSignal): Promise<{ pageCount: number }> {
    const response = await request('/api/books/' + encodeURIComponent(id) + '/reader', { signal });
    return readJson<{ pageCount: number }>(response);
}

export async function fetchBook(id: string): Promise<Book> {
    const response = await request('/api/books/' + encodeURIComponent(id));
    return toBook(await readJson<ApiBook>(response));
}


export async function fetchStaffBooks(signal?: AbortSignal): Promise<Book[]> {
    const response = await request('/api/staff/books', { signal });
    const result = await readJson<ApiBook[]>(response);
    return result.map(toBook);
}

export async function saveStaffBook(input: BookInput, id: string | null): Promise<string> {
    const headers = await csrfHeaders();
    headers.set('Content-Type', 'application/json');
    const response = await request(id === null ? '/api/staff/books' : '/api/staff/books/' + encodeURIComponent(id), {
        method: id === null ? 'POST' : 'PUT',
        headers,
        body: JSON.stringify(input)
    });

    if (id !== null) {
        if (response.status !== 204) throw new ApiError(0, 'Respons perubahan buku tidak valid.');
        return id;
    }

    const created = await readJson<{ id: string }>(response);
    if (response.status !== 201 || typeof created.id !== 'string' || !created.id) {
        throw new ApiError(0, 'Respons penambahan buku tidak valid.');
    }
    return created.id;
}

export function bookCoverUrl(id: string): string {
    return '/api/books/' + encodeURIComponent(id) + '/cover';
}

async function postAccount(path: string, body: Record<string, string>): Promise<void> {
    const headers = await csrfHeaders();
    headers.set('Content-Type', 'application/json');
    try {
        await request(path, { method: 'POST', headers, body: JSON.stringify(body) });
    } catch (error) {
        if (error instanceof ApiError && error.status === 503) {
            throw new ApiError(503, 'Email belum bisa dikirim. Coba lagi atau hubungi petugas.');
        }
        throw error;
    }
}

export function registerMember(email: string): Promise<void> {
    return postAccount('/api/accounts/register', { email });
}

export function verifyMember(token: string, name: string, password: string): Promise<void> {
    return postAccount('/api/accounts/verify', { token, name, password });
}

export async function uploadBookCover(id: string, cover: File): Promise<void> {
    const body = new FormData();
    body.append('cover', cover);
    await request('/api/staff/books/' + encodeURIComponent(id) + '/cover', {
        method: 'PUT', headers: await csrfHeaders(), body
    });
}

export interface StaffActivityDay {
    date: string;
    borrowed: number;
    returned: number;
    joined: number;
    ready: number;
}

export interface StaffRecentLoan {
    id: string;
    title: string;
    memberName: string;
    startedAt: string;
    dueAt: string;
    status: 'ACTIVE' | 'RETURNED' | 'EXPIRED';
}

export interface StaffSummary {
    titles: number;
    copies: number;
    activeLoans: number;
    queueEntries: number;
    missingCovers: number;
    activity: StaffActivityDay[];
    recentLoans: StaffRecentLoan[];
    topTitles: { bookId: string; title: string; date: string; total: number }[];
    categories: { category: string; total: number }[];
}

export async function fetchStaffDashboard(days = 7, signal?: AbortSignal): Promise<StaffSummary> {
    return readJson<StaffSummary>(await request('/api/staff/dashboard?days=' + days, { signal }));
}

export interface StaffLoansPage {
    items: StaffRecentLoan[];
    total: number;
    size: number;
}

export async function fetchStaffLoans(q: string, status: string, page: number, signal?: AbortSignal) {
    const query = new URLSearchParams({ q, status, page: String(page) });
    return readJson<StaffLoansPage>(await request('/api/staff/loans?' + query, { signal }));
}

export async function uploadStaffPdf(id: string, file: File) {
    const body = new FormData();
    body.append('file', file);
    await request('/api/staff/books/' + encodeURIComponent(id) + '/pdf', {
        method: 'POST', headers: await csrfHeaders(), body
    });
}

export async function archiveStaffBook(id: string): Promise<void> {
    const response = await request('/api/staff/books/' + encodeURIComponent(id), {
        method: 'DELETE',
        headers: await csrfHeaders()
    });
    if (response.status !== 204) throw new ApiError(0, 'Respons pengarsipan tidak valid.');
}
