<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { RouterLink, useRoute, useRouter } from 'vue-router';
import Button from 'primevue/button';
import Tag from 'primevue/tag';
import BookReviewRoom from '@/components/BookReviewRoom.vue';
import BookCover from '@/components/BookCover.vue';
import Dialog from 'primevue/dialog';
import Select from 'primevue/select';
import { rememberCatalogBook } from '@/data/books';
import type { Book } from '@/data/books';
import { ApiError, fetchBook } from '@/service/digipusApi';
import { useDemoLibrary } from '@/composables/useDemoLibrary';

import { useSavedBooks } from '@/composables/useSavedBooks';
import { useDemoAuth } from '@/composables/useDemoAuth';

const route = useRoute();
const router = useRouter();
const { isStaff } = useDemoAuth();
const { savedIds, savedLoaded, savedError, toggleSaved } = useSavedBooks();

const {
    signedIn,
    currentMemberId,
    borrowedBookIds,
    borrowingPolicy,
    watchBookStock,
    libraryError,
    borrowBook,
    getBookQueueState,
    joinQueue,
    leaveQueue
} = useDemoLibrary();

const feedback = ref('');
const loadingBook = ref(false);
const bookError = ref('');
const book = ref<Book | null>(null);
const refresh = ref(0);
const reloadBook = () => { refresh.value++; };
onMounted(() => window.addEventListener('focus', reloadBook));
onUnmounted(() => window.removeEventListener('focus', reloadBook));

watch([() => route.params.id, refresh], async ([id], previous, onCleanup) => {
    if (typeof id !== 'string') return;
    let cancelled = false;
    onCleanup(() => { cancelled = true; });
    if (previous?.[0] !== id) book.value = null;
    loadingBook.value = !book.value;
    bookError.value = '';
    try {
        const result = await fetchBook(id);
        if (!cancelled) {
            rememberCatalogBook(result);
            book.value = result;
        }
    } catch (cause) {
        if (!cancelled) {
            book.value = null;
            bookError.value = cause instanceof ApiError && cause.status === 404
                ? 'Buku sudah tidak tersedia di katalog.'
                : 'Detail gagal dimuat. Periksa koneksi API atau coba lagi.';
        }
    } finally {
        if (!cancelled) loadingBook.value = false;
    }
}, { immediate: true });
watch([() => book.value?.id, signedIn], ([id, active], _, onCleanup) => {
    if (id && active) onCleanup(watchBookStock(id));
}, { immediate: true });
const showConfirmation = ref(false);
const selectedDuration = ref<number | null>(null);

const isSaved = computed(() => book.value ? savedIds.value.includes(book.value.id) : false);

const durationChoices = computed(() => borrowingPolicy.value.durationOptions);

watch(durationChoices, (options) => {
    if (selectedDuration.value === null || !options.includes(selectedDuration.value)) {
        selectedDuration.value = options[0] ?? null;
    }
}, { immediate: true });

const queue = computed(() =>
    book.value ? getBookQueueState(book.value.id) : null
);

const limitReached = computed(() =>
    signedIn.value && borrowingPolicy.value.maxBooks > 0 &&
    borrowedBookIds.value.length >= borrowingPolicy.value.maxBooks
);

const canBorrow = computed(() =>
    signedIn.value &&
    book.value?.available === true &&
    queue.value?.loaded === true &&
    durationChoices.value.length > 0 &&
    !queue.value.heldByMember &&
    !queue.value.heldByAnotherMember &&
    !queue.value.reservedForAnotherMember &&
    !limitReached.value
);

const availability = computed(() => {
    if (!book.value?.available) {
        return { label: 'Tidak tersedia', severity: 'secondary' as const };
    }

    if (queue.value?.heldByMember) {
        return { label: 'Sedang kamu pinjam', severity: 'info' as const };
    }

    if (queue.value?.heldByAnotherMember) {
        return { label: 'Sedang dipinjam', severity: 'warn' as const };
    }

    if (queue.value?.reservedForAnotherMember) {
        return { label: 'Menunggu giliran antrean', severity: 'warn' as const };
    }

    if (queue.value?.hasTurn) {
        return { label: 'Giliranmu untuk meminjam', severity: 'success' as const };
    }

    return { label: 'Tersedia', severity: 'success' as const };
});

watch([() => route.params.id, currentMemberId], () => {
    feedback.value = '';
    showConfirmation.value = false;
});

watch(canBorrow, (allowed) => {
    if (!allowed) {
        showConfirmation.value = false;
    }
});

async function changeSaved() {
    if (!book.value || !signedIn.value) return;

    const result = await toggleSaved(book.value.id)
    if (result === null) return;
    feedback.value = result
        ? 'Buku disimpan ke Rak Saya.'
        : 'Buku dihapus dari daftar tersimpan.';
}

