import { computed, onMounted, onUnmounted, readonly, ref, watch } from 'vue';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { fetchBook, libraryRequest, rememberBookForLibrary } from '@/service/digipusApi';

interface Loan {
    id: number;
    bookId: string;
    title: string;
    dueAt: string;
    returnedAt: string | null;
    extended: boolean;
}

interface QueueItem {
    bookId: string;
    title: string;
    position: number;
    claimUntil: string | null;
}

interface Policy {
    durationDays: number;
    alternateDays: number | null;
    maxBooks: number;
    extensionEnabled: boolean;
    extensionFee: number;
}

interface Stock {
    active: number;
    reserved: number;
    free: number;
    position: number;
    queueCount: number;
    hasTurn: boolean;
    alreadyBorrowed: boolean;
    available: boolean;
}

type ExtensionEligibility = { allowed: true; dueAt: string } | { allowed: false; reason: string };

const { memberId, signedIn, isStaff, session } = useDemoAuth();
const loanRecords = ref<Loan[]>([]);
const queueItems = ref<QueueItem[]>([]);
const policy = ref<Policy | null>(null);
const stock = ref<Record<string, Stock>>({});
const libraryError = ref('');
const libraryLoading = ref(false);
const now = ref(Date.now());
const knownTitles = new Set<string>();
const trackedTitles = new Map<string, number>();

let consumers = 0;
let timer: number | undefined;
let running: Promise<void> | undefined;
let ownerVersion = 0;
let membersWrite = false;

const borrowingPolicy = computed(() => ({
    durationDays: policy.value?.durationDays ?? 0,
    durationOptions: policy.value ? [policy.value.durationDays, policy.value.alternateDays]
        .filter((days): days is number => days !== null) : [],
    maxBooks: policy.value?.maxBooks ?? 0
}));
const extensionFee = computed(() => policy.value?.extensionFee ?? 0);
const activeLoans = computed(() => loanRecords.value.filter((loan) =>
    loan.returnedAt === null && Date.parse(loan.dueAt) > now.value));
const borrowedBookIds = computed(() => activeLoans.value.map((loan) => loan.bookId));
const availableQueueTurns = computed(() => queueItems.value.flatMap((turn) =>
    turn.claimUntil && Date.parse(turn.claimUntil) > now.value ? [{ ...turn, claimUntil: turn.claimUntil }] : []));
const loanHistory = computed(() => loanRecords.value.filter((loan) =>
    loan.returnedAt !== null || Date.parse(loan.dueAt) <= now.value).map((loan) => ({
        ...loan,
        endedAt: loan.returnedAt ?? loan.dueAt,
        status: loan.returnedAt === null ? 'Kedaluwarsa' : 'Dikembalikan'
    })));

function bookPath(id: string) {
    return '/api/member/books/' + encodeURIComponent(id);
}

async function loadStock(id: string, version = ownerVersion) {
    const role = session.value?.role;
    if (!role) return;
    const path = role === 'staff' ? '/api/staff/books/' + encodeURIComponent(id) : bookPath(id);
    const result = await libraryRequest<Stock>(path + '/stock');
    if (version === ownerVersion) stock.value[id] = result;
}

function watchBookStock(id: string) {
    trackedTitles.set(id, (trackedTitles.get(id) ?? 0) + 1);
    void loadStock(id).catch((cause: unknown) => {
        libraryError.value = errorMessage(cause);
    });
    return () => {
        const count = trackedTitles.get(id) ?? 0;
        if (count > 1) trackedTitles.set(id, count - 1);
        else trackedTitles.delete(id);
    };
}

function errorMessage(cause: unknown) {
    return cause instanceof Error ? cause.message : 'Data peminjaman gagal dimuat. Coba lagi.';
}

async function cacheBook(id: string) {
    if (knownTitles.has(id)) return;
    try {
        rememberBookForLibrary(await fetchBook(id));
        knownTitles.add(id);
    } catch {
        // Arsip tetap memakai judul yang tersedia di riwayat.
    }
}

function refreshLibrary(): Promise<void> {
    if (!session.value || membersWrite) return Promise.resolve();
    if (running) return running;
    const version = ownerVersion;
    const role = session.value.role;
    libraryLoading.value = true;
    running = (async () => {
        try {
            const nextPolicy = await libraryRequest<Policy>('/api/' + role + '/policy');
            if (version !== ownerVersion) return;
            policy.value = nextPolicy;
            await Promise.all([...trackedTitles.keys()].map((id) => loadStock(id, version)));
            if (role === 'member') {
                const [loans, queue] = await Promise.all([
                    libraryRequest<Loan[]>('/api/member/loans'),
                    libraryRequest<QueueItem[]>('/api/member/queue')
                ]);
                if (version !== ownerVersion) return;
                loanRecords.value = loans;
                queueItems.value = queue;
                await Promise.all([...new Set([...loans, ...queue].map((item) => item.bookId))].map(cacheBook));
            }
            if (version === ownerVersion) libraryError.value = '';
        } catch (cause) {
            if (version === ownerVersion) libraryError.value = errorMessage(cause);
        } finally {
            libraryLoading.value = false;
            running = undefined;
            if (version !== ownerVersion && consumers) void refreshLibrary();
        }
    })();
    return running;
}

watch(() => session.value && session.value.role + ':' + session.value.email, () => {
    ownerVersion++;
    loanRecords.value = [];
    queueItems.value = [];
    policy.value = null;
    stock.value = {};
    libraryError.value = '';
    if (consumers) void refreshLibrary();
});

