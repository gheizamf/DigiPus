<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { RouterLink, useRoute } from 'vue-router';
import Button from 'primevue/button';
import { ApiError, fetchBook, fetchReaderInfo } from '@/service/digipusApi';
import type { Book } from '@/data/books';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { LOAN_CHANGED_EVENT } from '@/composables/useDemoLibrary';
import { useReadingProgress } from '@/composables/useReadingProgress';

const route = useRoute();
const { memberId } = useDemoAuth();
const { progress, setPage } = useReadingProgress();
const book = ref<Book>();
const pageCount = ref(0);
const selectedPage = ref<number>();
const loading = ref(false);
const saving = ref(false);
const access = ref<'checking' | 'allowed' | 'denied' | 'unavailable'>('checking');
const error = ref('');
const imageError = ref(false);
const page = computed(() => Math.max(1, Math.min(pageCount.value,
    selectedPage.value ?? (book.value ? progress.value[book.value.id]?.page : 1) ?? 1)));
const pageUrl = computed(() => book.value && access.value === 'allowed'
    ? '/api/books/' + encodeURIComponent(book.value.id) + '/reader/pages/' + page.value : '');

let recheckAccess: (() => Promise<void>) | undefined;

const isAccessDenied = () => access.value === 'denied';

function denyAccess() {
    access.value = 'denied';
    pageCount.value = 0;
    error.value = 'Pinjaman sudah tidak aktif atau sesi telah berakhir. Periksa Rak Saya.';
}

watch([() => route.params.id, memberId], async ([id, owner], _, onCleanup) => {
    book.value = undefined;
    pageCount.value = 0;
    selectedPage.value = undefined;
    saving.value = false;
    access.value = 'checking';
    error.value = '';
    loading.value = false;
    if (typeof id !== 'string' || !owner) return;

    const scope = new AbortController();
    let request: AbortController | undefined;

    async function checkAccess(interrupt = false) {
        if (scope.signal.aborted || isAccessDenied()) return;
        if (request && !interrupt) return;
        request?.abort();
        const current = new AbortController();
        request = current;
        try {
            const reader = await fetchReaderInfo(id as string, AbortSignal.any([
                scope.signal, current.signal, AbortSignal.timeout(8000)
            ]));
            if (current.signal.aborted || scope.signal.aborted || isAccessDenied()) return;
            pageCount.value = reader.pageCount;
            access.value = 'allowed';
            error.value = '';
        } catch (cause) {
            if (current.signal.aborted || scope.signal.aborted) return;
            if (cause instanceof ApiError && (cause.status === 401 || cause.status === 403)) {
                denyAccess();
            } else {
                access.value = 'unavailable';
                error.value = cause instanceof ApiError && cause.status === 404
                    ? 'PDF untuk buku ini belum tersedia.'
                    : 'Akses baca belum bisa diperiksa. Coba lagi.';
            }
        } finally {
            if (request === current) request = undefined;
        }
    }

    recheckAccess = () => checkAccess(true);
    const refresh = () => { void checkAccess(); };
    const checkOnVisible = () => {
        if (document.visibilityState === 'visible') refresh();
    };
    const loanChanged = (event: StorageEvent) => {
        if (event.key !== LOAN_CHANGED_EVENT || !event.newValue) return;
        try {
            const signal = JSON.parse(event.newValue);
            if (signal?.bookId === id && !isAccessDenied()) {
                access.value = 'checking';
                void checkAccess(true);
            }
        } catch {
            // Abaikan pesan penyimpanan yang tidak valid.
        }
    };
    const timer = window.setInterval(checkOnVisible, 10_000);
    window.addEventListener('focus', refresh);
    window.addEventListener('pageshow', refresh);
    window.addEventListener('storage', loanChanged);
    document.addEventListener('visibilitychange', checkOnVisible);
    onCleanup(() => {
        scope.abort();
        request?.abort();
        recheckAccess = undefined;
        window.clearInterval(timer);
        window.removeEventListener('focus', refresh);
        window.removeEventListener('pageshow', refresh);
        window.removeEventListener('storage', loanChanged);
        document.removeEventListener('visibilitychange', checkOnVisible);
    });

    loading.value = true;
    try {
        const [metadata] = await Promise.all([fetchBook(id), checkAccess()]);
        if (!scope.signal.aborted) book.value = metadata;
    } catch {
        if (!scope.signal.aborted && !isAccessDenied()) {
            error.value = 'Detail buku gagal dimuat. Buka kembali buku dari Rak Saya.';
        }
    } finally {
        if (!scope.signal.aborted) loading.value = false;
    }
}, { immediate: true });

watch(pageUrl, () => { imageError.value = false; });

function handleImageError() {
    if (access.value !== 'allowed') return;
    imageError.value = true;
    void recheckAccess?.();
}

async function movePage(delta: number) {
    if (!book.value || access.value !== 'allowed' || saving.value) return;
    const currentBook = book.value;
    const owner = memberId.value;
    const nextPage = page.value + delta;
    saving.value = true;
    error.value = '';
    try {
        await setPage(currentBook.id, nextPage, pageCount.value);
        if (memberId.value === owner && book.value === currentBook && access.value === 'allowed') {
            selectedPage.value = nextPage;
        }
    } catch (cause) {
        if (memberId.value !== owner || book.value !== currentBook) return;
        if (cause instanceof ApiError && (cause.status === 401 || cause.status === 403)) {
            denyAccess();
        } else {
            error.value = 'Halaman belum dapat dibuka. Coba lagi.';
        }
    } finally {
        if (book.value === currentBook) saving.value = false;
    }
}
</script>

<template>
    <section class="mx-auto grid max-w-4xl gap-4" aria-labelledby="reader-heading">
        <RouterLink :to="{ name: 'my-shelf' }" class="justify-self-start underline">Kembali ke Rak Saya</RouterLink>
        <article class="card">
            <h1 id="reader-heading" class="text-3xl font-semibold">{{ book?.title ?? 'Baca Buku' }}</h1>
            <p v-if="memberId && (loading || access === 'checking')" role="status">Memeriksa akses baca…</p>
            <p v-if="!memberId">Masuk sebagai anggota dengan pinjaman aktif untuk membaca.</p>
            <p v-if="error" role="alert">{{ error }}</p>
            <Button v-if="access === 'unavailable' && book" label="Periksa lagi" outlined @click="recheckAccess?.()" />
            <template v-if="book && pageUrl">
                <p>{{ book.author }}</p>
                <p v-if="imageError" role="alert">Gambar halaman gagal dimuat. Buka kembali buku dari Rak Saya.</p>
                <img v-else :key="pageUrl" :src="pageUrl" :alt="'Halaman ' + page + ' dari ' + book.title"
                    class="mx-auto block max-w-full rounded" @error="handleImageError" />
                <nav class="mt-4 flex flex-wrap items-center justify-between gap-3" aria-label="Navigasi halaman buku">
                    <Button label="Sebelumnya" severity="secondary" outlined :disabled="saving || page <= 1" @click="movePage(-1)" />
                    <span role="status">Halaman {{ page }} dari {{ pageCount }}</span>
                    <Button label="Berikutnya" :disabled="saving || page >= pageCount" @click="movePage(1)" />
                </nav>
            </template>
        </article>
    </section>
</template>