watch([() => route.query.tindakan, signedIn, book, canBorrow, savedLoaded], async ([action, active, currentBook, ready, savesReady]) => {
    if (!active || !currentBook || (action !== 'simpan' && action !== 'pinjam')) return;

    if (action === 'simpan' && !savesReady) return;
    if (action === 'simpan' && !savedIds.value.includes(currentBook.id)) {
        const saved = await toggleSaved(currentBook.id);
        if (saved) feedback.value = 'Buku disimpan ke Rak Saya.';
    }

    if (action === 'pinjam' && !ready && !queue.value?.loaded) return;
    if (action === 'pinjam' && ready) {
        showConfirmation.value = true;
    }

    const query = { ...route.query };
    delete query.tindakan;
    void router.replace({ query });
}, { immediate: true });

async function confirmBorrowing() {
    const currentBook = book.value;

    if (!currentBook) {
        return;
    }

    const borrowed = selectedDuration.value !== null && await borrowBook(currentBook.id, selectedDuration.value);
    showConfirmation.value = false;
    feedback.value = borrowed
        ? 'Peminjaman berhasil. Buku tersedia di Rak Saya.'
        : 'Buku belum bisa dipinjam. Periksa ketersediaan, antrean, dan kuotamu.';
}

async function joinCurrentQueue() {
    if (book.value) {
        feedback.value = await joinQueue(book.value.id)
            ? 'Kamu berhasil masuk antrean.'
            : 'Kamu belum bisa masuk antrean untuk buku ini.';
    }
}

async function leaveCurrentQueue() {
    if (book.value) {
        feedback.value = await leaveQueue(book.value.id)
            ? 'Kamu sudah keluar dari antrean.'
            : 'Kamu tidak tercatat di antrean buku ini.';
    }
}

const durationOptions = computed(() =>
    durationChoices.value.map((days) => ({ value: days, label: days + ' hari' }))
);

const endDate = computed(() => {
    if (selectedDuration.value === null || !showConfirmation.value) return '';
    const end = new Date();
    end.setDate(end.getDate() + selectedDuration.value);
    return new Intl.DateTimeFormat('id-ID', { dateStyle: 'long', timeStyle: 'short' }).format(end);
});
</script>