export const LOAN_CHANGED_EVENT = 'digipus:loan-changed';

function notifyLoanChanged(bookId: string) {
    try {
        localStorage.setItem(LOAN_CHANGED_EVENT, JSON.stringify({ bookId, time: Date.now() }));
    } catch {
        // Pembaca tetap memeriksa akses ke server secara berkala.
    }
}

async function mutate(path: string, method: 'POST' | 'PUT' | 'DELETE', body?: object, afterSuccess?: () => void) {
    if (membersWrite) return false;
    membersWrite = true;
    const version = ownerVersion;
    try {
        await running;
        if (version !== ownerVersion) return false;
        await libraryRequest<unknown>(path, method, body);
        if (version !== ownerVersion) return false;
        afterSuccess?.();
        return true;
    } catch (cause) {
        if (version === ownerVersion) libraryError.value = errorMessage(cause);
        return false;
    } finally {
        membersWrite = false;
        const failure = libraryError.value;
        await refreshLibrary();
        if (failure && version === ownerVersion) libraryError.value = failure;
    }
}

function getBookQueueState(bookId: string) {
    const data = stock.value[bookId];
    const ownQueue = queueItems.value.find((item) => item.bookId === bookId);
    return {
        loaded: Boolean(data),
        count: data?.queueCount ?? 0,
        position: data?.position || ownQueue?.position || 0,
        activeCount: data?.active ?? 0,
        reservedCount: data?.reserved ?? 0,
        freeCopies: data?.free ?? 0,
        heldByMember: data?.alreadyBorrowed ?? borrowedBookIds.value.includes(bookId),
        hasTurn: data?.hasTurn ?? false,
        heldByAnotherMember: Boolean(data && !data.hasTurn && data.free === 0 && data.active > 0),
        reservedForAnotherMember: Boolean(data && !data.hasTurn && data.free === 0 && data.reserved > 0),
        canJoin: Boolean(signedIn.value && data?.available && data.free === 0 &&
            data.position === 0 && !data.alreadyBorrowed)
    };
}

function getExtensionEligibility(loanId: number): ExtensionEligibility {
    const loan = activeLoans.value.find((item) => item.id === loanId);
    if (!loan || !policy.value?.extensionEnabled || loan.extended) {
        return { allowed: false, reason: 'Pinjaman ini tidak dapat diperpanjang.' };
    }
    const current = stock.value[loan.bookId];
    if (!current) return { allowed: false, reason: 'Memeriksa ketersediaan perpanjangan.' };
    if (current.queueCount > 0) return { allowed: false, reason: 'Buku sedang diantre.' };
    const remaining = Date.parse(loan.dueAt) - now.value;
    if (remaining > 86_400_000 || remaining < 3_600_000) {
        return { allowed: false, reason: 'Perpanjangan dibuka 24 hingga 1 jam sebelum jatuh tempo.' };
    }
    return { allowed: true, dueAt: new Date(Date.parse(loan.dueAt) + 86_400_000).toISOString() };
}

export function useDemoLibrary() {
    onMounted(() => {
        consumers++;
        if (consumers === 1) {
            void refreshLibrary();
            window.addEventListener('focus', refreshLibrary);
            timer = window.setInterval(() => {
                now.value = Date.now();
                if (document.visibilityState === 'visible') void refreshLibrary();
            }, 15_000);
        }
    });
    onUnmounted(() => {
        if (--consumers === 0) {
            window.removeEventListener('focus', refreshLibrary);
            window.clearInterval(timer);
        }
    });
    return {
        signedIn, isStaff, currentMemberId: memberId,
        loans: readonly(activeLoans), loanHistory: readonly(loanHistory),
        queueItems: readonly(queueItems), availableQueueTurns: readonly(availableQueueTurns),
        borrowedBookIds, borrowingPolicy, extensionFee, libraryError: readonly(libraryError),
        libraryLoading: readonly(libraryLoading), refreshLibrary, watchBookStock, getBookQueueState,
        borrowBook: (id: string, durationDays: number) => mutate(bookPath(id) + '/loan', 'POST', { durationDays }),
        returnBook: (id: string) => {
            const loan = activeLoans.value.find((item) => item.bookId === id);
            return loan
                ? mutate('/api/member/loans/' + loan.id + '/return', 'POST', undefined, () => notifyLoanChanged(id))
                : Promise.resolve(false);
        },
        joinQueue: (id: string) => mutate(bookPath(id) + '/queue', 'POST'),
        leaveQueue: (id: string) => mutate(bookPath(id) + '/queue', 'DELETE'),
        getExtensionEligibility,
        confirmDemoExtensionPayment: async (id: number): Promise<ExtensionEligibility> => {
            const result = getExtensionEligibility(id);
            if (!result.allowed) return result;
            const ok = await mutate('/api/member/loans/' + id + '/demo-extension', 'POST', { expectedFee: extensionFee.value });
            return ok ? result : { allowed: false, reason: libraryError.value || 'Perpanjangan ditolak oleh server.' };
        },
        updateBorrowingPolicy: (durationDays: number, maxBooks: number, alternateDays?: number) =>
            policy.value ? mutate('/api/staff/policy', 'PUT', {
                durationDays, maxBooks, alternateDays: alternateDays ?? null,
                extensionEnabled: policy.value.extensionEnabled, extensionFee: policy.value.extensionFee
            }) : Promise.resolve(false)
    };
}