<template>
    <section class="book-detail">
        <RouterLink :to="{ name: 'catalog' }" class="book-back">
            <i class="pi pi-arrow-left" aria-hidden="true"></i> Kembali ke katalog
        </RouterLink>

        <div v-if="book && queue" class="book-layout">
            <BookCover :book="book" size="detail" />

            <div class="book-info">
                <div class="book-tags">
                    <Tag :value="book.category" severity="secondary" />
                    <Tag :severity="availability.severity" :value="availability.label" />
                </div>
                <h1>{{ book.title }}</h1>
                <p class="book-muted">{{ book.author }}<template v-if="book.isbn"> · ISBN {{ book.isbn }}</template></p>
                <p v-if="queue.loaded" class="book-muted">{{ queue.freeCopies }} dari {{ book.copies }} eksemplar tersedia untuk pinjaman baru.</p>

                <p v-if="signedIn && (libraryError || savedError)" role="alert">{{ libraryError || savedError }}</p>
                <div class="book-actions">
                    <RouterLink v-if="queue.heldByMember" :to="{ name: 'book-reader', params: { id: book.id } }" class="p-button">Baca buku</RouterLink>
                    <Button v-else-if="canBorrow" type="button" label="Pinjam buku" icon="pi pi-book" @click="showConfirmation = true" />
                    <Button v-else-if="queue.canJoin" type="button" label="Masuk antrean" @click="joinCurrentQueue" />
                    <RouterLink v-else-if="!signedIn && !isStaff && book.available"
                        :to="{ name: 'member-login', query: { buku: book.id, tindakan: 'pinjam' } }" class="p-button">
                        {{ queue.heldByAnotherMember || queue.reservedForAnotherMember ? 'Masuk untuk mengantre' : 'Masuk untuk meminjam' }}
                    </RouterLink>

                    <Button v-if="signedIn" :disabled="!savedLoaded" type="button" :label="isSaved ? 'Hapus simpanan' : 'Simpan ke rak'"
                        :icon="isSaved ? 'pi pi-bookmark-fill' : 'pi pi-bookmark'" severity="secondary" outlined @click="changeSaved" />
                    <RouterLink v-else-if="!isStaff"
                        :to="{ name: 'member-login', query: { buku: book.id, tindakan: 'simpan' } }" class="p-button p-button-outlined">
                        Masuk untuk menyimpan
                    </RouterLink>
                    <Button v-if="queue.position > 0" type="button" label="Keluar antrean" severity="secondary" text @click="leaveCurrentQueue" />
                </div>

                <p v-if="queue.count > 0" class="book-muted">
                    {{ queue.count }} anggota dalam antrean.<template v-if="queue.position > 0"> Posisi kamu: {{ queue.position }}.</template>
                </p>
                <p v-if="limitReached && book.available && !queue.heldByMember && !queue.heldByAnotherMember && !queue.reservedForAnotherMember" class="book-muted">
                    Batas {{ borrowingPolicy.maxBooks }} buku tercapai. Kelola pinjaman di
                    <RouterLink :to="{ name: 'my-shelf' }" class="underline">Rak Saya</RouterLink>.
                </p>
                <p v-if="feedback" role="status" class="book-feedback">{{ feedback }}</p>

                <section class="book-synopsis" aria-labelledby="synopsis-heading">
                    <h2 id="synopsis-heading">Sinopsis</h2>
                    <p>{{ book.synopsis }}</p>
                </section>
            </div>

            <div class="book-review-panel">
                <BookReviewRoom :key="book.id" :book-id="book.id" />
            </div>
        </div>

        <div v-else class="card">
            <h1>{{ loadingBook ? 'Memuat detail buku…' : 'Detail buku belum tersedia' }}</h1>
            <p v-if="!loadingBook" role="status">{{ bookError || 'Pilih buku lain dari katalog.' }}</p>
        </div>

        <Dialog v-model:visible="showConfirmation" modal header="Konfirmasi peminjaman" :style="{ width: 'min(30rem, calc(100vw - 2rem))' }">
            <form v-if="book" id="borrow-confirmation" class="borrow-form" @submit.prevent="confirmBorrowing">
                <div><strong>{{ book.title }}</strong><p class="book-muted">{{ book.author }}</p></div>
                <div>
                    <label for="borrow-duration" class="mb-1 block font-semibold">Durasi pinjam</label>
                    <Select v-model="selectedDuration" input-id="borrow-duration" :options="durationOptions" option-label="label" option-value="value" class="w-full" />
                </div>
                <dl class="borrow-summary">
                    <div><dt>Perkiraan jatuh tempo</dt><dd>{{ endDate }}</dd></div>
                    <div><dt>Biaya pinjam</dt><dd>Gratis</dd></div>
                </dl>
                <p class="book-muted">Akses baca berakhir otomatis saat pinjaman jatuh tempo.</p>
            </form>
            <template #footer>
                <Button type="button" label="Batal" severity="secondary" outlined @click="showConfirmation = false" />
                <Button type="submit" form="borrow-confirmation" label="Konfirmasi pinjam" :disabled="selectedDuration === null || !canBorrow" />
            </template>
        </Dialog>
    </section>
</template>

<style scoped>
.book-detail { display: grid; gap: 1rem; }
.book-back { display: inline-flex; gap: .5rem; align-items: center; justify-self: start; text-decoration: underline; }
.book-layout { display: grid; grid-template-columns: minmax(9rem, 1fr) minmax(0, 2fr); gap: clamp(1rem, 4vw, 2.5rem); padding: clamp(1rem, 3vw, 2rem); background: var(--surface-card); border: 1px solid var(--surface-border); border-radius: var(--content-border-radius, .75rem); }
.book-review-panel { grid-column: 2; inline-size: 100%; max-inline-size: 36rem; justify-self: end; min-inline-size: 0; }
.book-info { min-inline-size: 0; overflow-wrap: anywhere; }
.book-tags, .book-actions { display: flex; flex-wrap: wrap; align-items: center; gap: .65rem; }
.book-actions { margin-block: 1.25rem; }
.book-info h1 { font-size: clamp(1.6rem, 4vw, 2.65rem); margin: .65rem 0 .25rem; }
.book-muted { color: var(--text-color-secondary); margin: .35rem 0 0; }
.book-feedback, .borrow-summary { background: var(--surface-hover); border-radius: .5rem; padding: .85rem; }
.book-synopsis { margin-block-start: 1.5rem; max-inline-size: 64ch; }
.book-synopsis h2 { font-size: 1.2rem; margin: 0 0 .5rem; }
.book-synopsis p { line-height: 1.7; margin: 0; }
.borrow-form { display: grid; gap: 1rem; }
.borrow-summary { margin: 0; display: grid; gap: .5rem; }
.borrow-summary div { display: flex; flex-wrap: wrap; justify-content: space-between; gap: .25rem .75rem; }
.borrow-summary dd { margin: 0; font-weight: 600; }
@media (max-width: 38rem) {
    .book-layout { grid-template-columns: minmax(0, 1fr); }
    .book-review-panel { grid-column: 1; max-inline-size: none; }
}
</style>
